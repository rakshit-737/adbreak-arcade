package com.adbreak.arcade.core

import org.json.JSONArray
import org.json.JSONObject
import java.util.Random

class MemoryChallengeGame(private val random: Random = Random()) : ArcadeGame {
    override val id = "memory_challenge"
    override val title = "Memory Challenge"
    override val description = "Clear five growing patterns, with three tries per pattern."

    private var sequence = listOf(1, 2)
    private var input = mutableListOf<Int>()
    var level = 1
        private set
    var best = 1
        private set
    var score = 0
        private set
    private var mistakes = 0
    private var lives = 3
    private var correctInputs = 0
    private var totalInputs = 0
    private var mastered = false
    private var roundEnded = false
    private var message = "Pattern: 1 2"
    private var feedback = "Memorize the pattern"
    private var targetLevel = 5
    private var recordEligible = true

    override fun reset() {
        sequence = List(2) { random.nextInt(4) + 1 }
        input.clear()
        level = 1
        score = 0
        mistakes = 0
        lives = 3
        correctInputs = 0
        totalInputs = 0
        mastered = false
        roundEnded = false
        targetLevel = 5
        recordEligible = true
        message = "Pattern: ${sequence.joinToString(" ")}"
        feedback = "Memorize the pattern"
    }

    override fun apply(action: GameAction): Boolean {
        if (action == GameAction.RESET || action == GameAction.NEW_GAME) {
            reset()
            return true
        }
        if (mastered || roundEnded) return false
        val value = when (action) {
            GameAction.PRIMARY -> 1
            GameAction.SECONDARY -> 2
            GameAction.CELL_1 -> 3
            GameAction.CELL_2 -> 4
            else -> return false
        }
        if (input.size >= sequence.size) return false

        totalInputs++
        input += value
        if (input.last() != sequence[input.lastIndex]) {
            val expected = sequence[input.lastIndex]
            mistakes++
            lives--
            input.clear()
            if (lives == 0) {
                roundEnded = true
                message = "Pattern lost · level $level"
                feedback = "Out of lives — start a new memory run"
            } else {
                message = "Pattern: ${sequence.joinToString(" ")}"
                feedback = "Miss — needed $expected · $lives tries left; study again"
            }
        } else {
            correctInputs++
            if (input.size == sequence.size) {
                score += sequence.size * 10
                if (level >= targetLevel) {
                    mastered = true
                    roundEnded = true
                    feedback = "Run clear — $mistakes mistakes · replay ready"
                } else {
                    level++
                    best = maxOf(best, level)
                    sequence = sequence + (random.nextInt(4) + 1)
                    lives = 3
                    feedback = "Level $level — memorize the new pattern"
                }
                input.clear()
                message = if (mastered) "Level $level complete" else "Pattern: ${sequence.joinToString(" ")}"
            } else {
                message = "Repeat the pattern"
                feedback = "Good start — keep going"
            }
        }
        return true
    }

    override fun render(): GameViewState {
        val slots = "●".repeat(input.size.coerceIn(0, sequence.size)) + "○".repeat((sequence.size - input.size).coerceIn(0, sequence.size))
        val hearts = "♥".repeat(lives.coerceIn(0, 3)) + "○".repeat((3 - lives).coerceIn(0, 3))
        return GameViewState(
            title = title,
            subtitle = message,
            scoreLine = "Lv $level/$targetLevel  ·  $slots  ·  $hearts  ·  Pts $score",
            buttons = if (mastered || roundEnded) listOf("NEW RUN") else listOf("1", "2", "3", "4"),
            buttonActions = if (mastered || roundEnded) listOf(GameAction.NEW_GAME) else listOf(GameAction.PRIMARY, GameAction.SECONDARY, GameAction.CELL_1, GameAction.CELL_2),
            feedback = feedback,
            isTerminal = mastered || roundEnded,
            phase = when {
                mastered -> GamePhase.WON
                roundEnded -> GamePhase.LOST
                else -> GamePhase.PLAYING
            },
            progress = GameProgress(if (mastered) level else level - 1, targetLevel, "Patterns cleared"),
            record = if (mastered && recordEligible) GameRecord(mistakes, "Mistakes in clear", higherIsBetter = false) else null,
        )
    }

    override fun encode() = JSONObject().apply {
        put("v", 4)
        put("targetLevel", targetLevel)
        put("recordEligible", recordEligible)
        put("sequence", JSONArray(sequence))
        put("input", JSONArray(input))
        put("level", level)
        put("best", best)
        put("score", score)
        put("mistakes", mistakes)
        put("lives", lives)
        put("correctInputs", correctInputs)
        put("totalInputs", totalInputs)
        put("mastered", mastered)
        put("roundEnded", roundEnded)
        put("message", message)
        put("feedback", feedback)
    }.toString()

    override fun restore(encoded: String): Boolean = runCatching {
        val json = JSONObject(encoded)
        val version = json.optInt("v", -1)
        if (version !in 1..4) return false

        val restoredSequence = if (version == 1) {
            json.optString("sequence").split(",").map { it.toIntOrNull() ?: return false }
        } else {
            val array = json.optJSONArray("sequence") ?: return false
            List(array.length()) { array.optInt(it, Int.MIN_VALUE) }
        }
        val restoredInput = if (version == 1) {
            json.optString("input").let { raw ->
                if (raw.isBlank()) emptyList() else raw.split(",").map { it.toIntOrNull() ?: return false }
            }
        } else {
            val array = json.optJSONArray("input") ?: return false
            List(array.length()) { array.optInt(it, Int.MIN_VALUE) }
        }
        val restoredLevel = json.optInt("level", -1)
        val restoredBest = json.optInt("best", -1)
        val restoredScore = json.optInt("score", 0)
        val restoredMistakes = json.optInt("mistakes", 0)
        val restoredMastered = json.optBoolean("mastered", false)
        val restoredEnded = if (version >= 3) json.optBoolean("roundEnded", restoredMastered) else restoredMastered
        val restoredLives = if (version >= 3) json.optInt("lives", 3) else 3
        val restoredCorrect = if (version >= 3) json.optInt("correctInputs", 0) else 0
        val restoredTotal = if (version >= 3) json.optInt("totalInputs", 0) else 0
        val restoredMessage = json.optString("message")
        val restoredFeedback = if (version == 1) "Memorize the pattern" else json.optString("feedback")
        val restoredTarget = if (version >= 4) json.optInt("targetLevel", -1) else maxOf(5, restoredLevel)
        val restoredEligible = version >= 4 && json.optBoolean("recordEligible", false)

        if (restoredTarget !in 5..100 || restoredLevel > restoredTarget || (restoredEligible && restoredTarget != 5) ||
            restoredSequence.size != restoredLevel + 1 || restoredSequence.isEmpty() || restoredSequence.any { it !in 1..4 } ||
            restoredInput.any { it !in 1..4 } || restoredInput.size >= restoredSequence.size ||
            restoredInput.indices.any { restoredInput[it] != restoredSequence[it] } ||
            restoredLevel !in 1..100 || restoredBest !in restoredLevel..100 ||
            restoredScore !in 0..1_000_000 || restoredMistakes !in 0..1_000_000 ||
            restoredLives !in 0..3 || restoredCorrect !in 0..1_000_000 || restoredTotal !in restoredCorrect..1_000_000 ||
            restoredMessage.isBlank() || restoredFeedback.isBlank()) return false

        if (restoredMastered && !restoredEnded) return false
        if (version >= 4 && ((restoredMastered && (restoredLevel != restoredTarget || restoredInput.isNotEmpty())) ||
                (!restoredMastered && restoredEnded != (restoredLives == 0)))) return false
        sequence = restoredSequence
        input = restoredInput.toMutableList()
        level = restoredLevel
        best = restoredBest
        score = restoredScore
        mistakes = restoredMistakes
        lives = restoredLives
        correctInputs = restoredCorrect
        totalInputs = restoredTotal
        mastered = restoredMastered
        roundEnded = restoredEnded
        message = restoredMessage
        feedback = restoredFeedback
        targetLevel = restoredTarget
        recordEligible = restoredEligible
        true
    }.getOrDefault(false)
}
