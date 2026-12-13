package com.gamepresence

import android.content.Context

/**
 * Persistent configuration.
 *
 * [userGames] holds package -> display name for games the user added or renamed
 * themselves. Built-in games can be switched off, which is stored in
 * [disabledBuiltins].
 */
class Prefs(context: Context) {

    private val sp = context.getSharedPreferences("gamepresence", Context.MODE_PRIVATE)

    var appId: String
        get() = sp.getString("app_id", "") ?: ""
        set(value) {
            sp.edit().putString("app_id", value.trim()).apply()
        }

    var detectionEnabled: Boolean
        get() = sp.getBoolean("detection", false)
        set(value) {
            sp.edit().putBoolean("detection", value).apply()
        }

    var lastGamePackage: String?
        get() = sp.getString("last_game", null)
        set(value) {
            sp.edit().putString("last_game", value).apply()
        }

    fun userGames(): MutableMap<String, String> {
        val raw = sp.getString("user_games", "") ?: ""
        val out = LinkedHashMap<String, String>()
        if (raw.isEmpty()) return out
        raw.split("\n").forEach { line ->
            val idx = line.indexOf('|')
            if (idx > 0) out[line.substring(0, idx)] = line.substring(idx + 1)
        }
        return out
    }

    fun setUserGame(pkg: String, name: String) {
        val map = userGames()
        if (name.isBlank()) map.remove(pkg) else map[pkg] = name.trim()
        saveUserGames(map)
    }

    fun removeUserGame(pkg: String) {
        val map = userGames()
        map.remove(pkg)
        saveUserGames(map)
    }

    private fun saveUserGames(map: Map<String, String>) {
        sp.edit()
            .putString("user_games", map.entries.joinToString("\n") { "${it.key}|${it.value}" })
            .apply()
    }

    fun disabledBuiltins(): MutableSet<String> =
        (sp.getStringSet("disabled_builtins", emptySet()) ?: emptySet()).toMutableSet()

    fun setBuiltinEnabled(pkg: String, enabled: Boolean) {
        val set = disabledBuiltins()
        if (enabled) set.remove(pkg) else set.add(pkg)
        sp.edit().putStringSet("disabled_builtins", set).apply()
    }
}
