package com.mochipets.app

import android.content.SharedPreferences
import kotlin.random.Random

/** Things you can do in a day. [title] is shown in the quest list. */
enum class QuestType(val title: String, val target: Int) {
    TAP("Tap your pet 15 times", 15),
    TREAT("Give your pet a treat", 1),
    TIME("Keep your pet on screen for 15 minutes", 3),
    SHAKE("Shake the phone", 1),
    DAILY("Claim the daily reward", 1),
    FOCUS("Finish a focus session", 1)
}

/**
 * Three daily quests, picked from [QuestType] by the date (so they are the same all day and
 * change at local midnight). Each finished quest gives [REWARD_XP]; finishing all three gives
 * a further [BONUS_XP]. Pure logic on top of SharedPreferences.
 */
object Quests {
    const val REWARD_XP = 15
    const val BONUS_XP = 25
    const val PER_DAY = 3

    class Item(val type: QuestType, val progress: Int, val done: Boolean)

    /** Today's quests, the same for the whole local day. */
    fun todays(now: Long): List<QuestType> {
        val rng = Random(PetStats.localDay(now))
        return QuestType.values().toList().shuffled(rng).take(PER_DAY)
    }

    fun items(p: SharedPreferences, now: Long): List<Item> {
        ensureDay(p, now)
        return todays(now).map {
            Item(it, p.getInt("q_p_${it.name}", 0).coerceAtMost(it.target), p.getBoolean("q_d_${it.name}", false))
        }
    }

    fun doneCount(p: SharedPreferences, now: Long): Int = items(p, now).count { it.done }

    /** Records progress. Does nothing if [type] is not one of today's quests. */
    fun bump(p: SharedPreferences, petId: String, type: QuestType, now: Long, amount: Int = 1) {
        ensureDay(p, now)
        if (type !in todays(now)) return
        if (p.getBoolean("q_d_${type.name}", false)) return
        val progress = p.getInt("q_p_${type.name}", 0) + amount
        val e = p.edit().putInt("q_p_${type.name}", progress)
        if (progress < type.target) {
            e.apply()
            return
        }
        e.putBoolean("q_d_${type.name}", true).apply()
        PetStats.addXp(p, petId, REWARD_XP)
        var notice = "Quest done: ${type.title}  +$REWARD_XP XP"
        if (doneCount(p, now) == PER_DAY && !p.getBoolean("q_all", false)) {
            p.edit().putBoolean("q_all", true).apply()
            PetStats.addXp(p, petId, BONUS_XP)
            notice += "\nAll quests done! +$BONUS_XP bonus XP"
        }
        addNotice(p, notice)
    }

    private fun addNotice(p: SharedPreferences, text: String) {
        val old = p.getString("q_notice", null)
        p.edit().putString("q_notice", if (old == null) text else "$old\n$text").apply()
    }

    /** Returns a message about quests finished since the last call (and clears it), or null. */
    fun consumeNotice(p: SharedPreferences): String? {
        val n = p.getString("q_notice", null) ?: return null
        p.edit().remove("q_notice").apply()
        return n
    }

    private fun ensureDay(p: SharedPreferences, now: Long) {
        val day = PetStats.localDay(now)
        if (p.getLong("q_day", -1L) == day) return
        val e = p.edit().putLong("q_day", day).putBoolean("q_all", false)
        for (t in QuestType.values()) e.remove("q_p_${t.name}").remove("q_d_${t.name}")
        e.apply()
    }
}
