package dev.ehssan.wallpaperfriends.data

import android.util.Base64
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import dev.ehssan.wallpaperfriends.model.FriendDoc
import dev.ehssan.wallpaperfriends.model.FriendUi
import dev.ehssan.wallpaperfriends.model.PendingRequestUi
import dev.ehssan.wallpaperfriends.model.RequestStatus
import dev.ehssan.wallpaperfriends.model.TrustLevel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

/** Thin wrapper around Firebase Auth/Firestore. One instance for the app.
 *  There's no Storage product and no billing account here on purpose: every
 *  wallpaper travels as a base64 field inside its own Firestore document. */
class FirebaseRepo {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    val myUid: String? get() = auth.currentUser?.uid

    /** Signs in anonymously if needed, and makes sure this user has an invite code.
     *  Returns the user's own invite code. */
    suspend fun ensureSignedIn(): String {
        if (auth.currentUser == null) {
            auth.signInAnonymously().await()
        }
        val uid = auth.currentUser!!.uid
        val userRef = db.collection("users").document(uid)
        val existing = userRef.get().await()
        val existingCode = existing.getString("inviteCode")
        if (existingCode != null) return existingCode

        // Generate a short, easy to type/share code and reserve it atomically.
        repeat(20) {
            val code = randomCode()
            val codeRef = db.collection("inviteCodes").document(code)
            try {
                db.runTransaction { tx ->
                    val codeSnap = tx.get(codeRef)
                    if (codeSnap.exists()) {
                        throw IllegalStateException("code_taken")
                    }
                    tx.set(codeRef, mapOf("uid" to uid))
                    tx.set(userRef, mapOf("inviteCode" to code, "createdAt" to FieldValue.serverTimestamp()))
                }.await()
                return code
            } catch (e: Exception) {
                // code collided, try another
            }
        }
        throw IllegalStateException("Could not reserve an invite code, try again")
    }

    private fun randomCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // no 0/O/1/I to avoid confusion
        return (1..6).map { alphabet[Random.nextInt(alphabet.length)] }.joinToString("")
    }

    sealed class AddFriendResult {
        object Success : AddFriendResult()
        object OwnCode : AddFriendResult()
        object NotFound : AddFriendResult()
        object AlreadyFriends : AddFriendResult()
        data class Error(val message: String) : AddFriendResult()
    }

    suspend fun addFriendByCode(code: String, nickname: String): AddFriendResult {
        val me = myUid ?: return AddFriendResult.Error("not_signed_in")
        return try {
            val codeSnap = db.collection("inviteCodes").document(code.trim().uppercase()).get().await()
            val theirUid = codeSnap.getString("uid") ?: return AddFriendResult.NotFound
            if (theirUid == me) return AddFriendResult.OwnCode

            val myFriendRef = db.collection("users").document(me)
                .collection("friends").document(theirUid)
            val already = myFriendRef.get().await()
            if (already.exists()) return AddFriendResult.AlreadyFriends

            val theirFriendRef = db.collection("users").document(theirUid)
                .collection("friends").document(me)

            myFriendRef.set(
                mapOf(
                    "nickname" to nickname,
                    "trust" to TrustLevel.REQUIRES_APPROVAL.wireValue,
                    "addedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Reciprocal entry in their list, created with an empty nickname (only they
            // can rename it); security rules allow this because friendUid == my uid.
            theirFriendRef.set(
                mapOf(
                    "nickname" to "",
                    "trust" to TrustLevel.REQUIRES_APPROVAL.wireValue,
                    "addedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            AddFriendResult.Success
        } catch (e: Exception) {
            AddFriendResult.Error(e.message ?: "error")
        }
    }

    fun friendsFlow(): Flow<List<FriendUi>> = callbackFlow {
        val me = myUid
        if (me == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val registration = db.collection("users").document(me).collection("friends")
            .addSnapshotListener { snap, _ ->
                val list = snap?.documents?.mapNotNull { doc ->
                    val d = doc.toObject(FriendDoc::class.java) ?: return@mapNotNull null
                    FriendUi(doc.id, d.nickname, TrustLevel.fromWire(d.trust))
                }.orEmpty().sortedBy { it.displayName.lowercase() }
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    suspend fun setTrust(friendUid: String, trust: TrustLevel) {
        val me = myUid ?: return
        db.collection("users").document(me).collection("friends").document(friendUid)
            .update("trust", trust.wireValue).await()
    }

    suspend fun renameFriend(friendUid: String, nickname: String) {
        val me = myUid ?: return
        db.collection("users").document(me).collection("friends").document(friendUid)
            .update("nickname", nickname).await()
    }

    suspend fun removeFriend(friendUid: String) {
        val me = myUid ?: return
        db.collection("users").document(me).collection("friends").document(friendUid).delete().await()
    }

    fun pendingRequestsFlow(friends: List<FriendUi>): Flow<List<PendingRequestUi>> = callbackFlow {
        val me = myUid
        if (me == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val registration = db.collection("requests")
            .whereEqualTo("toUid", me)
            .whereEqualTo("status", RequestStatus.PENDING.wireValue)
            .addSnapshotListener { snap, _ ->
                val nicknameOf = friends.associate { it.uid to it.displayName }
                val list = snap?.documents?.mapNotNull { doc ->
                    val fromUid = doc.getString("fromUid") ?: return@mapNotNull null
                    val image = doc.getString("imageBase64") ?: return@mapNotNull null
                    PendingRequestUi(
                        id = doc.id,
                        fromUid = fromUid,
                        fromNickname = nicknameOf[fromUid] ?: "•" + fromUid.takeLast(5),
                        imageBase64 = image,
                        createdAt = doc.getDate("createdAt")
                    )
                }.orEmpty().sortedByDescending { it.createdAt }
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    /** Creates the request doc with the picture embedded as base64. Fails with an
     *  exception if the recipient hasn't added us as a friend (enforced by
     *  Firestore security rules) or if the image is too large for one document. */
    suspend fun sendWallpaper(toUid: String, compressedBytes: ByteArray) {
        val me = myUid ?: throw IllegalStateException("not_signed_in")
        val base64 = Base64.encodeToString(compressedBytes, Base64.NO_WRAP)

        db.collection("requests").document().set(
            mapOf(
                "fromUid" to me,
                "toUid" to toUid,
                "imageBase64" to base64,
                "status" to RequestStatus.PENDING.wireValue,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun markRequest(requestId: String, status: RequestStatus) {
        db.collection("requests").document(requestId).update("status", status.wireValue).await()
    }

    /** One-shot fetch used by the background worker (no listener kept open). */
    suspend fun fetchPendingOnce(): List<PendingRequestUi> {
        val me = myUid ?: return emptyList()
        val friends = db.collection("users").document(me).collection("friends").get().await()
            .documents.associate { it.id to it.toObject(FriendDoc::class.java) }
        val snap = db.collection("requests")
            .whereEqualTo("toUid", me)
            .whereEqualTo("status", RequestStatus.PENDING.wireValue)
            .get().await()
        return snap.documents.mapNotNull { doc ->
            val fromUid = doc.getString("fromUid") ?: return@mapNotNull null
            val image = doc.getString("imageBase64") ?: return@mapNotNull null
            PendingRequestUi(
                id = doc.id,
                fromUid = fromUid,
                fromNickname = friends[fromUid]?.nickname?.ifBlank { null } ?: ("•" + fromUid.takeLast(5)),
                imageBase64 = image,
                createdAt = doc.getDate("createdAt")
            )
        }
    }

    suspend fun trustFor(friendUid: String): TrustLevel {
        val me = myUid ?: return TrustLevel.REQUIRES_APPROVAL
        val doc = db.collection("users").document(me).collection("friends").document(friendUid).get().await()
        return TrustLevel.fromWire(doc.getString("trust"))
    }

    companion object {
        @Volatile private var instance: FirebaseRepo? = null
        fun get(): FirebaseRepo = instance ?: synchronized(this) {
            instance ?: FirebaseRepo().also { instance = it }
        }
    }
}
