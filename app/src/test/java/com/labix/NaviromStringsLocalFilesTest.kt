package com.labix

import com.labix.navirom.ui.AppLanguage
import com.labix.navirom.ui.NaviromStrings
import org.junit.Assert.assertTrue
import org.junit.Test

class NaviromStringsLocalFilesTest {
    private val keys = listOf(
        "local_tab_folders",
        "local_files_search_hint",
        "local_no_songs",
        "local_no_albums",
        "local_no_artists",
        "sort_oldest",
        "sort_name_desc",
        "sort_duration_longest",
        "sort_duration_shortest",
        "sort_control"
    )

    @Test
    fun everyLocalFilesKeyExistsInEveryLanguage() {
        AppLanguage.entries.forEach { language ->
            keys.forEach { key ->
                assertTrue("Missing $key in $language", NaviromStrings.contains(key, language))
            }
        }
    }
}
