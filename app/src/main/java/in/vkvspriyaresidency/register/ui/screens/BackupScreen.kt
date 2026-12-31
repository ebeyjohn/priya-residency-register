package `in`.vkvspriyaresidency.register.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.vkvspriyaresidency.register.data.BackupStatusState
import `in`.vkvspriyaresidency.register.ui.theme.BrandBorder
import `in`.vkvspriyaresidency.register.ui.theme.BrandCream
import `in`.vkvspriyaresidency.register.ui.theme.BrandGreen
import `in`.vkvspriyaresidency.register.ui.theme.BrandMuted
import `in`.vkvspriyaresidency.register.ui.theme.BrandSage
import `in`.vkvspriyaresidency.register.ui.theme.StatusErrorText
import `in`.vkvspriyaresidency.register.ui.theme.StatusWarnText
import `in`.vkvspriyaresidency.register.util.Formatters

@Composable
fun BackupScreen(
    entryCount: Int,
    photoCount: Int,
    backupState: BackupStatusState,
    isBusy: Boolean,
    onToggleWeekly: (Boolean) -> Unit,
    onToggleWifiOnly: (Boolean) -> Unit,
    onBackupFolderPicked: (Uri) -> Unit,
    onClearBackupFolder: () -> Unit,
    onBackupNow: () -> Unit,
    onShareFullBackup: () -> Unit,
    onRestoreBackupUri: (Uri) -> Unit,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit,
    onExportDb: () -> Unit,
    onAddSamples: () -> Unit,
    onClearAll: () -> Unit,
    onShowMessage: (String) -> Unit,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current
    var showClearDialog by remember { mutableStateOf(false) }

    val pickFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, flags)
                onBackupFolderPicked(uri)
            } catch (ex: Exception) {
                onShowMessage("Could not save folder permission: ${ex.message}")
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onRestoreBackupUri(uri)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 88.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text(
                    text = "ENTRIES + ALL ID PROOF PHOTOS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "Simple Backup",
                    style = MaterialTheme.typography.headlineSmall
                )
            }
        }

        // Status Overview Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = BrandSage),
                border = BorderStroke(1.dp, Color(0xFFCBD9CE))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.CloudDone,
                            contentDescription = null,
                            tint = BrandGreen,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "$entryCount entr${if (entryCount == 1) "y" else "ies"} · $photoCount ID photo${if (photoCount == 1) "" else "s"}",
                            style = MaterialTheme.typography.titleMedium,
                            color = BrandGreen
                        )
                    }
                    Text(
                        text = "Last backup: ${Formatters.formatDateTime(backupState.lastBackupMillis)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = backupState.lastBackupSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (backupState.lastBackupMillis > 0 && !backupState.lastBackupSuccess) StatusWarnText else BrandMuted
                    )
                    if (isBusy) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = BrandGreen
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Working…", style = MaterialTheme.typography.bodySmall, color = BrandGreen)
                        }
                    }
                }
            }
        }

        // One-Tap Complete Backup & Cloud Folder
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, BrandBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Complete Backup (.zip)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Creates one small .zip file with all guest entries, Excel CSV, database, and every attached ID proof photo. No account setup needed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BrandMuted
                    )

                    Button(
                        onClick = onShareFullBackup,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandGreen, contentColor = BrandCream)
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Share Backup to Any Cloud / App")
                    }
                    Text(
                        text = "Send directly to Telegram Saved Messages, WhatsApp, OneDrive, Dropbox, Nextcloud, Email, or Google Drive.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BrandMuted
                    )

                    HorizontalDivider(color = Color(0xFFEDE8DC))

                    Text("Auto Weekly Backup Folder", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    if (backupState.backupFolderUri.isNullOrBlank()) {
                        Text(
                            text = "Pick any synced folder once (OneDrive, Dropbox, Nextcloud, SD card, or phone storage). The app will automatically save a fresh .zip backup there every 7 days.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BrandMuted
                        )
                        OutlinedButton(
                            onClick = {
                                try {
                                    pickFolderLauncher.launch(null)
                                } catch (ex: Exception) {
                                    onShowMessage("Folder picker unavailable: ${ex.message}")
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Choose Backup Folder")
                        }
                    } else {
                        Text(
                            text = "Saving to: ${backupState.backupFolderLabel ?: "Selected Folder"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BrandGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onBackupNow,
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BrandGreen, contentColor = BrandCream)
                            ) {
                                Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Back Up Now")
                            }
                            OutlinedButton(
                                onClick = {
                                    try {
                                        pickFolderLauncher.launch(null)
                                    } catch (ex: Exception) {
                                        onShowMessage("Folder picker unavailable: ${ex.message}")
                                    }
                                },
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text("Change")
                            }
                        }
                        TextButton(
                            onClick = onClearBackupFolder,
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) {
                            Text("Remove folder", color = BrandMuted, style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    HorizontalDivider(color = Color(0xFFEDE8DC))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto backup every 7 days", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Runs automatically in the background",
                                style = MaterialTheme.typography.bodySmall,
                                color = BrandMuted
                            )
                        }
                        Switch(
                            checked = backupState.weeklyEnabled,
                            onCheckedChange = onToggleWeekly
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Wi-Fi only", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Wait for Wi-Fi before scheduled backup",
                                style = MaterialTheme.typography.bodySmall,
                                color = BrandMuted
                            )
                        }
                        Switch(
                            checked = backupState.wifiOnly,
                            onCheckedChange = onToggleWifiOnly
                        )
                    }

                    if (backupState.backupFolderUri.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = onBackupNow,
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save Local Snapshot Now")
                        }
                    }
                }
            }
        }

        // Restore & Spreadsheet Exports
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, BrandBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Restore & Export", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Pick a saved .zip backup to restore both all room entries and every ID proof photo. Legacy .json backups also work.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BrandMuted
                    )
                    OutlinedButton(
                        onClick = { openBackupLauncher.launch(arrayOf("application/zip", "application/json", "*/*")) },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Restore from Backup (.zip / .json)")
                    }
                    OutlinedButton(
                        onClick = onExportPdf,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export Register PDF (with ID Photos)")
                    }
                    OutlinedButton(
                        onClick = onExportCsv,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export CSV (Excel / Sheets)")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(onClick = onExportJson, modifier = Modifier.weight(1f)) {
                            Text("Export JSON")
                        }
                        TextButton(onClick = onExportDb, modifier = Modifier.weight(1f)) {
                            Text("Export .db")
                        }
                    }
                }
            }
        }

        // Handy Tools
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, BrandBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Testing & Maintenance", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onAddSamples,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text("Add Sample Data")
                        }
                        OutlinedButton(
                            onClick = { showClearDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text("Clear All", color = StatusErrorText)
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear all registrations?") },
            text = { Text("This deletes all $entryCount local entries and $photoCount ID photos on this device. Share a backup first if needed.") },
            confirmButton = {
                TextButton(onClick = {
                    onClearAll()
                    showClearDialog = false
                }) {
                    Text("Delete All", color = StatusErrorText, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            }
        )
    }
}
