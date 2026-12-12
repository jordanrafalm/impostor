package com.impostor.data

import com.impostor.domain.ClassicDuelGame
import com.impostor.domain.ClassicDuelHandoffPurpose
import com.impostor.domain.ClassicDuelMatch
import com.impostor.domain.ClassicDuelPhase
import com.impostor.domain.ClassicDuelPlayer
import com.impostor.domain.ClassicDuelPrompt
import com.impostor.domain.ClassicDuelSetup
import com.impostor.domain.ClassicDuelVote
import com.impostor.domain.DuelSeat
import com.impostor.domain.RandomSource
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ClassicDuelSnapshotCodecTest {
    private val setup = ClassicDuelSetup(
        players = listOf(
            ClassicDuelPlayer("player-1", "Ala"),
            ClassicDuelPlayer("player-2", "Olek"),
        ),
        selectedCategoryIds = setOf("animals"),
    )
    private val prompts = listOf(ClassicDuelPrompt("fox", "animals", "Animals", "Red fox"))

    @Test
    fun `custom target and completed associations survive snapshot serialization`() {
        var match = ClassicDuelGame.start(setup.copy(targetScore = 30), prompts, RandomSource { 0 })
        for (seat in DuelSeat.entries) {
            match = ClassicDuelGame.revealRoleCard(match, seat)
            match = ClassicDuelGame.hideRoleCard(match, seat)
        }
        match = ClassicDuelGame.completeAssociations(match)
        val snapshot = ClassicDuelGame.exportSnapshot(match)
        val restored = decodeClassicDuelSnapshot(encodeClassicDuelSnapshot(snapshot))
        assertEquals(snapshot, restored)
        assertEquals(30, restored.setup.targetScore)
        assertEquals(ClassicDuelPhase.Handoff(DuelSeat.FIRST, ClassicDuelHandoffPurpose.PRIVATE_VOTE), restored.phase)
    }

    @Test
    fun `pending category and match trial access survive serialization and legacy snapshots`() {
        val match = ClassicDuelGame.selectNextCategory(finishRound(start()), "food")
        val persisted = PersistedClassicDuel("match", false, ClassicDuelGame.exportSnapshot(match), trialGranted = true)
        val encoded = encodePersistedClassicDuel(persisted)
        val restored = decodePersistedClassicDuel(encoded)
        assertEquals(persisted, restored)
        assertEquals("food", ClassicDuelGame.restoreSnapshot(restored.snapshot).nextCategoryId)

        val legacy = encoded.replace(",\"trialGranted\":true", "").replace(",\"nextCategoryId\":\"food\"", "")
        val legacyRestored = decodePersistedClassicDuel(legacy)
        assertEquals(null, legacyRestored.snapshot.nextCategoryId)
        assertFalse(legacyRestored.trialGranted)
    }

    @Test
    fun `snapshot codec round trips each private public and adjudication phase`() {
        val visited = mutableSetOf<ClassicDuelPhase>()
        fun keep(match: ClassicDuelMatch): ClassicDuelMatch {
            visited += match.phase
            return decodeClassicDuelSnapshot(encodeClassicDuelSnapshot(ClassicDuelGame.exportSnapshot(match)))
                .let(ClassicDuelGame::restoreSnapshot)
                .also { assertEquals(match.phase, it.phase) }
        }

        var match = keep(start())
        match = keep(ClassicDuelGame.revealRoleCard(match, DuelSeat.FIRST))
        assertEquals(null, ClassicDuelGame.privateCardFor(match, DuelSeat.FIRST).secretWord)
        match = keep(ClassicDuelGame.hideRoleCard(match, DuelSeat.FIRST))
        match = keep(ClassicDuelGame.revealRoleCard(match, DuelSeat.SECOND))
        assertEquals("Red fox", ClassicDuelGame.privateCardFor(match, DuelSeat.SECOND).secretWord)
        match = keep(ClassicDuelGame.hideRoleCard(match, DuelSeat.SECOND))

        while (match.phase is ClassicDuelPhase.AssociationTurn) {
            val player = (match.phase as ClassicDuelPhase.AssociationTurn).player
            match = keep(ClassicDuelGame.completeAssociation(match, player))
        }
        match = keep(ClassicDuelGame.revealPrivateVote(match, DuelSeat.FIRST))
        match = keep(ClassicDuelGame.submitVote(match, DuelSeat.FIRST, ClassicDuelVote.OPPONENT_KNOWS_WORD))
        match = keep(ClassicDuelGame.revealPrivateVote(match, DuelSeat.SECOND))
        match = keep(ClassicDuelGame.submitVote(match, DuelSeat.SECOND, ClassicDuelVote.OPPONENT_KNOWS_WORD))

        match = keep(ClassicDuelGame.continuePrivateDecision(match, DuelSeat.FIRST))
        assertIs<ClassicDuelPhase.PrivateGuess>(match.phase)
        match = keep(ClassicDuelGame.submitGuess(match, DuelSeat.FIRST, "red fox!"))
        match = keep(ClassicDuelGame.continuePrivateDecision(match, DuelSeat.FIRST))
        match = keep(ClassicDuelGame.continuePrivateDecision(match, DuelSeat.SECOND))
        assertIs<ClassicDuelPhase.PrivatePass>(match.phase)
        match = keep(ClassicDuelGame.completePrivatePass(match, DuelSeat.SECOND))
        match = keep(ClassicDuelGame.continuePrivateDecision(match, DuelSeat.SECOND))
        match = keep(ClassicDuelGame.revealResults(match))
        assertEquals("Red fox", ClassicDuelGame.provisionalReveal(match).prompt.secretWord)

        match = keep(ClassicDuelGame.recordGuessEquivalenceDecision(match, DuelSeat.FIRST, DuelSeat.FIRST, true))
        match = keep(ClassicDuelGame.recordGuessEquivalenceDecision(match, DuelSeat.FIRST, DuelSeat.SECOND, true))
        match = keep(
            ClassicDuelGame.challengeFalseAssociation(
                match,
                challenger = DuelSeat.FIRST,
                challengedPlayer = DuelSeat.SECOND,
                associationIndex = 0,
            ),
        )
        match = keep(
            ClassicDuelGame.recordAssociationChallengeDecision(
                match,
                challengedPlayer = DuelSeat.SECOND,
                associationIndex = 0,
                player = DuelSeat.SECOND,
                agreesItWasFalse = true,
            ),
        )
        match = keep(ClassicDuelGame.confirmAdjudication(match, DuelSeat.FIRST))
        match = keep(ClassicDuelGame.confirmAdjudication(match, DuelSeat.SECOND))
        match = keep(ClassicDuelGame.finalizeRound(match))

        assertTrue(visited.any { it is ClassicDuelPhase.Handoff && it.purpose == ClassicDuelHandoffPurpose.ROLE_CARD })
        assertTrue(visited.any { it is ClassicDuelPhase.Handoff && it.purpose == ClassicDuelHandoffPurpose.PRIVATE_VOTE })
        assertTrue(visited.any { it is ClassicDuelPhase.Handoff && it.purpose == ClassicDuelHandoffPurpose.PRIVATE_DECISION })
        assertTrue(visited.contains(ClassicDuelPhase.ReadyToRevealResults))
        assertTrue(visited.contains(ClassicDuelPhase.Adjudication))
        assertTrue(visited.contains(ClassicDuelPhase.Results))
        assertEquals(5, match.scores.getValue(DuelSeat.FIRST))
        assertEquals(-2, match.scores.getValue(DuelSeat.SECOND))
    }

    @Test
    fun `persisted wrapper round trips match id trial marker and finalized snapshot`() {
        var match = finishRound(start())
        repeat(2) {
            match = finishRound(
                ClassicDuelGame.nextRound(
                    match,
                    prompts,
                    RandomSource { until -> if (until == 1) 0 else 68 },
                ),
            )
        }
        assertIs<ClassicDuelPhase.MatchFinished>(match.phase)

        val persisted = PersistedClassicDuel(
            matchId = "match-uuid",
            trialPending = true,
            snapshot = ClassicDuelGame.exportSnapshot(match),
        )
        val restored = decodePersistedClassicDuel(encodePersistedClassicDuel(persisted))
        assertEquals(persisted.matchId, restored.matchId)
        assertEquals(persisted.trialPending, restored.trialPending)
        assertEquals(persisted.snapshot, restored.snapshot)

        assertFailsWith<IllegalArgumentException> {
            encodePersistedClassicDuel(persisted.copy(matchId = "  "))
        }
    }

    @Test
    fun `decoder rejects malformed unknown version and domain-inconsistent JSON`() {
        val encoded = encodeClassicDuelSnapshot(ClassicDuelGame.exportSnapshot(start()))
        assertFailsWith<SerializationException> {
            decodeClassicDuelSnapshot("{broken")
        }
        assertFailsWith<IllegalArgumentException> {
            decodeClassicDuelSnapshot(encoded.replace("\"version\":1", "\"version\":88"))
        }
        assertFailsWith<SerializationException> {
            decodeClassicDuelSnapshot(encoded.replace("\"kind\":\"HANDOFF\"", "\"kind\":\"FUTURE_PHASE\""))
        }
        assertFailsWith<IllegalArgumentException> {
            decodeClassicDuelSnapshot(encoded.replace("\"roundNumber\":1", "\"roundNumber\":0"))
        }

        val json = Json
        val root = json.parseToJsonElement(encoded).jsonObject
        val phase = root.getValue("phase").jsonObject
        val corruptPhase = buildJsonObject {
            phase.forEach { (key, value) -> put(key, value) }
            put("player", kotlinx.serialization.json.JsonPrimitive("SECOND"))
        }
        val corruptRoot = buildJsonObject {
            root.forEach { (key, value) -> put(key, if (key == "phase") corruptPhase else value) }
        }
        assertFailsWith<IllegalArgumentException> {
            decodeClassicDuelSnapshot(json.encodeToString(corruptRoot))
        }

        val persisted = encodePersistedClassicDuel(
            PersistedClassicDuel("match-uuid", false, ClassicDuelGame.exportSnapshot(start())),
        )
        assertFailsWith<IllegalArgumentException> {
            decodePersistedClassicDuel(persisted.replace("\"matchId\":\"match-uuid\"", "\"matchId\":\"\""))
        }
        assertFailsWith<IllegalArgumentException> {
            decodePersistedClassicDuel(persisted.replace("\"version\":1", "\"version\":2"))
        }
    }

    @Test
    fun `secret-bearing payload types redact their string representation`() {
        val snapshot = ClassicDuelGame.exportSnapshot(start())
        val encoded = encodeClassicDuelSnapshot(snapshot)
        assertTrue(encoded.contains("Red fox"))
        assertFalse(snapshot.toString().contains("Red fox"))
        assertFalse(PersistedClassicDuel("match-uuid", false, snapshot).toString().contains("Red fox"))
    }

    private fun start(): ClassicDuelMatch = ClassicDuelGame.start(
        setup = setup,
        prompts = prompts,
        random = RandomSource { until -> if (until == 1) 0 else if (until == 100) 68 else 0 },
    )

    private fun finishRound(start: ClassicDuelMatch): ClassicDuelMatch {
        var match = start
        match = ClassicDuelGame.revealRoleCard(match, DuelSeat.FIRST)
        match = ClassicDuelGame.hideRoleCard(match, DuelSeat.FIRST)
        match = ClassicDuelGame.revealRoleCard(match, DuelSeat.SECOND)
        match = ClassicDuelGame.hideRoleCard(match, DuelSeat.SECOND)
        while (match.phase is ClassicDuelPhase.AssociationTurn) {
            val player = (match.phase as ClassicDuelPhase.AssociationTurn).player
            match = ClassicDuelGame.completeAssociation(match, player)
        }
        listOf(DuelSeat.FIRST, DuelSeat.SECOND).forEach { player ->
            match = ClassicDuelGame.revealPrivateVote(match, player)
            match = ClassicDuelGame.submitVote(match, player, ClassicDuelVote.OPPONENT_KNOWS_WORD)
        }
        match = ClassicDuelGame.continuePrivateDecision(match, DuelSeat.FIRST)
        match = ClassicDuelGame.submitGuess(match, DuelSeat.FIRST, "Red fox")
        match = ClassicDuelGame.continuePrivateDecision(match, DuelSeat.FIRST)
        match = ClassicDuelGame.continuePrivateDecision(match, DuelSeat.SECOND)
        match = ClassicDuelGame.completePrivatePass(match, DuelSeat.SECOND)
        match = ClassicDuelGame.continuePrivateDecision(match, DuelSeat.SECOND)
        match = ClassicDuelGame.revealResults(match)
        match = ClassicDuelGame.confirmAdjudication(match, DuelSeat.FIRST)
        match = ClassicDuelGame.confirmAdjudication(match, DuelSeat.SECOND)
        return ClassicDuelGame.finalizeRound(match)
    }
}
