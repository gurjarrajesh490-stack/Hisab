package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalTruckSemanticColors
import com.example.util.OfflineBackupManager

/**
 * Unobtrusive top strip shown ONLY when the device is offline or actively auto-backing up.
 * Zero manual backup buttons or toggles — auto-backups silently the moment internet turns on.
 */
@Composable
fun OfflineBackupStatusBar(
    isDeviceOnline: Boolean,
    hasPendingBackup: Boolean,
    isAutoSyncing: Boolean,
    modifier: Modifier = Modifier
) {
    // When online and fully synced, stay completely hidden so the app stays clean
    if (isDeviceOnline && !hasPendingBackup && !isAutoSyncing) return

    val semantic = LocalTruckSemanticColors.current

    val containerColor = when {
        !isDeviceOnline -> semantic.amberContainer.copy(alpha = 0.88f)
        else -> semantic.fastagContainer.copy(alpha = 0.72f)
    }

    val contentColor = when {
        !isDeviceOnline -> semantic.onAmberContainer
        else -> semantic.onFastagContainer
    }

    val statusText = when {
        !isDeviceOnline && hasPendingBackup -> "ऑफलाइन • फोन में सेव (इंटरनेट चालू होते ही ऑटो बैकअप होगा)"
        !isDeviceOnline -> "ऑफलाइन मोड • बिना इंटरनेट काम जारी है"
        isAutoSyncing || hasPendingBackup -> "इंटरनेट चालू • ऑटो क्लाउड बैकअप सेव हो रहा है..."
        else -> "ऑटो क्लाउड बैकअप चालू ✓"
    }

    val statusIcon = when {
        !isDeviceOnline -> Icons.Filled.CloudOff
        isAutoSyncing -> Icons.Filled.CloudSync
        hasPendingBackup -> Icons.Filled.CloudUpload
        else -> Icons.Filled.CloudDone
    }

    Surface(
        color = containerColor,
        modifier = modifier
            .fillMaxWidth()
            .testTag("offline_backup_status_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isDeviceOnline && (isAutoSyncing || hasPendingBackup)) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = contentColor,
                    modifier = Modifier.size(15.dp)
                )
            } else {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = statusText,
                    tint = contentColor,
                    modifier = Modifier.size(17.dp)
                )
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * Clean read-only Auto Cloud Backup status card shown in Manage / Settings.
 * No manual buttons needed — backup happens automatically whenever internet is ON.
 */
@Composable
fun OfflineCloudBackupCard(
    isDeviceOnline: Boolean,
    hasPendingBackup: Boolean,
    lastBackupMillis: Long,
    isAutoSyncing: Boolean,
    modifier: Modifier = Modifier
) {
    val semantic = LocalTruckSemanticColors.current

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (!isDeviceOnline) semantic.amberAccent.copy(alpha = 0.5f)
            else semantic.profit.copy(alpha = 0.35f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("offline_cloud_backup_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (!isDeviceOnline) semantic.amberContainer else semantic.profitContainer,
                    modifier = Modifier.size(42.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (isAutoSyncing) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = semantic.onFastagContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = if (!isDeviceOnline) Icons.Filled.CloudOff else Icons.Filled.CloudDone,
                                contentDescription = null,
                                tint = if (!isDeviceOnline) semantic.onAmberContainer else semantic.onProfitContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "ऑटो क्लाउड बैकअप चालू ✓",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "ऑफलाइन सारा डेटा फोन में सेव रहता है और इंटरनेट चालू होते ही बिना किसी बटन के अपने-आप बैकअप सेव हो जाता है।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isDeviceOnline) semantic.profitContainer.copy(alpha = 0.65f) else semantic.kharchaContainer.copy(alpha = 0.65f),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isDeviceOnline) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                            contentDescription = null,
                            tint = if (isDeviceOnline) semantic.onProfitContainer else semantic.onKharchaContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isDeviceOnline) "इंटरनेट चालू" else "इंटरनेट बंद",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isDeviceOnline) semantic.onProfitContainer else semantic.onKharchaContainer,
                            maxLines = 1
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = when {
                        isAutoSyncing -> semantic.fastagContainer.copy(alpha = 0.75f)
                        hasPendingBackup -> semantic.amberContainer.copy(alpha = 0.75f)
                        else -> semantic.profitContainer.copy(alpha = 0.65f)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                isAutoSyncing -> Icons.Filled.CloudSync
                                hasPendingBackup -> Icons.Filled.CloudUpload
                                else -> Icons.Filled.CloudDone
                            },
                            contentDescription = null,
                            tint = when {
                                isAutoSyncing -> semantic.onFastagContainer
                                hasPendingBackup -> semantic.onAmberContainer
                                else -> semantic.onProfitContainer
                            },
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = when {
                                isAutoSyncing -> "ऑटो सेव जारी..."
                                hasPendingBackup -> "बैकअप कतार में"
                                else -> "ऑटो सेव पूरा ✓"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isAutoSyncing -> semantic.onFastagContainer
                                hasPendingBackup -> semantic.onAmberContainer
                                else -> semantic.onProfitContainer
                            },
                            maxLines = 1
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Text(
                text = "आखिरी ऑटो बैकअप: ${OfflineBackupManager.formatBackupTime(lastBackupMillis)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
