package com.gamepresence

import android.Manifest
import android.app.AlertDialog
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var statusDot: View
    private lateinit var statusTitle: TextView
    private lateinit var statusDetail: TextView
    private lateinit var gamesContainer: LinearLayout
    private lateinit var logView: TextView
    private lateinit var startButton: TextView
    private lateinit var stopButton: TextView
    private lateinit var permissionNote: TextView
    private lateinit var appIdField: EditText
    private lateinit var discordNote: TextView

    private var allApps: List<InstalledApp> = emptyList()

    private val registry: GameRegistry get() = GameRegistry(App.prefs)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        App.log.listener = { lines ->
            runOnUiThread { logView.text = lines.takeLast(80).joinToString("\n") }
        }
        logView.text = App.log.snapshot().joinToString("\n")
        loadInstalledApps()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
        refreshPermissions()
        refreshGames()
    }

    override fun onDestroy() {
        App.log.listener = null
        super.onDestroy()
    }

    // ── UI construction ───────────────────────────────────────────────────────

    private fun buildUi() {
        val scroll = ScrollView(this).apply { setBackgroundColor(Ui.BG) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20f), dp(24f), dp(20f), dp(32f))
        }
        scroll.addView(root)
        setContentView(scroll)

        root.addView(Ui.text(this, "GamePresence", 26f, Ui.TEXT, bold = true))
        root.addView(
            Ui.text(this, "Publishes the game you are playing to Discord.", 13f, Ui.DIM)
                .apply { setPadding(0, dp(4f), 0, 0) }
        )

        // Status
        val statusCard = Ui.card(this).apply { setPadding(dp(16f), dp(16f), dp(16f), dp(16f)) }
        val statusRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        statusDot = Ui.dot(this, Ui.MUTED, 10f)
        statusRow.addView(statusDot)
        statusTitle = Ui.text(this, "Idle", 18f, Ui.TEXT, bold = true)
        statusRow.addView(statusTitle, LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(10f) })
        statusCard.addView(statusRow)
        statusDetail = Ui.text(this, "", 12f, Ui.DIM).apply { setPadding(0, dp(8f), 0, 0) }
        statusCard.addView(statusDetail)
        root.addView(statusCard, marginTop(14f))

        // Start / stop
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        startButton = Ui.button(this, "Start detecting")
        startButton.setOnClickListener { startDetection() }
        stopButton = Ui.button(this, "Stop", filled = false, tint = Ui.RED).apply {
            setTextColor(Ui.RED)
        }
        stopButton.setOnClickListener { stopDetection() }
        actions.addView(startButton, LinearLayout.LayoutParams(0, WRAP, 1f))
        actions.addView(stopButton, LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(10f) })
        root.addView(actions, marginTop(12f))

        // Permissions
        val permCard = Ui.card(this)
        permCard.addView(Ui.text(this, "PERMISSIONS", 10f, Ui.MUTED, bold = true))
        permissionNote = Ui.text(this, "", 12f, Ui.DIM).apply { setPadding(0, dp(8f), 0, dp(10f)) }
        permCard.addView(permissionNote)

        permCard.addView(permissionRow("Usage access", "Needed to see the foreground app") { openUsageAccess() })
        permCard.addView(permissionRow("Notifications", "Keeps the detector visible and alive") { askNotifications() })
        permCard.addView(permissionRow("Battery", "Stop Android from killing the detector") { askBattery() })
        root.addView(permCard, marginTop(14f))

        // Discord
        val discordCard = Ui.card(this)
        discordCard.addView(Ui.text(this, "DISCORD APPLICATION", 10f, Ui.MUTED, bold = true))
        discordNote = Ui.text(this, "", 12f, Ui.AMBER).apply { setPadding(0, dp(8f), 0, dp(10f)) }
        discordCard.addView(discordNote)
        appIdField = EditText(this).apply {
            hint = "optional application id"
            setText(App.prefs.appId)
            inputType = InputType.TYPE_CLASS_NUMBER
            setTextColor(Ui.TEXT)
            setHintTextColor(Ui.MUTED)
            setBackground(Ui.rounded(this@MainActivity, Ui.ELEVATED, 8f, 1f, Ui.BORDER))
            setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
        }
        discordCard.addView(appIdField)
        val idRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val saveId = Ui.button(this, "Save", filled = false)
        saveId.setOnClickListener {
            applyAppId(appIdField.text.toString().trim())
            Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
        }
        val clearId = Ui.button(this, "Clear", filled = false, tint = Ui.DIM).apply {
            setTextColor(Ui.DIM)
            setOnClickListener {
                appIdField.setText("")
                applyAppId("")
                Toast.makeText(this@MainActivity, "Using per-game apps", Toast.LENGTH_SHORT).show()
            }
        }
        idRow.addView(saveId, LinearLayout.LayoutParams(0, WRAP, 1f))
        idRow.addView(clearId, LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(10f) })
        discordCard.addView(idRow, marginTop(10f))
        root.addView(discordCard, marginTop(14f))

        // Games
        val gamesCard = Ui.card(this)
        val gamesHeader = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        gamesHeader.addView(Ui.text(this, "GAMES", 10f, Ui.MUTED, bold = true), LinearLayout.LayoutParams(0, WRAP, 1f))
        val add = Ui.text(this, "+ Add app", 12f, Ui.ACCENT, bold = true).apply {
            setPadding(dp(6f), dp(4f), 0, dp(4f)); isClickable = true
            setOnClickListener { showAddDialog() }
        }
        gamesHeader.addView(add)
        gamesCard.addView(gamesHeader)
        gamesCard.addView(
            Ui.text(this, "Published when it comes to the front. Long-press to rename.", 12f, Ui.DIM)
                .apply { setPadding(0, dp(6f), 0, dp(6f)) }
        )
        gamesContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        gamesCard.addView(gamesContainer)
        root.addView(gamesCard, marginTop(14f))

        // Log
        val logCard = Ui.card(this)
        val logHeader = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        logHeader.addView(Ui.text(this, "ACTIVITY", 10f, Ui.MUTED, bold = true), LinearLayout.LayoutParams(0, WRAP, 1f))
        val clear = Ui.text(this, "clear", 12f, Ui.DIM, bold = true).apply {
            isClickable = true
            setOnClickListener { App.log.clear() }
        }
        logHeader.addView(clear)
        logCard.addView(logHeader)
        logView = Ui.text(this, "…", 10f, Ui.DIM, mono = true).apply {
            setPadding(0, dp(10f), 0, 0)
        }
        logCard.addView(logView)
        root.addView(logCard, marginTop(14f))
    }

    private fun permissionRow(title: String, subtitle: String, onClick: () -> Unit): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8f), 0, dp(8f))
            isClickable = true
            setOnClickListener { onClick() }
        }
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        column.addView(Ui.text(this, title, 14f, Ui.TEXT))
        column.addView(Ui.text(this, subtitle, 11f, Ui.MUTED))
        row.addView(column, LinearLayout.LayoutParams(0, WRAP, 1f))
        row.addView(Ui.text(this, "›", 18f, Ui.DIM))
        return row
    }

    // ── Actions ───────────────────────────────────────────────────────────────

    private fun startDetection() {
        if (!UsageAccess.has(this)) {
            App.log.add("Usage access missing — opening settings")
            openUsageAccess()
            return
        }
        DetectService.start(this)
        App.prefs.detectionEnabled = true
        statusTitle.postDelayed({ refreshStatus() }, 300)
    }

    private fun stopDetection() {
        DetectService.stop(this)
        App.prefs.detectionEnabled = false
        statusTitle.postDelayed({ refreshStatus() }, 300)
    }

    private fun openUsageAccess() {
        try {
            startActivity(UsageAccess.settingsIntent())
        } catch (_: Throwable) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun askNotifications() {
        if (Build.VERSION.SDK_INT < 33) {
            Toast.makeText(this, "Not required on this Android version", Toast.LENGTH_SHORT).show()
            return
        }
        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 5)
    }

    private fun askBattery() {
        val pm = getSystemService(PowerManager::class.java)
        if (pm?.isIgnoringBatteryOptimizations(packageName) == true) {
            Toast.makeText(this, "Already unrestricted", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
            )
        } catch (_: Throwable) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    // ── State rendering ───────────────────────────────────────────────────────

    private fun refreshStatus() {
        val running = DetectService.alive
        val game = DetectService.currentGame
        statusDot.background = Ui.rounded(this, if (running) Ui.GREEN else Ui.MUTED, 10f)
        statusTitle.text = when {
            game != null -> "Playing ${game.name}"
            running -> "Watching for games"
            else -> "Idle"
        }
        statusDetail.text = statusLine(running)
        refreshDiscordNote()
        startButton.isEnabled = !running
        startButton.alpha = if (running) 0.4f else 1f
        stopButton.isEnabled = running
        stopButton.alpha = if (running) 1f else 0.4f
    }

    private fun statusLine(running: Boolean): String {
        val parts = ArrayList<String>(3)
        parts.add("${App.publisher.name}: ${App.publisher.status}")
        if (!running) parts.add("detection off")
        if (!UsageAccess.has(this)) parts.add("usage access missing")
        return parts.joinToString(" · ")
    }

    /**
     * Says, in plain words, whether this build can reach Discord at all. The SDK is a
     * binary that has to be compiled in, so a build without it detects games but sends
     * nothing — better to state that than to leave a status line to be interpreted.
     */
    private fun refreshDiscordNote() {
        if (!::discordNote.isInitialized) return
        val bundled = SdkPublisher.available()
        discordNote.text = if (bundled) {
            "Presence is sent through the Discord app already signed in on this phone. " +
                "An application id is optional: games Discord tracks use their own."
        } else {
            "This build was compiled without Discord's Social SDK, so nothing reaches Discord yet. " +
                "Detection is live and the Publisher line above names the application each game would " +
                "use. No application id is needed; only the SDK archive is missing."
        }
        discordNote.setTextColor(if (bundled) Ui.DIM else Ui.AMBER)
    }

    private fun applyAppId(value: String) {
        App.prefs.appId = value
        App.rebuildPublisher()
        App.log.add("Publisher → ${App.publisher.name}")
        if (DetectService.alive) {
            DetectService.stop(this)
            DetectService.start(this)
        }
        refreshStatus()
    }

    private fun refreshPermissions() {
        val usage = UsageAccess.has(this)
        val notifications = Build.VERSION.SDK_INT < 33 ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        val battery = getSystemService(PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(packageName) == true
        permissionNote.text = buildString {
            append(if (usage) "Usage access granted" else "Usage access missing")
            append(" · ")
            append(if (notifications) "notifications ok" else "notifications blocked")
            append(" · ")
            append(if (battery) "battery unrestricted" else "battery may kill the service")
        }
        permissionNote.setTextColor(if (usage) Ui.DIM else Ui.AMBER)
    }

    private fun refreshGames() {
        gamesContainer.removeAllViews()
        if (allApps.isEmpty()) {
            gamesContainer.addView(Ui.text(this, "Loading installed apps…", 12f, Ui.MUTED))
            return
        }
        val enabled = allApps
            .mapNotNull { app -> registry.resolve(app.pkg)?.let { app to it } }
            .sortedBy { it.second.name.lowercase() }

        if (enabled.isEmpty()) {
            gamesContainer.addView(
                Ui.text(this, "No games selected yet. Tap “+ Add app”.", 12f, Ui.MUTED)
            )
            return
        }
        enabled.forEach { (app, game) -> gamesContainer.addView(gameRow(app, game)) }
    }

    private fun gameRow(app: InstalledApp, game: GameInfo): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10f), 0, dp(10f))
        }
        val icon = android.widget.ImageView(this).apply {
            setImageDrawable(app.icon)
            layoutParams = LinearLayout.LayoutParams(dp(28f), dp(28f))
        }
        row.addView(icon)

        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        column.addView(Ui.text(this, game.name, 14f, Ui.TEXT))
        val publishable = App.publisher.canPublish(game)
        val subtitle = if (publishable) app.pkg else "${app.pkg} · needs an app id"
        column.addView(
            Ui.text(this, subtitle, 10f, if (publishable) Ui.MUTED else Ui.AMBER, mono = true)
        )
        row.addView(column, LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(12f) })

        val toggle = Switch(this).apply {
            isChecked = true
            setOnCheckedChangeListener { _, checked ->
                if (!checked) {
                    if (game.builtin) App.prefs.setBuiltinEnabled(game.pkg, false)
                    else App.prefs.removeUserGame(game.pkg)
                    App.log.add("Removed ${game.name}")
                    refreshGames()
                    refreshStatus()
                }
            }
        }
        row.addView(toggle)

        row.setOnLongClickListener {
            nameDialog(game.pkg, game.name)
            true
        }
        return row
    }

    /**
     * Names an app as a game. Any text is accepted, so a game that is in no list
     * anywhere still gets a presence line of your choosing.
     */
    private fun nameDialog(pkg: String, initial: String) {
        val input = EditText(this).apply {
            setText(initial)
            setTextColor(Ui.TEXT)
            setSelection(text.length)
            inputType = InputType.TYPE_CLASS_TEXT
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20f), 0, dp(20f), 0)
        }
        box.addView(
            Ui.text(this, "Shown to your friends as “Playing …”.", 12f, Ui.DIM)
                .apply { setPadding(0, 0, 0, dp(8f)) }
        )
        box.addView(input)

        AlertDialog.Builder(this)
            .setTitle("Game name")
            .setView(box)
            .setPositiveButton("Save") { _, _ ->
                val value = input.text.toString().trim()
                if (value.isNotEmpty()) {
                    App.prefs.setUserGame(pkg, value)
                    App.log.add("Tracking $value ($pkg)")
                }
                refreshGames()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ── Add game dialog ───────────────────────────────────────────────────────

    private fun showAddDialog() {
        if (allApps.isEmpty()) {
            Toast.makeText(this, "Still loading apps…", Toast.LENGTH_SHORT).show()
            return
        }
        val known = allApps.filter { !registry.isGame(it.pkg) }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), dp(8f), dp(16f), dp(8f))
        }
        val search = EditText(this).apply {
            hint = "Search apps"
            setHintTextColor(Ui.MUTED)
            setTextColor(Ui.TEXT)
        }
        container.addView(search)

        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { addView(list) }
        container.addView(scroll, LinearLayout.LayoutParams(MATCH, dp(360f)).apply { topMargin = dp(8f) })

        fun render(query: String) {
            list.removeAllViews()
            val q = query.trim().lowercase()
            known.filter { q.isEmpty() || it.label.lowercase().contains(q) }
                .take(80)
                .forEach { app ->
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(0, dp(9f), 0, dp(9f))
                        isClickable = true
                    }
                    val icon = android.widget.ImageView(this).apply {
                        setImageDrawable(app.icon)
                        layoutParams = LinearLayout.LayoutParams(dp(24f), dp(24f))
                    }
                    row.addView(icon)
                    val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                    column.addView(Ui.text(this, app.label, 14f, Ui.TEXT))
                    column.addView(Ui.text(this, app.pkg, 10f, Ui.MUTED, mono = true))
                    row.addView(column, LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(10f) })
                    row.setOnClickListener {
                        dialog.dismiss()
                        nameDialog(app.pkg, app.label)
                    }
                    list.addView(row)
                }
        }

        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) = render(s?.toString() ?: "")
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
        })
        render("")

        dialog = AlertDialog.Builder(this)
            .setTitle("Add a game")
            .setView(container)
            .setNegativeButton("Close", null)
            .create()
        dialog.show()
    }

    private lateinit var dialog: AlertDialog

    // ── Helpers ───────────────────────────────────────────────────────────────

    private fun loadInstalledApps() {
        Thread {
            val apps = runCatching { InstalledApps(this).query() }.getOrElse { emptyList() }
            runOnUiThread {
                allApps = apps
                refreshGames()
            }
        }.start()
    }

    private fun dp(value: Float): Int = Ui.dp(this, value)

    private fun marginTop(value: Float) = LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(value) }

    companion object {
        private const val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
        private const val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT
    }
}
