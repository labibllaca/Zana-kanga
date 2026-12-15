package com.labix

import com.labix.navirom.ui.AppLanguage
import com.labix.navirom.ui.NaviromStrings
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepTimerStringsTest {
    private val keys = listOf(
        "sleep_timer_lock_screen", "sleep_timer_lock_screen_desc",
        "sleep_timer_random_folder", "sleep_timer_random_folder_desc",
        "sleep_timer_choose_folder", "sleep_timer_no_folders",
        "sleep_timer_scan_folders", "sleep_timer_device_admin_inactive",
        "sleep_timer_device_admin_active"
    )

    @Test fun everySleepTimerKeyExistsInEveryLanguage() {
        AppLanguage.entries.forEach { language ->
            keys.forEach { key ->
                assertTrue("Missing $key in $language", NaviromStrings.contains(key, language))
            }
        }
    }
}
