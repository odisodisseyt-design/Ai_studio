package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.update.GitHubUpdater
import com.example.data.update.UpdateState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun UpdateSettingsCard(
    currentVersion: String,
    currentVersionCode: Int,
    updateState: UpdateState,
    autoUpdateEnabled: Boolean,
    lastCheckAt: Long,
    canInstallPackages: Boolean,
    onToggleAutoUpdate: (Boolean) -> Unit,
    onCheckNow: () -> Unit,
    onDownloadAndInstall: () -> Unit,
    onInstallReady: () -> Unit,
    onRequestInstallPermission: () -> Unit,
    onOpenRepo: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dateFmt = SimpleDateFormat("dd MMM, HH:mm", Locale.forLanguageTag("ru"))

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = when (updateState) {
                is UpdateState.UpdateAvailable, is UpdateState.ReadyToInstall ->
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                is UpdateState.Error ->
                    if (!updateState.silent) MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.outlineVariant
                else -> MaterialTheme.colorScheme.outlineVariant
            },
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp),
                    )
                    Column {
                        Text(
                            text = "Обновления (GitHub)",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "v$currentVersion (build $currentVersionCode) • ${GitHubUpdater.GITHUB_OWNER}/${GitHubUpdater.GITHUB_REPO}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(
                    onClick = { onOpenRepo(GitHubUpdater.GITHUB_REPO_URL) },
                    modifier = Modifier.testTag("open_github_repo_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInNew,
                        contentDescription = "Открыть репозиторий на GitHub",
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Status text
            when (updateState) {
                is UpdateState.Idle -> {
                    Text(
                        text = if (lastCheckAt > 0L) {
                            "Последняя проверка: ${dateFmt.format(Date(lastCheckAt))}"
                        } else {
                            "Проверка релизов напрямую с GitHub"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                is UpdateState.Checking -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Проверяю новые релизы на GitHub...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                is UpdateState.UpToDate -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Установлена актуальная версия v${updateState.currentVersion}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                is UpdateState.NoReleasesYet -> {
                    Text(
                        text = "В репозитории ${GitHubUpdater.GITHUB_REPO} пока нет опубликованных релизов (актуальна v${updateState.currentVersion}).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                is UpdateState.UpdateAvailable -> {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Доступна новая версия: ${updateState.release.tagName}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (updateState.release.notes.isNotBlank()) {
                            Text(
                                text = updateState.release.notes.take(220),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                is UpdateState.Downloading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Фоновая загрузка ${updateState.release.tagName}: ${updateState.progressPercent}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        LinearProgressIndicator(
                            progress = { updateState.progressPercent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp)),
                        )
                    }
                }

                is UpdateState.ReadyToInstall -> {
                    Text(
                        text = "Обновление ${updateState.release.tagName} скачано и проверено (SHA-256). Готово к установке.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                is UpdateState.Installing -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Установка ${updateState.release.tagName}...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                is UpdateState.Error -> {
                    Text(
                        text = updateState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            // Silent auto-update switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Бесшумные автообновления",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Фоновая проверка и загрузка APK при запуске. На Android 12+ система может обновить без лишних диалогов.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = autoUpdateEnabled,
                    onCheckedChange = onToggleAutoUpdate,
                    modifier = Modifier.testTag("auto_update_switch"),
                )
            }

            if (!canInstallPackages && (updateState is UpdateState.UpdateAvailable || updateState is UpdateState.ReadyToInstall)) {
                OutlinedButton(
                    onClick = onRequestInstallPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("grant_install_permission_button"),
                ) {
                    Icon(Icons.Rounded.InstallMobile, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Разрешить установку обновлений")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (updateState) {
                    is UpdateState.ReadyToInstall -> {
                        Button(
                            onClick = if (canInstallPackages) onInstallReady else onRequestInstallPermission,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("install_update_button"),
                        ) {
                            Icon(Icons.Rounded.InstallMobile, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Установить ${updateState.release.tagName}")
                        }
                        OutlinedButton(
                            onClick = onCheckNow,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("check_updates_button"),
                        ) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.cd_check_updates),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    is UpdateState.UpdateAvailable -> {
                        val hasApk = !updateState.release.apkDownloadUrl.isNullOrBlank()
                        Button(
                            onClick = {
                                if (hasApk) onDownloadAndInstall()
                                else onOpenRepo(updateState.release.htmlUrl)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("download_update_button"),
                        ) {
                            Icon(
                                if (hasApk) Icons.Rounded.Download else Icons.Rounded.OpenInNew,
                                null,
                                Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (hasApk) "Обновить" else "Открыть релиз")
                        }
                        OutlinedButton(
                            onClick = onCheckNow,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("check_updates_button"),
                        ) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.cd_check_updates),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    else -> {
                        val busy = updateState is UpdateState.Checking ||
                            updateState is UpdateState.Downloading ||
                            updateState is UpdateState.Installing
                        Button(
                            onClick = onCheckNow,
                            enabled = !busy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("check_updates_button"),
                        ) {
                            Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Проверить обновление")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CompactUpdateBanner(
    updateState: UpdateState,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = when (updateState) {
        is UpdateState.UpdateAvailable -> "Доступно обновление ${updateState.release.tagName}"
        is UpdateState.ReadyToInstall -> "Обновление ${updateState.release.tagName} готово"
        is UpdateState.Downloading -> "Загрузка ${updateState.release.tagName}: ${updateState.progressPercent}%"
        else -> return
    }
    val actionText = when (updateState) {
        is UpdateState.UpdateAvailable -> "Обновить"
        is UpdateState.ReadyToInstall -> "Установить"
        else -> null
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (actionText != null) {
                Button(
                    onClick = onAction,
                    modifier = Modifier.height(48.dp),
                ) {
                    Text(actionText)
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_close),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
