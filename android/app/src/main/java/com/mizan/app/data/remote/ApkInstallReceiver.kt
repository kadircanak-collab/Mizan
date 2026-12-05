package com.mizan.app.data.remote

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import com.mizan.app.MizanApplication

/**
 * Receives callbacks from Android's [PackageInstaller] session API so in-app APK
 * updates show the native system "Güncelle" prompt directly inside Mizan rather
 * than launching a browser or file manager.
 */
class ApkInstallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_APK_INSTALL_RESULT) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val statusMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        val checker = (context.applicationContext as? MizanApplication)?.container?.appUpdateChecker

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirmIntent != null) {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(confirmIntent) }
                        .onFailure {
                            checker?.onSessionInstallFailed("Sistem kurulum penceresi açılamadı.")
                        }
                } else {
                    checker?.onSessionInstallFailed("Kurulum onay penceresi alınamadı.")
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                checker?.onSessionInstallSuccess()
            }

            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                checker?.onSessionInstallAborted()
            }

            PackageInstaller.STATUS_FAILURE_CONFLICT -> {
                checker?.onSessionInstallFailed(
                    "İmza çakışması nedeniyle güncellenemedi. Önceki sürümü kaldırıp kurman gerekebilir.",
                )
            }

            PackageInstaller.STATUS_FAILURE_STORAGE -> {
                checker?.onSessionInstallFailed("Cihazda yeterli depolama alanı yok.")
            }

            else -> {
                checker?.onSessionInstallFailed(
                    "Kurulum tamamlanamadı${statusMessage?.let { ": $it" }.orEmpty()}",
                )
            }
        }
    }

    companion object {
        const val ACTION_APK_INSTALL_RESULT = "com.mizan.app.ACTION_APK_INSTALL_RESULT"
    }
}
