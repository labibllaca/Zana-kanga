package com.labix

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.labix.navirom.data.nfc.NfcStickerCommand
import com.labix.navirom.data.nfc.NfcStickerCommandCodec
import com.labix.navirom.data.nfc.NfcTagUid
import com.labix.navirom.player.NaviromPlaybackService
import com.labix.navirom.player.NfcTriggerRequestGate
import com.labix.navirom.ui.AppLanguage
import com.labix.navirom.ui.NaviromStrings
import com.labix.ui.theme.MyApplicationTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.lifecycle.lifecycleScope

class NfcTriggerActivity : ComponentActivity() {
    private var greetingName by mutableStateOf("")
    private var showGreeting by mutableStateOf(false)
    private var resultMessage by mutableStateOf<String?>(null)
    private var appLanguage = AppLanguage.ALBANIAN
    private var serviceReceiver: BroadcastReceiver? = null
    private var handledUid: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("navirom_prefs", Context.MODE_PRIVATE)
        greetingName = prefs.getString("user_custom_name", "")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: NaviromStrings.get("profile_default_name", loadLanguage(prefs))
        appLanguage = loadLanguage(prefs)

        setContent {
            MyApplicationTheme(darkTheme = false) {
                BackHandler(enabled = showGreeting) { }
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f)),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedVisibility(
                        visible = showGreeting,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 12.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 32.dp, vertical = 26.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${NaviromStrings.get("greeting_night", appLanguage)}, $greetingName",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                resultMessage?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                            }
                        }
                    }
                }
            }
            LaunchedEffect(showGreeting) {
                if (showGreeting) {
                    delay(2_800)
                    showGreeting = false
                    delay(200)
                    finish()
                }
            }
        }

        val filter = IntentFilter(NaviromPlaybackService.ACTION_NFC_STATUS)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.getStringExtra(NaviromPlaybackService.EXTRA_NFC_STATUS)) {
                    NaviromPlaybackService.NFC_STATUS_ACCEPTED -> showGreeting = true
                    NaviromPlaybackService.NFC_STATUS_NO_TRACKS -> {
                        showGreeting = true
                        resultMessage = NaviromStrings.get("nfc_greeting_no_tracks", appLanguage)
                    }
                    NaviromPlaybackService.NFC_STATUS_IGNORED -> {
                        finish()
                    }
                }
            }
        }
        serviceReceiver = receiver
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        handleTagIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleTagIntent(intent)
    }

    private fun handleTagIntent(intent: Intent?) {
        val action = intent?.action
        if (action != NfcAdapter.ACTION_TECH_DISCOVERED && action != NfcAdapter.ACTION_NDEF_DISCOVERED) {
            finish()
            return
        }
        val tag = getTagExtra(intent) ?: run { finish(); return }
        val uid = NfcTagUid.normalize(tag.id) ?: run { finish(); return }
        if (uid == handledUid) return
        handledUid = uid

        lifecycleScope.launch {
            val command = withContext(Dispatchers.IO) { readNaviromCommand(tag) }
            val serviceIntent = Intent(this@NfcTriggerActivity, NaviromPlaybackService::class.java)
                .setAction(NaviromPlaybackService.ACTION_NFC_TRIGGER)
                .putExtra(NaviromPlaybackService.EXTRA_NFC_STICKER_UID, uid)
                .putExtra(NaviromPlaybackService.EXTRA_NFC_COMMAND_FOLDER_PATH, command?.folderPath)
                .putExtra(NaviromPlaybackService.EXTRA_NFC_REQUEST_TOKEN, NfcTriggerRequestGate.issue(uid))
            try {
                ContextCompat.startForegroundService(this@NfcTriggerActivity, serviceIntent)
            } catch (_: Exception) {
                finish()
            }
        }
    }

    private fun readNaviromCommand(tag: Tag): NfcStickerCommand? {
        val ndef = try {
            Ndef.get(tag)
        } catch (_: Exception) {
            null
        } ?: return null

        return try {
            ndef.connect()
            ndef.ndefMessage?.records?.firstNotNullOfOrNull { record ->
                if (record.tnf == android.nfc.NdefRecord.TNF_MIME_MEDIA &&
                    record.type.toString(Charsets.US_ASCII) == NfcStickerCommandCodec.MIME_TYPE
                ) {
                    NfcStickerCommandCodec.decode(NfcStickerCommandCodec.MIME_TYPE, record.payload)
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        } finally {
            try {
                ndef.close()
            } catch (_: Exception) {
                // Ignore close errors; a read failure already falls back to UID registration.
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun getTagExtra(intent: Intent): Tag? = intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)

    private fun loadLanguage(prefs: android.content.SharedPreferences): AppLanguage = try {
        AppLanguage.valueOf(prefs.getString("app_language", AppLanguage.ALBANIAN.name) ?: AppLanguage.ALBANIAN.name)
    } catch (_: IllegalArgumentException) {
        AppLanguage.ALBANIAN
    }

    override fun onDestroy() {
        serviceReceiver?.let {
            try { unregisterReceiver(it) } catch (_: Exception) {}
        }
        serviceReceiver = null
        super.onDestroy()
    }
}
