package dev.ehssan.wallpaperfriends.work

import android.content.Context
import android.util.Base64
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.ehssan.wallpaperfriends.R
import dev.ehssan.wallpaperfriends.data.FirebaseRepo
import dev.ehssan.wallpaperfriends.model.RequestStatus
import dev.ehssan.wallpaperfriends.model.TrustLevel
import dev.ehssan.wallpaperfriends.notify.NotificationHelper
import dev.ehssan.wallpaperfriends.wallpaper.WallpaperApplier

/** Runs roughly every 15 minutes (Android's own minimum for periodic background
 *  work) while the app is closed, since there is no paid push server behind this
 *  free app. Auto-apply friends get their wallpaper applied immediately; everyone
 *  else gets a notification to open the app and approve it. */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    private val prefs by lazy { applicationContext.getSharedPreferences("sync_worker", Context.MODE_PRIVATE) }

    override suspend fun doWork(): Result {
        val repo = FirebaseRepo.get()
        if (repo.myUid == null) return Result.success()

        return try {
            val pending = repo.fetchPendingOnce()
            for (request in pending) {
                val trust = repo.trustFor(request.fromUid)
                if (trust == TrustLevel.AUTO_APPLY) {
                    val bytes = Base64.decode(request.imageBase64, Base64.DEFAULT)
                    WallpaperApplier.apply(applicationContext, bytes)
                    repo.markRequest(request.id, RequestStatus.APPLIED)
                    NotificationHelper.notify(
                        applicationContext,
                        request.id.hashCode(),
                        applicationContext.getString(R.string.wallpaper_applied),
                        applicationContext.getString(R.string.wallpaper_applied_by, request.fromNickname)
                    )
                } else {
                    val alreadyNotified = prefs.getBoolean(request.id, false)
                    if (!alreadyNotified) {
                        NotificationHelper.notify(
                            applicationContext,
                            request.id.hashCode(),
                            applicationContext.getString(R.string.pending_title),
                            applicationContext.getString(R.string.wallpaper_pending_notice, request.fromNickname)
                        )
                        prefs.edit().putBoolean(request.id, true).apply()
                    }
                }
            }
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
