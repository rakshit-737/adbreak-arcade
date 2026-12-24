package com.adbreak.arcade.core

import org.json.JSONArray
import org.json.JSONObject
import java.util.Random

/**
 * A short, notification-friendly memory game.  A level is a sequence of
 * pulses (1-4); the player repeats it with four discrete actions.  There is
 * deliberately no timer or continuous input, so a round can be resumed from
 * a notification without losing a partially entered pattern.
 */
class PulseReactorGame(private val random: Random = Random()) : ArcadeGame {
    override val id = "pulse_reactor"
    override val title = "Pulse Reactor"
    override val description = "Repeat an escalating pulse pattern before the reactor overloads."

    companion object {
        private const val VERSION = 2
        private const val STARTING_LEVEL = 1
        private const val STARTING_LENGTH = 3
        private const val MAX_LEVEL = 10
        private const val PULSE_COUNT = 4
        private const val MISTAKE_BUDGET = 3
        private const val MAX_SCORE = 1_000_000_000
    }

    var level: Int = STARTING_LEVEL
        private set
    var score: Int = 0
        private set
    var streak: Int = 0
        private set
    var best: Int = 0
        private set
    var mistakes: Int = 0
        private set
    var mistakesRemaining: Int = MISTAKE_BUDGET
        private set

    private var sequence = emptyList<Int>()
    private var runSeed = 0L
    private var input = mutableListOf<Int>()
    private var patternVisible = true
    private var ended = false
    private var won = false
    private var feedback = "Memorize the pulse pattern"

    init {
        reset()
    }

    override fun reset() {
        level = STARTING_LEVEL
        score = 0
        streak = 0
        mistakes = 0
        mistakesRemaining = MISTAKE_BUDGET
        input.clear()
        runSeed = random.nextLong()
        sequence = nextSequence(sequenceLength(level))
        patternVisible = true
        ended = false
        won = false
        feedback = "Memorize the pulse pattern"
    }

    override fun apply(action: GameAction): Boolean {
        if (action == GameAction.RESET || action == GameAction.NEW_GAME) {
            reset()
            return true
        }
        if (ended) return false

        val pulse = when (action) {
            GameAction.PRIMARY -> 1
            GameAction.SECONDARY -> 2
            GameAction.CELL_1 -> 3
            GameAction.CELL_2 -> 4
            else -> return false
        }
        if (input.size >= sequence.size) return false

        val position = input.size
        input += pulse
        patternVisible = false
        if (pulse != sequence[position]) {
            input.clear()
            mistakes++
            mistakesRemaining = MISTAKE_BUDGET - mistakes
            streak = 0
            if (mistakesRemaining == 0) {
                ended = true
                feedback = "Reactor overload — the pattern was ${sequence.joinToString(" ")}"
            } else {
                patternVisible = true
                feedback = "Mismatch at pulse ${position + 1} — $mistakesRemaining retries left · re-memorize; streak reset"
            }
            return true
        }

        if (input.size < sequence.size) {
            feedback = "Pulse ${input.size}/${sequence.size} locked"
            return true
        }

        streak++
        best = maxOf(best, streak)
        val multiplier = 1 + ((streak - 1) / 3)
        val points = sequence.size * level * multiplier
        score += points
        if (level == MAX_LEVEL) {
            ended = true
            won = true
            feedback = "Reactor stabilized — +$points points"
        } else {
            level++
            mistakes = 0
            mistakesRemaining = MISTAKE_BUDGET
            input.clear()
            sequence = nextSequence(sequenceLength(level))
            patternVisible = true
            feedback = "Level $level — new pulse pattern ready · +$points"
        }
        return true
    }

    override fun render(): GameViewState {
        val shields = "⚡".repeat(mistakesRemaining.coerceIn(0, MISTAKE_BUDGET)) + "○".repeat(mistakes.coerceIn(0, MISTAKE_BUDGET))
        val inputSlots = "●".repeat(input.size.coerceIn(0, sequence.size)) + "○".repeat((sequence.size - input.size).coerceAtLeast(0))
        return GameViewState(
            title = title,
            subtitle = when {
                won -> "Reactor stable — Level $level complete · replay for another run"
                ended -> "Reactor overloaded at Level $level · replay to try again"
                else -> if (patternVisible) {
                    "Level $level/$MAX_LEVEL · Memorize ${sequence.joinToString(" ")} · first tap hides it"
                } else {
                    "Level $level/$MAX_LEVEL · Repeat the pattern · $inputSlots${if (input.size == sequence.lastIndex) " · Last" else ""}"
                }
            },
            scoreLine = "Pts $score  ·  ★$streak  ·  Best $best  ·  $shields",
            buttons = if (ended) listOf("NEW RUN") else listOf("1", "2", "3", "4"),
            buttonActions = if (ended) listOf(GameAction.NEW_GAME) else listOf(
                GameAction.PRIMARY,
                GameAction.SECONDARY,
                GameAction.CELL_1,
                GameAction.CELL_2,
            ),
            feedback = feedback,
            isTerminal = ended,
            progress = GameProgress(if (won) MAX_LEVEL else level - 1, MAX_LEVEL, "Patterns completed"),
            record = best.takeIf { it > 0 }?.let { GameRecord(it, "Best streak") },
            disabledActions = emptyMap(),
            phase = when {
                won -> GamePhase.WON
                ended -> GamePhase.LOST
                else -> GamePhase.PLAYING
            },
        )
    }

    override fun encode() = JSONObject().apply {
        put("v", VERSION)
        put("runSeed", runSeed)
        put("sequence", JSONArray(sequence))
        put("input", JSONArray(input))
        put("patternVisible", patternVisible)
        put("level", level)
        put("score", score)
        put("streak", streak)
        put("best", best)
        put("mistakes", mistakes)
        put("mistakesRemaining", mistakesRemaining)
        put("terminal", ended)
        put("won", won)
        put("feedback", feedback)
    }.toString()

    override fun restore(encoded: String): Boolean = runCatching {
        val json = JSONObject(encoded)
        val version = json.optInt("v", -1)
        if (version !in 1..VERSION) return false
        if (version == VERSION && (!json.has("runSeed") || json.isNull("runSeed"))) return false

        val sequenceArray = json.optJSONArray("sequence") ?: return false
        val inputArray = json.optJSONArray("input") ?: return false
        val restoredLevel = json.optInt("level", -1)
        val restoredSequence = List(sequenceArray.length()) {
            sequenceArray.optInt(it, Int.MIN_VALUE)
        }
        val restoredInput = List(inputArray.length()) {
            inputArray.optInt(it, Int.MIN_VALUE)
        }
        val restoredPatternVisible = json.optBoolean("patternVisible", restoredInput.isEmpty())
        val restoredScore = json.optInt("score", -1)
        val restoredStreak = json.optInt("streak", -1)
        val restoredBest = json.optInt("best", -1)
        val restoredMistakes = json.optInt("mistakes", -1)
        val restoredRemaining = json.optInt("mistakesRemaining", -1)
        val restoredEnded = json.optBoolean("terminal", false)
        val restoredWon = json.optBoolean("won", false)
        val restoredFeedback = json.optString("feedback")
        // V1 did not save its generator. Keep the current pattern and derive a stable
        // continuation seed; V2 saves it so future levels survive process recreation.
        val restoredSeed = if (version == 1) restoredSequence.fold(17L) { seed, pulse -> seed * 31 + pulse }
            else json.getLong("runSeed")
        val completed = if (restoredWon) restoredLevel else restoredLevel - 1
        val maximumEarnedScore = (1..completed.coerceIn(0, MAX_LEVEL)).sumOf {
            sequenceLength(it) * it * (1 + (it - 1) / 3)
        }

        val expectedLength = sequenceLength(restoredLevel)
        if (restoredLevel !in STARTING_LEVEL..MAX_LEVEL ||
            restoredSequence.size != expectedLength ||
            restoredSequence.any { it !in 1..PULSE_COUNT } ||
            restoredInput.any { it !in 1..PULSE_COUNT } ||
            restoredInput.size > restoredSequence.size ||
            restoredInput.indices.any { restoredInput[it] != restoredSequence[it] } ||
            restoredPatternVisible && restoredInput.isNotEmpty() ||
            restoredScore !in 0..minOf(MAX_SCORE, maximumEarnedScore) ||
            restoredStreak !in 0..completed ||
            restoredBest !in restoredStreak..MAX_LEVEL ||
            restoredMistakes !in 0..MISTAKE_BUDGET ||
            restoredRemaining != MISTAKE_BUDGET - restoredMistakes ||
            restoredFeedback.isBlank()
        ) return false

        val shouldBeTerminal = restoredWon || restoredMistakes == MISTAKE_BUDGET
        if (restoredEnded != shouldBeTerminal || (restoredWon && restoredLevel != MAX_LEVEL) ||
            (restoredWon && restoredInput.size != restoredSequence.size) ||
            (!restoredWon && restoredEnded && restoredInput.isNotEmpty()) ||
            (!restoredEnded && restoredInput.size >= restoredSequence.size)
        ) return false

        sequence = restoredSequence
        runSeed = restoredSeed
        input = restoredInput.toMutableList()
        patternVisible = restoredPatternVisible || (version == 1 && restoredInput.isEmpty() && !restoredEnded)
        level = restoredLevel
        score = restoredScore
        streak = restoredStreak
        best = restoredBest
        mistakes = restoredMistakes
        mistakesRemaining = restoredRemaining
        ended = restoredEnded
        won = restoredWon
        feedback = restoredFeedback
        true
    }.getOrDefault(false)

    private fun sequenceLength(currentLevel: Int): Int = STARTING_LENGTH + currentLevel - STARTING_LEVEL

    private fun nextSequence(length: Int): List<Int> {
        val generator = Random(runSeed xor (length.toLong() * 1_000_003L))
        return List(length) { generator.nextInt(PULSE_COUNT) + 1 }
    }
}
