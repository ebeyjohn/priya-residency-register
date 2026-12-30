package `in`.vkvspriyaresidency.register.ui.screens

import android.app.Activity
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
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Storage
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
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import `in`.vkvspriyaresidency.register.backup.DriveBackupFile
import `in`.vkvspriyaresidency.register.data.AppConstants
import `in`.vkvspriyaresidency.register.data.BackupStatusState
import `in`.vkvspriyaresidency.register.ui.theme.BrandBorder
import `in`.vkvspriyaresidency.register.ui.theme.BrandCream
import `in`.vkvspriyaresidency.register.ui.theme.BrandGoldSoft
import `in`.vkvspriyaresidency.register.ui.theme.BrandGreen
import `in`.vkvspriyaresidency.register.ui.theme.BrandMuted
import `in`.vkvspriyaresidency.register.ui.theme.BrandSage
import `in`.vkvspriyaresidency.register.ui.theme.StatusErrorText
import `in`.vkvspriyaresidency.register.ui.theme.StatusWarnText
import `in`.vkvspriyaresidency.register.util.Formatters

@Composable
fun BackupScreen(
    entryCount: Int,
    backupState: BackupStatusState,
    driveFiles: List<DriveBackupFile>,
    isBusy: Boolean,
    onToggleWeekly: (Boolean) -> Unit,
    onToggleWifiOnly: (Boolean) -> Unit,
    onGoogleSignInSuccess: (String) -> Unit,
    onDisconnectDrive: () -> Unit,
    onBackupNow: () -> Unit,
    onLoadDriveBackups: () -> Unit,
    onRestoreDriveFile: (DriveBackupFile) -> Unit,
    onRestoreLocalUri: (android.net.Uri) -> Unit,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit,
    onExportDb: () -> Unit,
    onAddSamples: () -> Unit,
    onClearAll: () -> Unit,
    onShowMessage: (String) -> Unit,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current
    var pendingDriveRestore by remember { mutableStateOf<DriveBackupFile?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }

    val signInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            try {
                val account = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                    .getResult(ApiException::class.java)
                val email = account.email
                if (!email.isNullOrBlank()) {
                    onGoogleSignInSuccess(email)
                } else {
                    onShowMessage("Signed in, but no email address returned.")
                }
            } catch (ex: ApiException) {
                onShowMessage(
                    "Google Sign-In failed (code ${ex.statusCode}). Make sure Google Drive API & OAuth client ID are enabled (see GOOGLE_DRIVE_SETUP.md)."
                )
            }
        }
    }

    val openJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onRestoreLocalUri(uri)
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
                    text = "LOCAL SQLITE + GOOGLE DRIVE",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "Weekly Backup",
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
                            text = "Database has $entryCount registration${if (entryCount == 1) "" else "s"}",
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
                }
            }
        }

        // Weekly Schedule Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, BrandBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Automatic Weekly Schedule", style = MaterialTheme.typography.titleMedium)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Back up every 7 days", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Runs automatically via Android WorkManager",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = backupState.weeklyEnabled,
                            onCheckedChange = onToggleWeekly
                        )
                    }

                    HorizontalDivider(color = Color(0xFFEDE8DC))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Upload on Wi-Fi only", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Saves mobile data on large backups",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = backupState.wifiOnly,
                            onCheckedChange = onToggleWifiOnly
                        )
                    }

                    Button(
                        onClick = onBackupNow,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandGreen, contentColor = BrandCream)
                    ) {
                        Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Back Up Now")
                    }
                }
            }
        }

        // Google Drive Direct Connection Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, BrandBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Google Drive Sync", style = MaterialTheme.typography.titleMedium)
                    if (backupState.connectedEmail.isNullOrBlank()) {
                        Text(
                            text = "Connect your Google account to automatically upload weekly JSON, CSV, and SQLite (.db) backups into a \"${AppConstants.DRIVE_BACKUP_FOLDER_NAME}\" folder in your Google Drive.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Button(
                            onClick = {
                                val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                                    .requestEmail()
                                    .requestScopes(Scope(AppConstants.DRIVE_SCOPE))
                                    .build()
                                val client = GoogleSignIn.getClient(context, gso)
                                signInLauncher.launch(client.signInIntent)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandGreen, contentColor = BrandCream)
                        ) {
                            Text("Connect Google Account")
                        }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = BrandGoldSoft),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "One-time setup note: To allow direct Drive uploads, enable Google Drive API and add an Android OAuth Client ID (package: in.vkvspriyaresidency.register) in Google Cloud Console. See GOOGLE_DRIVE_SETUP.md.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF5D3A10),
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        Text(
                            text = "Connected as ${backupState.connectedEmail}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = BrandGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Folder: ${AppConstants.DRIVE_BACKUP_FOLDER_NAME} (uses minimal drive.file access)",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onLoadDriveBackups,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text("Refresh Backups")
                            }
                            OutlinedButton(
                                onClick = onDisconnectDrive,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text("Disconnect")
                            }
                        }

                        if (isBusy) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Syncing with Google Drive…", style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        if (driveFiles.isNotEmpty()) {
                            HorizontalDivider(color = Color(0xFFEDE8DC))
                            Text("Recent Drive Backups", style = MaterialTheme.typography.labelMedium, color = BrandMuted)
                            driveFiles.take(5).forEach { file ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(file.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${file.createdTime.take(10)} · ${(file.sizeBytes / 1024).coerceAtLeast(1)} KB",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    TextButton(onClick = { pendingDriveRestore = file }) {
                                        Text("Restore")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Instant Local Export & Restore (works immediately with zero OAuth setup!)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, BrandBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Manual Export & Restore", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Works instantly with no setup — share directly to Google Drive, WhatsApp, or email. Android Auto Backup to Google Drive is also enabled automatically.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(
                        onClick = onExportCsv,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export CSV (Google Sheets / Excel)")
                    }
                    OutlinedButton(
                        onClick = onExportJson,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export JSON Backup")
                    }
                    OutlinedButton(
                        onClick = onExportDb,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Icon(Icons.Outlined.Storage, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export SQLite Database (.db)")
                    }
                    OutlinedButton(
                        onClick = { openJsonLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Restore from Local JSON File")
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

    pendingDriveRestore?.let { file ->
        AlertDialog(
            onDismissRequest = { pendingDriveRestore = null },
            title = { Text("Restore from Google Drive?") },
            text = { Text("This will replace the current local entries with the backup in \"${file.name}\".") },
            confirmButton = {
                TextButton(onClick = {
                    onRestoreDriveFile(file)
                    pendingDriveRestore = null
                }) {
                    Text("Restore", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDriveRestore = null }) { Text("Cancel") }
            }
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear all registrations?") },
            text = { Text("This deletes all $entryCount local entries on this device. Export a backup first if needed.") },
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
