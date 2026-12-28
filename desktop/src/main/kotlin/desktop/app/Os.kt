package desktop.app

/** Which system Prism runs on, asked in one place by the parts that only one of them has. */
internal object Os {
    val isWindows: Boolean = System.getProperty("os.name").orEmpty().startsWith("Windows")
    val isLinux: Boolean = System.getProperty("os.name").orEmpty().startsWith("Linux", ignoreCase = true)

    // Gamescope can advertise a tray that refuses to embed an AWT icon (Yigder/Prism#897).
    // SteamDeck=1 alone is not enough: Steam Deck Desktop Mode can have a working tray.
    fun isGamescope(env: Map<String, String>): Boolean =
        !env["GAMESCOPE_WAYLAND_DISPLAY"].isNullOrBlank() ||
            !env["STEAM_GAME_DISPLAY_0"].isNullOrBlank() ||
            listOf("XDG_CURRENT_DESKTOP", "XDG_SESSION_DESKTOP").any { key ->
                env[key]?.split(':')?.any { it.trim().equals("gamescope", ignoreCase = true) } == true
            }

    /**
     * Whether there's a tray to keep playing in and to show notifications from. Gamescope is
     * excluded before calling AWT, since isSupported() can falsely report success there.
     * Ordinary desktops retain the existing tray behaviour.
     */
    val trayWorks: Boolean by lazy { trayWorks(isLinux, System.getenv()) { java.awt.SystemTray.isSupported() } }

    fun trayWorks(
        linux: Boolean,
        env: Map<String, String> = emptyMap(),
        supported: () -> Boolean,
    ): Boolean = !linux || (!isGamescope(env) && runCatching(supported).getOrDefault(false))
}
