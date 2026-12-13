package com.gamepresence

import com.gamepresence.GameInfo
import com.gamepresence.Publisher
import com.gamepresence.RingLog
import java.lang.reflect.Method
import java.lang.reflect.Proxy

/**
 * Talks to the Discord Social SDK that ships as `app/libs/discord-social-sdk.aar`.
 *
 * The SDK is distributed as a binary from the Discord Developer Portal, so its
 * exact Java surface is not pinned here at compile time — every call goes
 * through reflection and every failure is logged with the class and method that
 * was attempted. That keeps the project building with or without the AAR, and
 * makes the last mile (finishing the adapter once you have the AAR) a matter of
 * reading the log instead of guessing.
 *
 * The flow mirrors Discord's documented "Rich Presence without authentication":
 *
 *     Client client = new Client();
 *     client.SetApplicationId(APP_ID);
 *     Activity a = new Activity();
 *     a.SetType(ActivityTypes.Playing);
 *     a.SetName("Clash Royale");
 *     client.UpdateRichPresence(a, callback);
 */
class SdkPublisher private constructor(
    private val appId: String,
    private val log: RingLog,
) : Publisher {

    override val name: String = "Discord Social SDK"
    override var status: String = "starting"
        private set

    private var client: Any? = null
    private var activityClass: Class<*>? = null
    private var timestampsClass: Class<*>? = null
    private var platformClass: Class<*>? = null
    private var lastPublished: String? = null

    override fun start() {
        try {
            val clientClass = Class.forName("com.discord.socialsdk.Client")
            activityClass = Class.forName("com.discord.socialsdk.Activity")
            timestampsClass = optional("com.discord.socialsdk.ActivityTimestamps")
            platformClass = optional("com.discord.socialsdk.ActivityGamePlatforms")

            val c = newClient(clientClass) ?: run {
                status = "could not construct Client"
                log.add("SDK: could not construct Client — tried () , (long) and (String)")
                return
            }
            val idSet = call(c, "setApplicationId", listOf(appId.toLong())) ||
                call(c, "setApplicationId", listOf(appId))
            if (!idSet) {
                status = "setApplicationId not found"
                log.add("SDK: Client has no usable setApplicationId — dumping methods")
                dump(clientClass, "Client")
                return
            }
            client = c
            status = "ready"
            log.add("SDK: client ready for application $appId")
        } catch (t: Throwable) {
            status = "unavailable (${t.javaClass.simpleName})"
            log.add("SDK: $status ${t.message ?: ""}")
        }
    }

    override fun publish(game: GameInfo) {
        val c = client
        if (c == null) {
            status = "not connected"
            log.add("SDK: publish skipped for ${game.name}, client missing")
            return
        }
        if (lastPublished == game.pkg) return
        try {
            val a = activityClass?.getDeclaredConstructor()?.newInstance() ?: run {
                status = "Activity not constructible"
                return
            }

            if (!call(a, "setType", listOf("Playing"))) call(a, "setType", listOf(0))
            if (!call(a, "setName", listOf(game.name))) {
                log.add("SDK: setName missing, title will fall back to the app name")
            }
            call(a, "setDetails", listOf(game.name))
            if (!call(a, "setState", listOf("Android"))) call(a, "setState", listOf("Mobile"))
            platformClass?.let { pc ->
                val android = enumValue(pc, "Android")
                if (android != null) call(a, "setSupportedPlatforms", listOf(android))
            }
            timestampsClass?.let { tc ->
                val ts = runCatching { tc.getDeclaredConstructor().newInstance() }.getOrNull()
                if (ts != null) {
                    call(ts, "setStart", listOf(System.currentTimeMillis() / 1000))
                    call(a, "setTimestamps", listOf(ts))
                }
            }

            val sent = call(c, "updateRichPresence", listOf(a, CALLBACK)) ||
                call(c, "updateRichPresence", listOf(a))
            if (sent) {
                lastPublished = game.pkg
                status = "showing ${game.name}"
                log.add("SDK → Playing ${game.name}  (${game.pkg})")
            } else {
                status = "updateRichPresence not found"
                log.add("SDK: no updateRichPresence(Activity, ...) on Client — dumping methods")
                activityClass?.let { dump(it, "Activity") }
                client?.let { dump(it.javaClass, "Client") }
            }
        } catch (t: Throwable) {
            status = "publish failed (${t.javaClass.simpleName})"
            log.add("SDK: publish failed for ${game.name}: ${t.message ?: t}")
        }
    }

    override fun clear() {
        val c = client ?: return
        lastPublished = null
        val cleared = call(c, "clearRichPresence", emptyList()) ||
            run {
                val a = activityClass?.getDeclaredConstructor()?.newInstance() ?: return@run false
                call(c, "updateRichPresence", listOf(a, CALLBACK)) ||
                    call(c, "updateRichPresence", listOf(a))
            }
        status = if (cleared) "idle" else "clear not supported"
        log.add("SDK → cleared presence${if (cleared) "" else " (no clear method)"}")
    }

    override fun stop() {
        val c = client ?: return
        call(c, "disconnect", emptyList())
        call(c, "stop", emptyList())
        client = null
    }

    // ── Reflection plumbing ───────────────────────────────────────────────────

    private fun newClient(cls: Class<*>): Any? {
        runCatching { return cls.getDeclaredConstructor().newInstance() }
        runCatching {
            return cls.getDeclaredConstructor(Long::class.javaPrimitiveType).newInstance(appId.toLong())
        }
        runCatching {
            return cls.getDeclaredConstructor(String::class.java).newInstance(appId)
        }
        return null
    }

    private fun optional(name: String): Class<*>? = runCatching { Class.forName(name) }.getOrNull()

    private fun candidates(target: Any, methodName: String, argc: Int): List<Method> =
        (target.javaClass.methods + target.javaClass.declaredMethods)
            .filter { it.name == methodName && it.parameterCount == argc }
            .distinctBy { it.parameterTypes.joinToString(",") { p -> p.name } }

    /** Calls the first overload whose parameters can accept [args]. */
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
                log.add("SDK: ${methodName} threw ${t.cause?.javaClass?.simpleName ?: t.javaClass.simpleName}: ${t.cause?.message ?: t.message}")
            }
        }
        return false
    }

    private fun coerce(type: Class<*>, value: Any?): Any? {
        if (value == FAILED) return FAILED
        if (value === CALLBACK) {
            return if (type.isInterface) proxyFor(type) else null
        }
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
            return when (value) {
                is Number -> value.toDouble()
                else -> FAILED
            }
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
                .distinct()
                .sorted()
                .take(30)
        }.getOrElse { listOf("dump failed: ${it.message}") }
        log.add("SDK[$label] ${names.joinToString("  ")}")
    }

    companion object {
        private val FAILED = Any()
        private val CALLBACK = Any()

        fun create(appId: String, log: RingLog): SdkPublisher? {
            val present = runCatching { Class.forName("com.discord.socialsdk.Client") }.isSuccess
            if (!present) return null
            return SdkPublisher(appId, log).also { it.start() }
        }
    }
}
