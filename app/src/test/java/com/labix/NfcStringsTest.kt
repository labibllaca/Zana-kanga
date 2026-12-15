package com.labix

import com.labix.navirom.ui.AppLanguage
import com.labix.navirom.ui.NaviromStrings
import org.junit.Assert.assertTrue
import org.junit.Test

class NfcStringsTest {
    private val keys = listOf(
        "exit_dialog_cancel", "exit_dialog_confirm",
        "nfc_stickers_title", "nfc_stickers_row_hint", "nfc_stickers_empty",
        "nfc_sticker_add", "nfc_sticker_choose_folder", "nfc_sticker_hold",
        "nfc_sticker_hold_to_update", "nfc_sticker_wrong_tag",
        "nfc_sticker_scanning", "nfc_sticker_no_hardware", "nfc_sticker_screen_hint",
        "nfc_sticker_rename", "nfc_sticker_change_folder", "nfc_sticker_delete",
        "nfc_sticker_delete_confirm", "nfc_sticker_exists", "nfc_sticker_replace",
        "nfc_sticker_ndef_warning", "nfc_sticker_last_used", "nfc_sticker_registered",
        "nfc_sticker_overwrite_title", "nfc_sticker_write_confirm", "nfc_sticker_write_progress",
        "nfc_sticker_write_unsupported", "nfc_sticker_write_read_only", "nfc_sticker_write_too_small",
        "nfc_sticker_write_failed", "nfc_sticker_retry",
        "nfc_sticker_never_used", "nfc_sticker_name_label", "nfc_sticker_folder_label",
        "nfc_greeting_no_tracks",
        "sleep_history_title", "sleep_history_night_first", "sleep_history_week",
        "sleep_history_month", "sleep_history_previous", "sleep_history_next",
        "sleep_history_average", "sleep_history_nights_logged", "sleep_history_earliest",
        "sleep_history_latest", "sleep_history_clear", "sleep_history_clear_confirm",
        "sleep_history_empty"
    )

    @Test
    fun everyNfcKeyExistsInEveryLanguage() {
        AppLanguage.entries.forEach { language ->
            keys.forEach { key ->
                assertTrue("Missing $key in $language", NaviromStrings.contains(key, language))
            }
        }
    }
}
