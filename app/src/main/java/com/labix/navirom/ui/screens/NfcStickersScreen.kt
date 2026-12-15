package com.labix.navirom.ui.screens

import android.app.Activity
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.labix.MainActivity.Companion.findActivity
import com.labix.navirom.data.local.LocalMusicFolder
import com.labix.navirom.data.local.NfcStickerEntity
import com.labix.navirom.data.nfc.NfcTagUid
import com.labix.navirom.ui.AppLanguage
import com.labix.navirom.ui.NaviromStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NfcStickersScreen(
    stickers: List<NfcStickerEntity>,
    folders: List<LocalMusicFolder>,
    appLanguage: AppLanguage,
    onSave: (uid: String, folder: LocalMusicFolder, label: String) -> Unit,
    onDelete: (String) -> Unit,
    onUpdate: (uid: String, label: String, folderId: String, folderPath: String) -> Unit,
    onScanFolders: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val adapter = remember(context) { NfcAdapter.getDefaultAdapter(context) }
    fun str(key: String) = NaviromStrings.get(key, appLanguage)

    var selectedFolder by remember { mutableStateOf<LocalMusicFolder?>(null) }
    var waitingForTag by remember { mutableStateOf(false) }
    var pendingTagUid by remember { mutableStateOf<String?>(null) }
    var pendingNdefWarning by remember { mutableStateOf(false) }
    var showFolderPicker by remember { mutableStateOf(false) }
    var pendingDuplicate by remember { mutableStateOf<NfcStickerEntity?>(null) }
    var editing by remember { mutableStateOf<NfcStickerEntity?>(null) }
    var deleting by remember { mutableStateOf<NfcStickerEntity?>(null) }
    var stickerName by remember { mutableStateOf("") }

    BackHandler(enabled = true, onBack = onBack)

    DisposableEffect(waitingForTag, adapter, activity) {
        if (waitingForTag && adapter != null && activity != null) {
            val callback = NfcAdapter.ReaderCallback { tag: Tag ->
                val uid = NfcTagUid.normalize(tag.id)
                val hasNdef = try {
                    Ndef.get(tag)?.cachedNdefMessage != null
                } catch (_: Exception) {
                    false
                }
                Handler(Looper.getMainLooper()).post {
                    if (uid != null) {
                        pendingTagUid = uid
                        pendingNdefWarning = hasNdef
                        val duplicate = stickers.firstOrNull { it.uid == uid }
                        if (duplicate != null) pendingDuplicate = duplicate
                        waitingForTag = false
                    }
                }
            }
            try {
                adapter.enableReaderMode(
                    activity as Activity,
                    callback,
                    NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or
                        NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V,
                    Bundle()
                )
            } catch (_: Exception) {
                waitingForTag = false
            }
        }
        onDispose {
            if (waitingForTag && adapter != null && activity != null) {
                try { adapter.disableReaderMode(activity as Activity) } catch (_: Exception) {}
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize().testTag("nfc_stickers_screen"),
        topBar = {
            TopAppBar(
                title = { Text(str("nfc_stickers_title")) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = str("exit_dialog_cancel"))
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            selectedFolder = null
                            stickerName = ""
                            if (folders.isEmpty()) onScanFolders() else showFolderPicker = true
                        },
                        enabled = adapter != null
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = str("nfc_sticker_add"))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(str("nfc_sticker_screen_hint"), style = MaterialTheme.typography.bodyMedium)
            if (adapter == null) {
                Text(str("nfc_sticker_no_hardware"), color = MaterialTheme.colorScheme.error)
            } else if (stickers.isEmpty()) {
                Text(str("nfc_stickers_empty"), style = MaterialTheme.typography.bodyLarge)
            }
            if (stickers.isEmpty() && folders.isEmpty()) {
                OutlinedButton(onClick = onScanFolders) { Text(str("sleep_timer_scan_folders")) }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(stickers, key = { it.uid }) { sticker ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(sticker.label, fontWeight = FontWeight.SemiBold)
                                    Text(sticker.folderPath, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        sticker.lastTriggeredAt?.let { str("nfc_sticker_last_used") + ": " +
                                            android.text.format.DateFormat.getMediumDateFormat(context).format(it) + " " +
                                            android.text.format.DateFormat.getTimeFormat(context).format(it)
                                        } ?: str("nfc_sticker_never_used"),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                IconButton(onClick = {
                                    editing = sticker
                                    stickerName = sticker.label
                                    selectedFolder = folders.firstOrNull { it.id == sticker.folderId || it.path == sticker.folderPath }
                                }) { Icon(Icons.Filled.Edit, contentDescription = str("nfc_sticker_rename")) }
                                IconButton(onClick = { deleting = sticker }) {
                                    Icon(Icons.Filled.Delete, contentDescription = str("nfc_sticker_delete"))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFolderPicker) {
        AlertDialog(
            onDismissRequest = { showFolderPicker = false },
            title = { Text(str("nfc_sticker_choose_folder")) },
            text = {
                if (folders.isEmpty()) {
                    Text(str("sleep_timer_no_folders"))
                } else LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(folders, key = { it.id }) { folder ->
                        Column(
                            modifier = Modifier.fillMaxWidth().clickable {
                                selectedFolder = folder
                                stickerName = folder.name
                                showFolderPicker = false
                                if (editing == null) waitingForTag = true
                            }.padding(vertical = 10.dp)
                        ) {
                            Text(folder.name, fontWeight = FontWeight.SemiBold)
                            Text(folder.displayPath, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (folders.isEmpty()) onScanFolders()
                    showFolderPicker = false
                }) { Text(str("exit_dialog_cancel")) }
            }
        )
    }

    if (waitingForTag) {
        AlertDialog(
            onDismissRequest = { waitingForTag = false; selectedFolder = null },
            title = { Text(str("nfc_sticker_add")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(str("nfc_sticker_hold"))
                    Text(str("nfc_sticker_scanning"), style = MaterialTheme.typography.bodyMedium)
                    Text(str("nfc_sticker_ndef_warning"), style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = stickerName,
                        onValueChange = { stickerName = it },
                        label = { Text(str("nfc_sticker_name_label")) },
                        singleLine = true
                    )
                }
            },
            confirmButton = { TextButton(onClick = { waitingForTag = false; selectedFolder = null }) { Text(str("exit_dialog_cancel")) } }
        )
    }

    if (pendingTagUid != null) {
        LaunchedEffect(pendingTagUid) {
            if (pendingTagUid != null && NfcStickerRegistrationPolicy.saveImmediately(
                    hasNdef = pendingNdefWarning,
                    isDuplicate = pendingDuplicate != null
                )
            ) {
                val uid = pendingTagUid!!
                selectedFolder?.let { onSave(uid, it, stickerName.ifBlank { it.name }) }
                waitingForTag = false
                pendingTagUid = null
            }
        }
    }

    if (pendingNdefWarning && pendingTagUid != null) {
        AlertDialog(
            onDismissRequest = {
                pendingNdefWarning = false
                pendingTagUid = null
                pendingDuplicate = null
                waitingForTag = false
            },
            title = { Text(str("nfc_sticker_ndef_warning")) },
            text = { Text(str("nfc_sticker_ndef_warning")) },
            confirmButton = {
                TextButton(onClick = {
                    val uid = pendingTagUid
                    if (pendingDuplicate == null) {
                        selectedFolder?.let { folder ->
                            if (uid != null) onSave(uid, folder, stickerName.ifBlank { folder.name })
                        }
                        pendingTagUid = null
                        waitingForTag = false
                    }
                    pendingNdefWarning = false
                }) { Text(str("nfc_sticker_save")) }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingNdefWarning = false
                    pendingTagUid = null
                    pendingDuplicate = null
                    waitingForTag = false
                }) {
                    Text(str("exit_dialog_cancel"))
                }
            }
        )
    }

    if (pendingDuplicate != null) {
        AlertDialog(
            onDismissRequest = {
                pendingDuplicate = null
                pendingNdefWarning = false
                pendingTagUid = null
                waitingForTag = false
            },
            title = { Text(str("nfc_sticker_exists")) },
            text = { Text(pendingDuplicate!!.label) },
            confirmButton = {
                TextButton(onClick = {
                    val uid = pendingTagUid
                    val folder = selectedFolder
                    if (uid != null && folder != null) onSave(uid, folder, stickerName.ifBlank { folder.name })
                    pendingDuplicate = null
                    pendingNdefWarning = false
                    pendingTagUid = null
                    waitingForTag = false
                }) { Text(str("nfc_sticker_replace")) }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingDuplicate = null
                    pendingNdefWarning = false
                    pendingTagUid = null
                    waitingForTag = false
                }) {
                    Text(str("exit_dialog_cancel"))
                }
            }
        )
    }

    editing?.let { sticker ->
        AlertDialog(
            onDismissRequest = { editing = null; selectedFolder = null },
            title = { Text(str("nfc_sticker_rename")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = stickerName, onValueChange = { stickerName = it }, label = { Text(str("nfc_sticker_name_label")) })
                    Text(str("nfc_sticker_folder_label"), style = MaterialTheme.typography.labelLarge)
                    LazyColumn(modifier = Modifier.heightIn(max = 240.dp)) {
                        items(folders, key = { it.id }) { folder ->
                            Text(
                                folder.displayPath,
                                modifier = Modifier.fillMaxWidth().clickable { selectedFolder = folder }.padding(8.dp),
                                color = if (selectedFolder?.id == folder.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val choice = NfcStickerEditSelection.resolve(
                        selectedFolder,
                        sticker.folderId,
                        sticker.folderPath
                    )
                    val folderName = selectedFolder?.name ?: sticker.label
                    onUpdate(sticker.uid, stickerName.ifBlank { folderName }, choice.folderId, choice.folderPath)
                    editing = null
                    selectedFolder = null
                }) { Text(str("nfc_sticker_save")) }
            },
            dismissButton = { TextButton(onClick = { editing = null; selectedFolder = null }) { Text(str("exit_dialog_cancel")) } }
        )
    }

    deleting?.let { sticker ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(str("nfc_sticker_delete")) },
            text = { Text(str("nfc_sticker_delete_confirm")) },
            confirmButton = {
                TextButton(onClick = { onDelete(sticker.uid); deleting = null }) { Text(str("nfc_sticker_delete")) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(str("exit_dialog_cancel")) } }
        )
    }

}
