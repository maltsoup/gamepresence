package com.gamepresence

import java.lang.reflect.Method
import java.lang.reflect.Proxy

/**
 * Publishes presence through the Discord Social SDK (`app/libs/discord-social-sdk.aar`).
 *
 * No developer account is involved: every game Discord already tracks has its own
 * registered application, so presence is published under that id and Discord draws
 * the real name and artwork. [DiscordCatalog] holds that map.
 *
 * An application id entered in the app wins over the catalogue, which is how you
 * publish everything under a single app of your own instead.
 *
 * The SDK ships as a binary, so its Java surface is not pinned at compile time —
 * calls go through reflection and every failure is logged with the method that was
 * attempted. That keeps the project building without the AAR and turns the last
 * mile into reading the log instead of guessing.
 */
class SdkPublisher(
    private val overrideAppId: String?,
    private val log: RingLog,
) : Publisher {

    override val name: String = "Discord Social SDK"
    override var status: String = "starting"
        private set

    private var client: Any? = null
    private var clientAppId: String? = null
    private var activityClass: Class<*>? = null
    private var timestampsClass: Class<*>? = null
    private var platformClass: Class<*>? = null
    private var lastPublished: String? = null

    override fun start() {
        try {
            Class.forName("com.discord.socialsdk.Client")
            activityClass = Class.forName("com.discord.socialsdk.Activity")
            timestampsClass = optional("com.discord.socialsdk.ActivityTimestamps")
            platformClass = optional("com.discord.socialsdk.ActivityGamePlatforms")
            status = if (overrideAppId != null) {
                "ready · own app $overrideAppId"
            } else {
                "ready · per-game apps"
            }
            log.add("SDK: loaded, ${status.removePrefix("ready · ")}")
        } catch (t: Throwable) {
            status = "SDK missing (${t.javaClass.simpleName})"
            log.add("SDK: $status")
        }
    }

    override fun publish(game: GameInfo) {
        val appId = overrideAppId ?: game.discordId
        if (appId == null) {
            status = "no Discord app for ${game.name}"
            log.add("SDK: ${game.name} has no Discord application — add an id in Settings to publish it")
            return
        }
        if (lastPublished == "${game.pkg}@$appId") return
        if (!ensureClient(appId)) return

        try {
            val a = activityClass?.getDeclaredConstructor()?.newInstance() ?: run {
                status = "Activity not constructible"
                return
            }

            if (!call(a, "setType", listOf("Playing"))) call(a, "setType", listOf(0))
            call(a, "setName", listOf(game.name))
            call(a, "setDetails", listOf(game.name))
            if (!call(a, "setState", listOf("Android"))) call(a, "setState", listOf("Mobile"))
            platformClass?.let { pc ->
                enumValue(pc, "Android")?.let { call(a, "setSupportedPlatforms", listOf(it)) }
            }
            timestampsClass?.let { tc ->
                runCatching { tc.getDeclaredConstructor().newInstance() }.getOrNull()?.let { ts ->
                    call(ts, "setStart", listOf(System.currentTimeMillis() / 1000))
                    call(a, "setTimestamps", listOf(ts))
                }
            }

            val sent = call(client, "updateRichPresence", listOf(a, CALLBACK)) ||
                call(client, "updateRichPresence", listOf(a))
            if (sent) {
                lastPublished = "${game.pkg}@$appId"
                status = "showing ${game.name}"
                log.add("SDK → ${game.name} as app $appId")
            } else {
                status = "updateRichPresence not found"
                log.add("SDK: no updateRichPresence(Activity, …) — dumping methods")
                activityClass?.let { dump(it, "Activity") }
                client?.let { dump(it.javaClass, "Client") }
            }
        } catch (t: Throwable) {
            status = "publish failed (${t.javaClass.simpleName})"
            log.add("SDK: ${game.name} failed: ${t.message ?: t}")
        }
    }

    override fun clear() {
        val c = client ?: return
        lastPublished = null
        val cleared = call(c, "clearRichPresence", emptyList()) || run {
            val a = activityClass?.getDeclaredConstructor()?.newInstance() ?: return@run false
            call(c, "updateRichPresence", listOf(a, CALLBACK)) || call(c, "updateRichPresence", listOf(a))
        }
        status = if (cleared) "idle" else "clear not supported"
    }

    override fun canPublish(game: GameInfo): Boolean =
        overrideAppId != null || game.discordId != null

    override fun stop() {
        client?.let {
            call(it, "disconnect", emptyList())
            call(it, "stop", emptyList())
        }
        client = null
        clientAppId = null
    }

    // ── Client lifecycle ──────────────────────────────────────────────────────

    /** The application id can change with every game, so the client is rebuilt. */
    private fun ensureClient(appId: String): Boolean {
        if (client != null && clientAppId == appId) return true
        stop()
        val cls = runCatching { Class.forName("com.discord.socialsdk.Client") }.getOrNull() ?: return false
        val c = newClient(cls) ?: run {
            log.add("SDK: could not construct Client")
            return false
        }
        val idSet = call(c, "setApplicationId", listOf(appId.toLong())) ||
            call(c, "setApplicationId", listOf(appId))
        if (!idSet) {
            log.add("SDK: Client has no usable setApplicationId — dumping methods")
            dump(cls, "Client")
            return false
        }
        client = c
        clientAppId = appId
        return true
    }

    private fun newClient(cls: Class<*>): Any? {
        runCatching { return cls.getDeclaredConstructor().newInstance() }
        runCatching { return cls.getDeclaredConstructor(Long::class.javaPrimitiveType).newInstance((clientAppId ?: "0").toLong()) }
        runCatching { return cls.getDeclaredConstructor(String::class.java).newInstance(clientAppId ?: "0") }
        return null
    }

    // ── Reflection plumbing ───────────────────────────────────────────────────

    private fun optional(name: String): Class<*>? = runCatching { Class.forName(name) }.getOrNull()

    private fun candidates(target: Any, methodName: String, argc: Int): List<Method> =
        (target.javaClass.methods + target.javaClass.declaredMethods)
            .filter { it.name == methodName && it.parameterCount == argc }
            .distinctBy { it.parameterTypes.joinToString(",") { p -> p.name } }

    private fun call(target: Any?, methodName: String, args: List<Any?>): Boolean {
        if (target == null) return false
        for (m in candidates(target, methodName, args.size)) {
            val coerced = ArrayList<Any?>(args.size)
            var ok = true
            m.parameterTypes.forEachIndexed { i, type ->
                val v = coerce(type, args[i])
                if (v === FAILED) ok = false else coerced.add(v)
            }
            if (!ok) continue
            try {
                m.isAccessible = true
                m.invoke(target, *coerced.toTypedArray())
                return true
            } catch (t: Throwable) {
                val cause = t.cause ?: t
                log.add("SDK: $methodName threw ${cause.javaClass.simpleName}: ${cause.message}")
            }
        }
        return false
    }

    private fun coerce(type: Class<*>, value: Any?): Any? {
        if (value === FAILED) return FAILED
        if (value === CALLBACK) return if (type.isInterface) proxyFor(type) else null
        if (value == null) return if (type.isPrimitive) FAILED else null
        if (type.isInstance(value)) return value

        if (type.isEnum) {
            val name = value.toString()
            return (type.enumConstants ?: emptyArray()).firstOrNull {
                (it as Enum<*>).name.equals(name, true) || it.toString().equals(name, true)
            } ?: FAILED
        }
        if (type == java.lang.Boolean.TYPE || type == java.lang.Boolean::class.java) {
            return when (value) {
                is Boolean -> value
                is Number -> value.toInt() != 0
                is String -> value.toBooleanStrictOrNull()
                else -> FAILED
            }
        }
        if (type == java.lang.Long.TYPE || type == java.lang.Long::class.java) {
            return when (value) {
                is Number -> value.toLong()
                is String -> value.toLongOrNull()
                else -> FAILED
            }
        }
        if (type == java.lang.Integer.TYPE || type == java.lang.Integer::class.java) {
            return when (value) {
                is Number -> value.toInt()
                is String -> value.toIntOrNull()
                else -> FAILED
            }
        }
        if (type == java.lang.Double.TYPE || type == java.lang.Double::class.java) {
            return if (value is Number) value.toDouble() else FAILED
        }
        if (type.isAssignableFrom(String::class.java)) return value.toString()
        return FAILED
    }

    private fun proxyFor(type: Class<*>): Any? = runCatching {
        Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, _ ->
            when (method.returnType) {
                java.lang.Void.TYPE -> null
                java.lang.Boolean.TYPE -> false
                java.lang.Integer.TYPE -> 0
                java.lang.Long.TYPE -> 0L
                else -> null
            }
        }
    }.getOrNull()

    private fun enumValue(cls: Class<*>, name: String): Any? = runCatching {
        (cls.enumConstants ?: emptyArray()).firstOrNull {
            (it as Enum<*>).name.equals(name, true) || it.toString().equals(name, true)
        }
    }.getOrNull()

    /** Logs the real method surface, which is what you need to finish the adapter. */
    private fun dump(cls: Class<*>, label: String) {
        val names = runCatching {
            cls.declaredMethods
                .map { "${it.name}(${it.parameterTypes.joinToString(",") { p -> p.simpleName }})" }
                .filter { it.contains("resence", true) || it.contains("ctivity", true) || it.contains("pplication", true) }
                .distinct().sorted().take(30)
        }.getOrElse { listOf("dump failed: ${it.message}") }
        log.add("SDK[$label] ${names.joinToString("  ")}")
    }

    companion object {
        private val FAILED = Any()
        private val CALLBACK = Any()

        fun available(): Boolean = runCatching { Class.forName("com.discord.socialsdk.Client") }.isSuccess
    }
}
