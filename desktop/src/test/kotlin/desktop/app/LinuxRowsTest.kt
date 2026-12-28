package desktop.app

import com.prism.music.R
import com.prism.music.tr
import desktop.ui.settings.DesktopWords
import desktop.ui.settings.SettingsIndexData
import desktop.ui.settings.SettingsSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a Linux computer leaves out of Settings, and when Prism may keep playing in a tray. */
class LinuxRowsTest {
    @Test fun aTrayIsOnlyAskedAboutOnLinux() {
        assertTrue(Os.trayWorks(linux = false) { false })
        assertTrue(Os.trayWorks(linux = true) { true })
        assertFalse(Os.trayWorks(linux = true) { false })
        assertFalse(Os.trayWorks(linux = true) { error("no display") })
    }

    @Test fun gamescopeNeverProbesAwtOrHidesTheMainWindow() {
        val environments = listOf(
            mapOf("GAMESCOPE_WAYLAND_DISPLAY" to "gamescope-0"),
            mapOf("STEAM_GAME_DISPLAY_0" to ":1"),
            mapOf("XDG_CURRENT_DESKTOP" to "KDE:Gamescope"),
            mapOf("XDG_SESSION_DESKTOP" to "gamescope"),
        )
        for (env in environments) {
            var called = false
            val tray = Os.trayWorks(linux = true, env = env) { called = true; true }
            assertFalse("AWT must not be probed in Gamescope", called)
            assertFalse(tray)
            assertEquals(WindowCloseAction.QUIT, windowCloseAction(true && tray))
        }
    }

    @Test fun ordinaryDesktopsKeepTrayPreference() {
        val env = mapOf("SteamDeck" to "1", "XDG_CURRENT_DESKTOP" to "KDE", "GAMESCOPE_WAYLAND_DISPLAY" to "")
        var called = false
        val tray = Os.trayWorks(linux = true, env = env) { called = true; true }
        assertTrue(called)
        assertTrue(tray)
        assertEquals(WindowCloseAction.HIDE_TO_TRAY, windowCloseAction(true && tray))
        assertEquals(WindowCloseAction.QUIT, windowCloseAction(false && tray))
        assertFalse(Os.trayWorks(linux = true, env = env) { false })
        assertTrue(Os.trayWorks(linux = false, env = mapOf("XDG_CURRENT_DESKTOP" to "gamescope")) { false })
    }

    @Test fun windowsHidesNothing() {
        assertEquals(emptySet<String>(), SettingsSearch.hiddenHere(linux = false, tray = true))
    }

    @Test fun linuxHidesWhatOnlyWindowsCanDo() {
        val withTray = SettingsSearch.hiddenHere(linux = true, tray = true)
        assertEquals(setOf(tr(R.string.cn_discord_show), DesktopWords.KEEP_SCREEN_ON, tr(R.string.output_device), tr(R.string.d_hotkeys), tr(R.string.d_hotkeys_switch)), withTray)
        val without = SettingsSearch.hiddenHere(linux = true, tray = false)
        assertTrue(without.containsAll(withTray + DesktopWords.CLOSE_BUTTON + DesktopWords.WINDOWS_NOTIFICATION + tr(R.string.milestone_notification)))
    }

    /** Every name hidden is a row search knows, or hiding it would do nothing. */
    @Test fun theHiddenNamesAreRealRows() {
        // The public search list is already filtered for the host OS. Check the raw index instead.
        val titles = SettingsIndexData.entries().map { it.third }.toSet()
        assertEquals(emptySet<String>(), SettingsSearch.hiddenHere(linux = true, tray = false) - titles)
        assertTrue(SettingsSearch.all.none { it.title in SettingsSearch.hiddenHere() })
    }
}
