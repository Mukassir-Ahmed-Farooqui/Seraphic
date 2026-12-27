package app.seraphic.sys

import android.content.Context
import android.content.Intent
import app.seraphic.data.Block
import app.seraphic.data.Rule
import app.seraphic.data.Schedule
import app.seraphic.data.Settings
import app.seraphic.data.Unlock
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Why an app is being stopped right now. */
sealed interface Hold {
    val pkg: String
    data class Blocked(override val pkg: String, val block: Block) : Hold
    data class Scheduled(override val pkg: String, val schedule: Schedule) : Hold
    data class Focusing(override val pkg: String, val end: Long, val start: Long) : Hold
    data class Budget(override val pkg: String, val rule: Rule, val usedMs: Long) : Hold
    data class Pause(override val pkg: String, val rule: Rule) : Hold
}

/**
 * The intention engine's memory and decisions. Runtime-only state (sessions, short unlocks) lives here;
 * decisions read the persisted [Settings].
 */
object Guard {
    /** Package -> end of the session the user chose on screen 19. */
    val sessions = ConcurrentHashMap<String, Long>()
    /** Package -> end of an early unlock (15 minutes after screen 31/32). */
    val unlocked = ConcurrentHashMap<String, Long>()
    /** Package -> when the user tapped one of its notifications (skip the pause for DMs). */
    val fromNotif = ConcurrentHashMap<String, Long>()
    /** Package -> scroll check snoozed until. */
    val scrollSnooze = ConcurrentHashMap<String, Long>()
    /** Packages whose time-up screen was already shown for the current session. */
    val timeUpShown: MutableSet<String> = ConcurrentHashMap.newKeySet()
    /** Package -> length of the session it is in, for the pill's ring. */
    val sessionLength = ConcurrentHashMap<String, Long>()
    /** Friend codes already spent, so a code read out once cannot unlock twice. */
    val spentCodes: MutableSet<String> = ConcurrentHashMap.newKeySet()

    const val UNLOCK_MS = 15 * 60_000L

    /** Apps that are never held: us, the system UI, keyboards, the dialer, settings (so the user can always get out). */
    fun exempt(ctx: Context, pkg: String): Boolean =
        pkg == ctx.packageName || pkg == "android" || pkg.startsWith("com.android.systemui") ||
            pkg in homes(ctx) || pkg in keyboards(ctx) || pkg == "com.android.settings" ||
            pkg.contains("dialer") || pkg.contains("incallui") || pkg.contains("permissioncontroller") || pkg.contains("packageinstaller")

    private var home: Set<String>? = null
    private fun homes(ctx: Context): Set<String> = home ?: Usage.homePackages(ctx).also { home = it }

    private var kb: Set<String>? = null
    private fun keyboards(ctx: Context): Set<String> = kb ?: runCatching {
        ctx.getSystemService(android.view.inputmethod.InputMethodManager::class.java).inputMethodList.map { it.packageName }.toSet()
    }.getOrDefault(emptySet()).also { kb = it }

    fun decide(ctx: Context, s: Settings, pkg: String, now: Long = System.currentTimeMillis()): Hold? {
        if (exempt(ctx, pkg)) return null
        val early = (unlocked[pkg] ?: 0) > now
        if (!early) {
            s.focus?.takeIf { it.active(now) }?.let { f ->
                if (pkg !in f.allowed) return Hold.Focusing(pkg, f.end, f.start)
            }
            s.blocks.firstOrNull { it.active(now) && pkg in it.pkgs }?.let { return Hold.Blocked(pkg, it) }
            s.schedules.firstOrNull { pkg in it.pkgs && it.active(now) }?.let { return Hold.Scheduled(pkg, it) }
        }
        val rule = s.rules[pkg] ?: return null
        if (rule.dailyMin > 0) {
            val used = Usage.today(ctx).firstOrNull { it.pkg == pkg }?.ms ?: 0
            if (used >= rule.dailyMin * 60_000L) return Hold.Budget(pkg, rule, used)
        }
        if ((sessions[pkg] ?: 0) > now) return null
        if (rule.skipFromNotif && now - (fromNotif[pkg] ?: 0) < 4_000) { startSession(pkg, 5); return null }
        if (!rule.pause) return null
        return Hold.Pause(pkg, rule)
    }

    fun startSession(pkg: String, minutes: Int) {
        sessions[pkg] = System.currentTimeMillis() + minutes * 60_000L
        sessionLength[pkg] = minutes * 60_000L
        timeUpShown.remove(pkg)
    }

    fun extend(pkg: String, minutes: Int) {
        val base = maxOf(System.currentTimeMillis(), sessions[pkg] ?: 0)
        sessions[pkg] = base + minutes * 60_000L
        sessionLength[pkg] = sessions.getValue(pkg) - System.currentTimeMillis()
        timeUpShown.remove(pkg)
    }

    fun endSession(pkg: String) { sessions.remove(pkg); sessionLength.remove(pkg) }

    fun unlock(pkg: String) { unlocked[pkg] = System.currentTimeMillis() + UNLOCK_MS }

    fun unlockKind(h: Hold): Unlock = when (h) {
        is Hold.Blocked -> h.block.unlock
        is Hold.Scheduled -> h.schedule.unlock
        is Hold.Focusing -> Unlock.Thoughtful
        else -> Unlock.Easy
    }

    fun goHome(ctx: Context) {
        ctx.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun label(ctx: Context, pkg: String): String = runCatching {
        ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() })
}

/**
 * Friend codes (screen 32): RFC 6238 TOTP over a 10-minute step, 6 digits, shared secret only.
 * No account, no server: both phones derive the same code from the secret and the clock.
 */
object FriendCode {
    private const val STEP = 600_000L
    private const val ALPHA = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun newSecret(): String {
        val r = java.security.SecureRandom(); return (1..16).map { ALPHA[r.nextInt(32)] }.joinToString("")
    }

    fun code(secret: String, now: Long = System.currentTimeMillis(), offset: Int = 0): String {
        val counter = now / STEP + offset
        val key = decode(secret)
        val msg = ByteArray(8) { i -> (counter ushr (56 - 8 * i)).toByte() }
        val h = Mac.getInstance("HmacSHA1").apply { init(SecretKeySpec(key, "HmacSHA1")) }.doFinal(msg)
        val o = h[h.size - 1].toInt() and 0xF
        val bin = ((h[o].toInt() and 0x7F) shl 24) or ((h[o + 1].toInt() and 0xFF) shl 16) or ((h[o + 2].toInt() and 0xFF) shl 8) or (h[o + 3].toInt() and 0xFF)
        return (bin % 1_000_000).toString().padStart(6, '0')
    }

    /** Accepts the current window and the one before (a code read out just before it rolled). */
    fun check(secret: String, input: String, now: Long = System.currentTimeMillis()) =
        input.length == 6 && (code(secret, now) == input || code(secret, now, -1) == input)

    /** [check], and the code is spent: the same code cannot unlock a second time. */
    fun redeem(secret: String, input: String, now: Long = System.currentTimeMillis()): Boolean {
        if (!check(secret, input, now) || !Guard.spentCodes.add("$secret:$input")) return false
        return true
    }

    fun msLeft(now: Long = System.currentTimeMillis()) = STEP - now % STEP

    fun pretty(secret: String) = secret.chunked(4).joinToString(" ")

    private fun decode(s: String): ByteArray {
        val clean = s.uppercase().filter { it in ALPHA }
        val out = java.io.ByteArrayOutputStream(); var buf = 0; var bits = 0
        for (ch in clean) { buf = (buf shl 5) or ALPHA.indexOf(ch); bits += 5; if (bits >= 8) { out.write((buf shr (bits - 8)) and 0xFF); bits -= 8 } }
        return out.toByteArray().let { if (it.isEmpty()) byteArrayOf(0) else it }
    }
}
