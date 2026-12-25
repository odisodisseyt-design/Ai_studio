package com.example.data.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed class InstallCallbackEvent {
    data object Success : InstallCallbackEvent()
    data class Failed(val message: String) : InstallCallbackEvent()
    data object PendingUserConfirmation : InstallCallbackEvent()
}

object InstallEventBus {
    private val _events = MutableSharedFlow<InstallCallbackEvent>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    fun emit(event: InstallCallbackEvent) {
        _events.tryEmit(event)
    }
}

class UpdateInstallReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_INSTALL_STATUS = "com.aistudio.spritechat.pkvrmx.ACTION_INSTALL_STATUS"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_INSTALL_STATUS) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()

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
                    InstallEventBus.emit(InstallCallbackEvent.PendingUserConfirmation)
                } else {
                    InstallEventBus.emit(InstallCallbackEvent.Failed("Не удалось открыть экран подтверждения установки"))
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                InstallEventBus.emit(InstallCallbackEvent.Success)
            }

            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                InstallEventBus.emit(InstallCallbackEvent.Failed("Установка отменена"))
            }

            else -> {
                val text = message.ifBlank { "Ошибка установки обновления (код $status)" }
                InstallEventBus.emit(InstallCallbackEvent.Failed(text))
            }
        }
    }
}
