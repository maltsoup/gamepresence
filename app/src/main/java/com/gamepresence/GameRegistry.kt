package com.gamepresence

/**
 * Decides whether a package counts as a game, and what to call it.
 *
 * User-supplied names win over the built-in list, so a built-in game can be
 * renamed without adding it twice.
 */
class GameRegistry(private val prefs: Prefs) {

    fun resolve(pkg: String): GameInfo? {
        prefs.userGames()[pkg]?.let { return GameInfo(pkg, it, builtin = false) }
        val builtin = BuiltinGames.map[pkg] ?: return null
        if (pkg in prefs.disabledBuiltins()) return null
        return GameInfo(pkg, builtin, builtin = true)
    }

    fun isGame(pkg: String): Boolean = resolve(pkg) != null

    fun all(): List<GameInfo> {
        val out = ArrayList<GameInfo>()
        val disabled = prefs.disabledBuiltins()
        for ((pkg, name) in BuiltinGames.map) {
            if (pkg in disabled) continue
            out.add(GameInfo(pkg, name, builtin = true))
        }
        for ((pkg, name) in prefs.userGames()) {
            if (out.any { it.pkg == pkg }) continue
            out.add(GameInfo(pkg, name, builtin = false))
        }
        return out.sortedBy { it.name.lowercase() }
    }
}
