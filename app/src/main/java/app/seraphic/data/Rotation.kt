package app.seraphic.data

import kotlin.random.Random

/** How often the wallpaper changes. */
enum class WallFreq { Daily, EveryLock, Off }

/** Where a wallpaper goes: the lock screen, the home screen, or both. */
enum class WallTarget { Lock, Home, Both }

/** Pure rules for the rotating collection, kept free of Android so they can be tested on the JVM. */
object Rotation {
    /**
     * The wallpaper to show next. A pinned favourite always wins; shuffle never repeats the current one;
     * otherwise it walks the collection in order and wraps.
     */
    fun next(current: Int, count: Int, shuffle: Boolean, pin: Int, rnd: Random = Random.Default): Int {
        if (count <= 0) return -1
        if (pin in 0 until count) return pin
        if (current !in 0 until count) return 0
        if (count == 1) return 0
        if (!shuffle) return (current + 1) % count
        val pick = rnd.nextInt(count - 1)
        return if (pick >= current) pick + 1 else pick
    }

    /**
     * Rotation only runs once the user has chosen one of Seraphic's wallpapers, so an update never
     * replaces a photo they set themselves.
     */
    fun active(s: Settings): Boolean = s.lockWall >= 0 && s.wallFreq != WallFreq.Off

    /** Daily rotation is due on the first check of a new day (day as yyyymmdd). */
    fun dailyDue(s: Settings, today: Int): Boolean = active(s) && s.wallFreq == WallFreq.Daily && s.wallDay != today

    fun everyLockDue(s: Settings): Boolean = active(s) && s.wallFreq == WallFreq.EveryLock
}
