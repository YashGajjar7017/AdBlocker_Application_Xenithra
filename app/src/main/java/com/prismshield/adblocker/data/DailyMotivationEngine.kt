package com.prismshield.adblocker.data

import java.util.Calendar

data class DailyMotivationPrompt(
    val id: Int,
    val category: String,
    val question: String,
    val nudge: String
)

/**
 * Provides a deterministically rotating daily Motivation Question so every calendar day
 * greets the user with a fresh mindful question at the top of the app.
 */
object DailyMotivationEngine {

    private val prompts: List<DailyMotivationPrompt> = listOf(
        DailyMotivationPrompt(1, "Purpose", "What is ONE meaningful thing that will make today feel like a win?", "Protect 60 uninterrupted minutes for it before scrolling."),
        DailyMotivationPrompt(2, "Mindfulness", "If you leave your phone untouched for the next 2 hours, what real-world progress can you make?", "Your Focus Tree grows tallest when your screen stays calm."),
        DailyMotivationPrompt(3, "Clarity", "Which distraction yesterday stole the most energy without giving joy back?", "Mute one noisy impulse today and reclaim your peace."),
        DailyMotivationPrompt(4, "Growth", "What skill or habit would future-you thank you for practicing 20 minutes today?", "Small quiet repetitions beat endless digital noise."),
        DailyMotivationPrompt(5, "Presence", "Who in your real life deserves your undivided attention today without a screen between you?", "Put the phone face-down and be fully there."),
        DailyMotivationPrompt(6, "Discipline", "What promise to yourself feels easiest to break when you pick up your phone?", "Notice the urge, take two slow breaths, and choose intentionally."),
        DailyMotivationPrompt(7, "Energy", "What actually recharges your mind — passive feeds or quiet deep rest?", "Aim for 5+ unused hours today to nourish both mind and Focus Tree."),
        DailyMotivationPrompt(8, "Focus", "If today only had 3 work blocks, what matters most inside the very first block?", "Start before opening any social feed."),
        DailyMotivationPrompt(9, "Gratitude", "What simple offline moment from this week made you genuinely smile?", "Create room for more moments like that today."),
        DailyMotivationPrompt(10, "Momentum", "What task have you delayed all week that actually takes under 15 minutes to begin?", "Start messy right now and watch resistance vanish."),
        DailyMotivationPrompt(11, "Balance", "Are you using your phone as a tool right now, or as an escape from boredom?", "Boredom is often the doorway to your best creative ideas."),
        DailyMotivationPrompt(12, "Vision", "Six months from today, what daily choice will you wish you had started right now?", "Today is Day One if you decide it is."),
        DailyMotivationPrompt(13, "Calm", "What would happen if you left notifications silent until noon?", "Give your nervous system space to breathe."),
        DailyMotivationPrompt(14, "Craft", "Where can you trade speed and multitasking for slower, prouder craftsmanship today?", "Depth is a superpower in a distracted world."),
        DailyMotivationPrompt(15, "Health", "Have you stretched, hydrated, and stepped outside for natural light today?", "Ten offline minutes outdoors resets hours of mental fog."),
        DailyMotivationPrompt(16, "Courage", "What uncomfortable conversation or hard step are you avoiding behind busywork?", "Step toward it calmly — clarity waits on the other side."),
        DailyMotivationPrompt(17, "Minimalism", "If you removed half the apps on your home screen today, which ones would you never miss?", "Less clutter outside builds calmer focus inside."),
        DailyMotivationPrompt(18, "Learning", "What real book, long article, or hands-on project can replace short-form scrolling tonight?", "Feed curiosity instead of algorithms."),
        DailyMotivationPrompt(19, "Self-Respect", "How differently do you talk to yourself on high-focus days versus heavy-screen days?", "Keep your standards gentle yet honest."),
        DailyMotivationPrompt(20, "Freedom", "If algorithms couldn't nudge you today, how would you choose to spend this afternoon?", "Own your attention — it is your scarcest resource."),
        DailyMotivationPrompt(21, "Integrity", "What small commitment did you make recently that you can finish cleanly today?", "Finishing builds unshakable self-trust."),
        DailyMotivationPrompt(22, "Wonder", "What ordinary detail around you right now have you rushed past all week?", "Look up from the glass and notice the room."),
        DailyMotivationPrompt(23, "Action", "What is the smallest concrete next step on your biggest goal right now?", "Only do step one — momentum handles step two."),
        DailyMotivationPrompt(24, "Rest", "What screen-free wind-down ritual will protect your sleep tonight?", "Plug your phone in away from the bed."),
        DailyMotivationPrompt(25, "Resilience", "If yesterday didn't go as planned, what single adjustment turns today around?", "Every sunrise is a clean slate — keep growing."),
        DailyMotivationPrompt(26, "Creation", "Will today hold more hours of consuming others' work or creating your own?", "Shift the ratio by even 30 minutes today."),
        DailyMotivationPrompt(27, "Connection", "Who could use an honest voice call or real walk instead of a quick reaction tap?", "Real presence heals faster than endless chats."),
        DailyMotivationPrompt(28, "Stewardship", "What will your Focus Tree look like tonight if you close unnecessary tabs right now?", "Quiet hours grow strong roots."),
        DailyMotivationPrompt(29, "Perspective", "Will whatever annoyed you online ten minutes ago still matter next month?", "Drop tiny noise and save strength for what endures."),
        DailyMotivationPrompt(30, "Joy", "What playful offline hobby makes you lose track of time in the best way?", "Schedule 30 minutes for it today — zero guilt."),
        DailyMotivationPrompt(31, "Alignment", "Do today's calendar items match the person you are becoming?", "Say no to one low-value demand so your yes counts."),
        DailyMotivationPrompt(32, "Patience", "What meaningful goal in your life just needs quiet consistency rather than a shortcut?", "Let time compound your calm effort today.")
    )

    fun promptForDate(year: Int, dayOfYear: Int): DailyMotivationPrompt {
        val seed = (year * 366 + dayOfYear).coerceAtLeast(0)
        return prompts[seed % prompts.size]
    }

    fun todayPrompt(nowMs: Long = System.currentTimeMillis()): DailyMotivationPrompt {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        return promptForDate(cal.get(Calendar.YEAR), cal.get(Calendar.DAY_OF_YEAR))
    }

    fun allCount(): Int = prompts.size
}
