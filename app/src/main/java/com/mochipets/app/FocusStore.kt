package com.mochipets.app

import android.content.SharedPreferences

/**
 * Focus Mode: the user starts a timer and puts the phone down while the pet naps.
 * Unlocking the phone during a session is a "peek". One peek is allowed; a second one wakes the
 * pet and ends the session with no reward. Finishing gives XP (1 per minute, up to
 * [DAILY_XP_CAP] per day), some happiness, and counts towards the focus quest.
 *
 * Pure logic on top of SharedPreferences. The clock is passed in so it can be tested.
 */
object FocusStore {
    val OPTIONS = listOf(15, 25, 45)
    const val GRACE_PEEKS = 1
    const val DAILY_XP_CAP = 90

    class Session(val endMs: Long, val minutes: Int, val peeks: Int)

    sealed class Result {
        object None : Result()
        class Warned(val peeksLeft: Int) : Result()
        object Failed : Result()
        class Completed(val minutes: Int, val xp: Int, val levelUp: Int) : Result()
    }

    fun current(p: SharedPreferences): Session? {
        if (!p.getBoolean("f_run", false)) return null
        return Session(p.getLong("f_end", 0L), p.getInt("f_min", 0), p.getInt("f_peeks", 0))
    }

    fun start(p: SharedPreferences, minutes: Int, now: Long) {
        p.edit().putBoolean("f_run", true).putLong("f_end", now + minutes * 60_000L)
            .putInt("f_min", minutes).putInt("f_peeks", 0).apply()
    }

    fun cancel(p: SharedPreferences) {
        p.edit().putBoolean("f_run", false).apply()
    }

    fun msLeft(p: SharedPreferences, now: Long): Long =
        ((current(p)?.endMs ?: 0L) - now).coerceAtLeast(0L)

    /** Finishes the session if its time is up. Does nothing before that. */
    fun settle(p: SharedPreferences, petId: String, now: Long): Result {
        val s = current(p) ?: return Result.None
        if (now < s.endMs) return Result.None
        val day = PetStats.localDay(now)
        if (p.getLong("f_day", -1L) != day) p.edit().putLong("f_day", day).putInt("f_xp_today", 0).putInt("f_min_today", 0).apply()
        val used = p.getInt("f_xp_today", 0)
        val xp = s.minutes.coerceAtMost((DAILY_XP_CAP - used).coerceAtLeast(0))
        p.edit().putBoolean("f_run", false)
            .putInt("f_xp_today", used + xp)
            .putInt("f_min_today", p.getInt("f_min_today", 0) + s.minutes)
            .putInt("f_total", p.getInt("f_total", 0) + s.minutes)
            .apply()
        PetStats.addHappiness(p, petId, 10f, now)
        val levelUp = PetStats.addXp(p, petId, xp)
        Quests.bump(p, petId, QuestType.FOCUS, now)
        return Result.Completed(s.minutes, xp * Entitlements.xpMultiplier(p), levelUp)
    }

    /** Called when the phone is unlocked. Counts a peek, or finishes the session if its time is up. */
    fun onPeek(p: SharedPreferences, petId: String, now: Long): Result {
        val s = current(p) ?: return Result.None
        if (now >= s.endMs) return settle(p, petId, now)
        val peeks = s.peeks + 1
        if (peeks > GRACE_PEEKS) {
            p.edit().putBoolean("f_run", false).apply()
            PetStats.addHappiness(p, petId, -5f, now)
            return Result.Failed
        }
        p.edit().putInt("f_peeks", peeks).apply()
        return Result.Warned(GRACE_PEEKS - peeks)
    }

    fun totalMinutes(p: SharedPreferences): Int = p.getInt("f_total", 0)

    fun minutesToday(p: SharedPreferences, now: Long): Int =
        if (p.getLong("f_day", -1L) == PetStats.localDay(now)) p.getInt("f_min_today", 0) else 0

    /** A short message for the user, or null if there is nothing to say. */
    fun message(r: Result, petName: String): String? = when (r) {
        is Result.None -> null
        is Result.Warned -> "$petName is trying to nap. One more peek ends the focus session."
        is Result.Failed -> "$petName woke up. The focus session ended with no reward."
        is Result.Completed ->
            "Focus complete! $petName earned ${r.xp} XP." + if (r.levelUp > 0) "  Level ${r.levelUp}!" else ""
    }
}
