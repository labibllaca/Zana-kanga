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
import com.labix.navirom.data.nfc.NfcStickerCommand
import com.labix.navirom.data.nfc.NfcStickerTagWriter
import com.labix.navirom.data.nfc.NfcTagUid
import com.labix.navirom.data.nfc.NfcStickerWriteResult
import com.labix.navirom.ui.AppLanguage
import com.labix.navirom.ui.NaviromStrings
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NfcStickersScreen(
    stickers: List<NfcStickerEntity>,
    folders: List<LocalMusicFolder>,
    appLanguage: AppLanguage,
    userName: String,
    onUserNameChange: (String) -> Unit,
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
    var pendingTag by remember { mutableStateOf<Tag?>(null) }
    var pendingNdefWarning by remember { mutableStateOf(false) }
    var showFolderPicker by remember { mutableStateOf(false) }
    var pendingDuplicate by remember { mutableStateOf<NfcStickerEntity?>(null) }
    var pendingEditSticker by remember { mutableStateOf<NfcStickerEntity?>(null) }
    var wrongTagScanned by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<NfcStickerEntity?>(null) }
    var deleting by remember { mutableStateOf<NfcStickerEntity?>(null) }
    var stickerName by remember { mutableStateOf("") }
    var writeResult by remember { mutableStateOf<NfcStickerWriteResult?>(null) }
    var isWriting by remember { mutableStateOf(false) }
    var readerSession by remember { mutableIntStateOf(0) }

    fun clearPendingTag() {
        pendingTagUid = null
        pendingTag = null
        pendingNdefWarning = false
        pendingDuplicate = null
        pendingEditSticker = null
        wrongTagScanned = false
        writeResult = null
        waitingForTag = false
        selectedFolder = null
    }

    suspend fun writeSticker(tag: Tag, uid: String, folder: LocalMusicFolder) {
        isWriting = true
        writeResult = null
        val result = NfcStickerRegistrationFlow.writeThenRegister(
            write = { NfcStickerTagWriter.write(tag, NfcStickerCommand(folder.path)) },
            register = {
                val label = stickerName.ifBlank { folder.name }
                val editingSticker = pendingEditSticker
                if (editingSticker == null) onSave(uid, folder, label)
                else onUpdate(editingSticker.uid, label, folder.id, folder.path)
            }
        )
        isWriting = false
        if (result == NfcStickerWriteResult.Success) clearPendingTag() else writeResult = result
    }

    val readerEnabled = NfcStickerReaderPolicy.readerEnabled(
        waitingForTag = waitingForTag,
        hasPendingTag = pendingTag != null
    )

    BackHandler(enabled = true) {
        if (NfcStickerReaderPolicy.backAllowed(isWriting)) onBack()
    }

    DisposableEffect(readerEnabled, readerSession, adapter, activity) {
        if (readerEnabled && adapter != null && activity != null) {
            val tagCaptured = AtomicBoolean(false)
            val callback = NfcAdapter.ReaderCallback { tag: Tag ->
                val uid = NfcTagUid.normalize(tag.id)
                if (uid == null || !tagCaptured.compareAndSet(false, true)) return@ReaderCallback
                val hasNdef = try {
                    Ndef.get(tag)?.cachedNdefMessage != null
                } catch (_: Exception) {
                    false
                }
                Handler(Looper.getMainLooper()).post {
                    if (pendingEditSticker?.uid?.let { !NfcStickerEditSelection.isExpectedTag(it, uid) } == true) {
                        tagCaptured.set(false)
                        wrongTagScanned = true
                        waitingForTag = true
                    } else if (pendingTagUid == null) {
                        pendingTagUid = uid
                        pendingTag = tag
                        pendingNdefWarning = hasNdef
                        pendingDuplicate = stickers.firstOrNull { it.uid == uid }
                            ?.takeUnless { it.uid == pendingEditSticker?.uid }
                        wrongTagScanned = false
                        writeResult = null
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
            if (readerEnabled && adapter != null && activity != null) {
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
                            pendingEditSticker = null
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
            OutlinedTextField(
                value = userName,
                onValueChange = onUserNameChange,
                label = { Text(str("nfc_greeting_name_label")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("nfc_greeting_name_input")
            )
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
            onDismissRequest = ::clearPendingTag,
            title = { Text(str(if (pendingEditSticker == null) "nfc_sticker_add" else "nfc_sticker_change_folder")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(str(if (pendingEditSticker == null) "nfc_sticker_hold" else "nfc_sticker_hold_to_update"))
                    if (wrongTagScanned) {
                        Text(str("nfc_sticker_wrong_tag"), color = MaterialTheme.colorScheme.error)
                    }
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
            confirmButton = { TextButton(onClick = ::clearPendingTag) { Text(str("exit_dialog_cancel")) } }
        )
    }

    LaunchedEffect(pendingTagUid, pendingNdefWarning, pendingDuplicate) {
        val tag = pendingTag
        val uid = pendingTagUid
        val folder = selectedFolder
        if (tag != null && uid != null && folder != null && !pendingNdefWarning && pendingDuplicate == null) {
            writeSticker(tag, uid, folder)
        }
    }

    if ((pendingNdefWarning || pendingDuplicate != null) && pendingTagUid != null) {
        AlertDialog(
            onDismissRequest = ::clearPendingTag,
            title = { Text(if (pendingDuplicate != null) str("nfc_sticker_exists") else str("nfc_sticker_overwrite_title")) },
            text = {
                Text(
                    listOfNotNull(
                        pendingDuplicate?.label,
                        if (pendingNdefWarning) str("nfc_sticker_ndef_warning") else null
                    ).distinct().joinToString("\n\n")
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingNdefWarning = false
                    pendingDuplicate = null
                }) { Text(str(if (pendingDuplicate != null) "nfc_sticker_replace" else "nfc_sticker_write_confirm")) }
            },
            dismissButton = {
                TextButton(onClick = ::clearPendingTag) {
                    Text(str("exit_dialog_cancel"))
                }
            }
        )
    }

    if (isWriting) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(str("nfc_sticker_add")) },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator()
                    Text(str("nfc_sticker_write_progress"))
                }
            },
            confirmButton = {}
        )
    }

    writeResult?.let { result ->
        AlertDialog(
            onDismissRequest = ::clearPendingTag,
            title = { Text(str("nfc_sticker_add")) },
            text = { Text(str(result.messageKey ?: "nfc_sticker_write_failed")) },
            confirmButton = {
                TextButton(
                    enabled = pendingTag != null && pendingTagUid != null && selectedFolder != null,
                    onClick = {
                        pendingTag = null
                        pendingTagUid = null
                        pendingNdefWarning = false
                        pendingDuplicate = null
                        writeResult = null
                        readerSession += 1
                        waitingForTag = true
                    }
                ) { Text(str("nfc_sticker_retry")) }
            },
            dismissButton = { TextButton(onClick = ::clearPendingTag) { Text(str("exit_dialog_cancel")) } }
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
                    editing = null
                    if (NfcStickerEditSelection.requiresTagRewrite(sticker.folderPath, choice)) {
                        pendingEditSticker = sticker
                        wrongTagScanned = false
                        waitingForTag = true
                    } else {
                        onUpdate(sticker.uid, stickerName.ifBlank { folderName }, choice.folderId, choice.folderPath)
                        selectedFolder = null
                    }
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
