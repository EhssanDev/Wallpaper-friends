package dev.ehssan.wallpaperfriends.model

import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

/** Trust level a person sets for one specific friend, controlling what happens
 *  when THAT friend sends them a wallpaper. */
enum class TrustLevel {
    REQUIRES_APPROVAL,
    AUTO_APPLY;

    val wireValue: String
        get() = if (this == AUTO_APPLY) "auto" else "approval"

    companion object {
        fun fromWire(value: String?): TrustLevel =
            if (value == "auto") AUTO_APPLY else REQUIRES_APPROVAL
    }
}

/** Stored at users/{uid}/friends/{friendUid}. */
data class FriendDoc(
    val nickname: String = "",
    val trust: String = TrustLevel.REQUIRES_APPROVAL.wireValue,
    @ServerTimestamp val addedAt: Date? = null
)

/** A friend as shown in the UI, combined with their uid. */
data class FriendUi(
    val uid: String,
    val nickname: String,
    val trust: TrustLevel
) {
    val displayName: String
        get() = nickname.ifBlank { "•" + uid.takeLast(5) }
}

enum class RequestStatus {
    PENDING, APPLIED, REJECTED;

    val wireValue: String get() = name.lowercase()

    companion object {
        fun fromWire(value: String?): RequestStatus = when (value) {
            "applied" -> APPLIED
            "rejected" -> REJECTED
            else -> PENDING
        }
    }
}

/** Stored at requests/{id}. The picture itself travels as a base64 string field
 *  (imageBase64) right inside the document - there's no paid Storage product
 *  behind this app, so no billing account is needed, ever. */
data class WallpaperRequestDoc(
    @get:PropertyName("fromUid") @set:PropertyName("fromUid") var fromUid: String = "",
    @get:PropertyName("toUid") @set:PropertyName("toUid") var toUid: String = "",
    val imageBase64: String = "",
    val status: String = RequestStatus.PENDING.wireValue,
    @ServerTimestamp val createdAt: Date? = null
)

data class PendingRequestUi(
    val id: String,
    val fromUid: String,
    val fromNickname: String,
    val imageBase64: String,
    val createdAt: Date?
)
