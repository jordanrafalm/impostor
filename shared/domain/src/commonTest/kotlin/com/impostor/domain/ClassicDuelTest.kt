package com.impostor.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ClassicDuelTest {
    private val setup = ClassicDuelSetup(
        players = listOf(
            ClassicDuelPlayer("p1", "Ala"),
            ClassicDuelPlayer("p2", "Olek"),
        ),
        selectedCategoryIds = setOf("animals"),
    )
    private val prompts = listOf(
        ClassicDuelPrompt("animal-1", "animals", "Animals", "Red fox"),
        ClassicDuelPrompt("animal-2", "animals", "Animals", "Blue whale"),
    )

    @Test
    fun `one confirmation completes remaining alternating associations and opens voting`() {
        val initial = revealedRoles(started(0)).match
        val partial = ClassicDuelGame.completeAssociation(initial, (initial.phase as ClassicDuelPhase.AssociationTurn).player)
        val restored = ClassicDuelGame.restoreSnapshot(ClassicDuelGame.exportSnapshot(partial))
        val completed = ClassicDuelGame.completeAssociations(restored)
        assertEquals(
            ClassicDuelPhase.Handoff(DuelSeat.FIRST, ClassicDuelHandoffPurpose.PRIVATE_VOTE),
            completed.phase,
        )
        val snapshot = ClassicDuelGame.exportSnapshot(completed)
        assertEquals(listOf(DuelSeat.FIRST, DuelSeat.SECOND, DuelSeat.FIRST, DuelSeat.SECOND, DuelSeat.FIRST, DuelSeat.SECOND),
            snapshot.round.associations.map { it.player })
        ClassicDuelGame.restoreSnapshot(snapshot)
        assertFailsWith<IllegalStateException> { ClassicDuelGame.completeAssociations(completed) }
    }

    @Test
    fun `custom target decides winner while ties still continue`() {
        fun result(target: Int) = resolveRound(
            started(68, setup = setup.copy(targetScore = target)),
            guesses = mapOf(DuelSeat.FIRST to "Red fox"),
        )
        val low = result(3)
        assertEquals(ClassicDuelPhase.MatchFinished(DuelSeat.FIRST), low.phase)
        assertEquals(3, ClassicDuelGame.restoreSnapshot(ClassicDuelGame.exportSnapshot(low)).setup.targetScore)
        val rematch = ClassicDuelGame.rematch(low, prompts, ScriptedRandom(0, 0, 0))
        assertEquals(3, rematch.setup.targetScore)
        assertEquals(ClassicDuelPhase.Results, result(30).phase)
        val tied = resolveRound(started(0, setup = setup.copy(targetScore = 1)))
        assertEquals(ClassicDuelPhase.Results, tied.phase)
    }

    @Test
    fun `selected category survives recovery and applies to the next round without losing scores`() {
        val initial = started(0)
        assertFailsWith<IllegalStateException> { ClassicDuelGame.selectNextCategory(initial, "food") }
        val results = resolveRound(initial)
        assertFailsWith<IllegalArgumentException> { ClassicDuelGame.selectNextCategory(results, " ") }
        val changed = ClassicDuelGame.selectNextCategory(results, "food")
        val restored = ClassicDuelGame.restoreSnapshot(ClassicDuelGame.exportSnapshot(changed))
        assertEquals("food", restored.nextCategoryId)
        assertEquals(results.scores, restored.scores)
        assertEquals(setOf("animals"), restored.setup.selectedCategoryIds)
        val next = ClassicDuelGame.nextRound(
            restored,
            prompts + ClassicDuelPrompt("food-1", "food", "Food", "Pizza"),
            RandomSource { 0 },
        )
        assertEquals(setOf("food"), next.setup.selectedCategoryIds)
        assertEquals(results.scores, next.scores)
        assertNull(next.nextCategoryId)
        assertEquals("food", ClassicDuelGame.exportSnapshot(next).round.prompt.categoryId)
        ClassicDuelGame.restoreSnapshot(ClassicDuelGame.exportSnapshot(next))
    }

    @Test
    fun `combined private votes survive recovery and finalize without review`() {
        listOf(0, 40, 68, 96).forEach { ticket ->
            var state = prepareAssociations(started(ticket))
            for (seat in DuelSeat.entries) {
                state = ClassicDuelGame.revealPrivateVote(state, seat)
                val canGuess = ClassicDuelGame.canGuessDuringVote(state, seat)
                state = ClassicDuelGame.submitPrivateTurn(
                    state, seat, ClassicDuelVote.OPPONENT_KNOWS_WORD,
                    if (canGuess) "  RED  FOX  " else null,
                )
                state = ClassicDuelGame.restoreSnapshot(ClassicDuelGame.exportSnapshot(state))
                if (seat == DuelSeat.FIRST) {
                    assertEquals(
                        ClassicDuelPhase.Handoff(DuelSeat.SECOND, ClassicDuelHandoffPurpose.PRIVATE_VOTE),
                        state.phase,
                    )
                    assertFailsWith<IllegalStateException> { ClassicDuelGame.roundResult(state) }
                }
            }
            assertEquals(ClassicDuelPhase.ReadyToRevealResults, state.phase)
            state = ClassicDuelGame.finalizeTrustedRound(state)
            val result = ClassicDuelGame.roundResult(state)
            DuelSeat.entries.forEach { seat ->
                assertEquals(if (result.roles[seat] == DuelRole.IMPOSTOR) 2 else 0,
                    result.scoreBreakdown.getValue(seat).correctWordGuess)
                assertEquals(0, result.scoreBreakdown.getValue(seat).mutualFalseAssociationPenalty)
            }
            assertEquals(ClassicDuelGame.exportSnapshot(state),
                ClassicDuelGame.exportSnapshot(ClassicDuelGame.restoreSnapshot(ClassicDuelGame.exportSnapshot(state))))
            assertEquals(state.scores, ClassicDuelGame.finalizeTrustedRound(state).scores)
        }
    }

    @Test
    fun `nonmatching guess scores zero without adjudication and legacy vote remains recoverable`() {
        var state = prepareAssociations(started(68))
        state = ClassicDuelGame.revealPrivateVote(state, DuelSeat.FIRST)
        state = ClassicDuelGame.submitPrivateTurn(state, DuelSeat.FIRST, ClassicDuelVote.OPPONENT_KNOWS_WORD, "wrong")
        state = ClassicDuelGame.revealPrivateVote(state, DuelSeat.SECOND)
        state = ClassicDuelGame.submitPrivateTurn(state, DuelSeat.SECOND, ClassicDuelVote.OPPONENT_KNOWS_WORD, null)
        state = ClassicDuelGame.finalizeTrustedRound(state)
        assertEquals(0, ClassicDuelGame.roundResult(state).scoreBreakdown.getValue(DuelSeat.FIRST).correctWordGuess)

        var legacy = prepareAssociations(started(68))
        legacy = ClassicDuelGame.revealPrivateVote(legacy, DuelSeat.FIRST)
        legacy = ClassicDuelGame.submitVote(legacy, DuelSeat.FIRST, ClassicDuelVote.OPPONENT_KNOWS_WORD)
        legacy = ClassicDuelGame.revealPrivateVote(legacy, DuelSeat.SECOND)
        assertFalse(ClassicDuelGame.usesCombinedPrivateTurn(legacy, DuelSeat.SECOND))
        legacy = ClassicDuelGame.submitPrivateTurn(legacy, DuelSeat.SECOND, ClassicDuelVote.OPPONENT_KNOWS_WORD, null)
        assertEquals(ClassicDuelPhase.Handoff(DuelSeat.FIRST, ClassicDuelHandoffPurpose.PRIVATE_DECISION), legacy.phase)
        ClassicDuelGame.restoreSnapshot(ClassicDuelGame.exportSnapshot(legacy))
    }

    @Test
    fun `legacy pending disputes finalize without a challenge penalty`() {
        var state = prepareAssociations(started(68))
        for (seat in DuelSeat.entries) {
            state = ClassicDuelGame.revealPrivateVote(state, seat)
            state = ClassicDuelGame.submitVote(state, seat, ClassicDuelVote.OPPONENT_KNOWS_WORD)
        }
        state = ClassicDuelGame.continuePrivateDecision(state, DuelSeat.FIRST)
        state = ClassicDuelGame.submitGuess(state, DuelSeat.FIRST, "wrong")
        state = ClassicDuelGame.continuePrivateDecision(state, DuelSeat.FIRST)
        state = ClassicDuelGame.continuePrivateDecision(state, DuelSeat.SECOND)
        state = ClassicDuelGame.completePrivatePass(state, DuelSeat.SECOND)
        state = ClassicDuelGame.continuePrivateDecision(state, DuelSeat.SECOND)
        state = ClassicDuelGame.revealResults(state)
        state = ClassicDuelGame.challengeFalseAssociation(state, DuelSeat.FIRST, DuelSeat.SECOND, 0)
        state = ClassicDuelGame.recordGuessEquivalenceDecision(state, DuelSeat.FIRST, DuelSeat.FIRST, true)
        state = ClassicDuelGame.restoreSnapshot(ClassicDuelGame.exportSnapshot(state))

        val result = ClassicDuelGame.finalizeTrustedRound(state)
        assertEquals(0, ClassicDuelGame.roundResult(result).scoreBreakdown.getValue(DuelSeat.SECOND).mutualFalseAssociationPenalty)
        assertEquals(0, ClassicDuelGame.roundResult(result).scoreBreakdown.getValue(DuelSeat.FIRST).correctWordGuess)
        ClassicDuelGame.restoreSnapshot(ClassicDuelGame.exportSnapshot(result))
    }

    @Test
    fun `role lottery uses every normal and post-double-impostor ticket with exact boundaries`() {
        val normalCounts = mutableMapOf<ClassicDuelRoles, Int>()
        repeat(100) { ticket ->
            val roles = drawClassicDuelRoles(false, RandomSource { ticket })
            normalCounts[roles] = (normalCounts[roles] ?: 0) + 1
        }
        assertEquals(40, normalCounts[ClassicDuelRoles(DuelRole.INNOCENT, DuelRole.INNOCENT)])
        assertEquals(28, normalCounts[ClassicDuelRoles(DuelRole.INNOCENT, DuelRole.IMPOSTOR)])
        assertEquals(28, normalCounts[ClassicDuelRoles(DuelRole.IMPOSTOR, DuelRole.INNOCENT)])
        assertEquals(4, normalCounts[ClassicDuelRoles(DuelRole.IMPOSTOR, DuelRole.IMPOSTOR)])

        assertEquals(
            ClassicDuelRoles(DuelRole.INNOCENT, DuelRole.INNOCENT),
            drawClassicDuelRoles(false, RandomSource { 39 }),
        )
        assertEquals(
            ClassicDuelRoles(DuelRole.INNOCENT, DuelRole.IMPOSTOR),
            drawClassicDuelRoles(false, RandomSource { 40 }),
        )
        assertEquals(
            ClassicDuelRoles(DuelRole.IMPOSTOR, DuelRole.INNOCENT),
            drawClassicDuelRoles(false, RandomSource { 68 }),
        )
        assertEquals(
            ClassicDuelRoles(DuelRole.IMPOSTOR, DuelRole.IMPOSTOR),
            drawClassicDuelRoles(false, RandomSource { 96 }),
        )

        var requestedTickets = 0
        val afterDoubleCounts = mutableMapOf<ClassicDuelRoles, Int>()
        repeat(96) { ticket ->
            val roles = drawClassicDuelRoles(true, RandomSource {
                requestedTickets = it
                ticket
            })
            afterDoubleCounts[roles] = (afterDoubleCounts[roles] ?: 0) + 1
        }
        assertEquals(96, requestedTickets)
        assertEquals(40, afterDoubleCounts[ClassicDuelRoles(DuelRole.INNOCENT, DuelRole.INNOCENT)])
        assertEquals(28, afterDoubleCounts[ClassicDuelRoles(DuelRole.INNOCENT, DuelRole.IMPOSTOR)])
        assertEquals(28, afterDoubleCounts[ClassicDuelRoles(DuelRole.IMPOSTOR, DuelRole.INNOCENT)])
        assertFalse(afterDoubleCounts.containsKey(ClassicDuelRoles(DuelRole.IMPOSTOR, DuelRole.IMPOSTOR)))
        assertEquals(
            ClassicDuelRoles(DuelRole.IMPOSTOR, DuelRole.INNOCENT),
            drawClassicDuelRoles(true, RandomSource { 68 }),
        )
        assertFailsWith<IllegalArgumentException> {
            drawClassicDuelRoles(false, RandomSource { 100 })
        }
    }

    @Test
    fun `private cards expose only the current player's role and innocents secret`() {
        val expected = mapOf(
            0 to listOf(DuelRole.INNOCENT, DuelRole.INNOCENT),
            40 to listOf(DuelRole.INNOCENT, DuelRole.IMPOSTOR),
            68 to listOf(DuelRole.IMPOSTOR, DuelRole.INNOCENT),
            96 to listOf(DuelRole.IMPOSTOR, DuelRole.IMPOSTOR),
        )
        expected.forEach { (ticket, roles) ->
            val match = started(ticket)
            val firstCardMatch = ClassicDuelGame.revealRoleCard(match, DuelSeat.FIRST)
            val firstCard = ClassicDuelGame.privateCardFor(firstCardMatch, DuelSeat.FIRST)
            assertEquals(roles[0], firstCard.role)
            assertEquals(if (roles[0] == DuelRole.INNOCENT) "Red fox" else null, firstCard.secretWord)
            assertFailsWith<IllegalStateException> {
                ClassicDuelGame.privateCardFor(firstCardMatch, DuelSeat.SECOND)
            }

            val secondCardMatch = ClassicDuelGame.revealRoleCard(
                ClassicDuelGame.hideRoleCard(firstCardMatch, DuelSeat.FIRST),
                DuelSeat.SECOND,
            )
            val secondCard = ClassicDuelGame.privateCardFor(secondCardMatch, DuelSeat.SECOND)
            assertEquals(roles[1], secondCard.role)
            assertEquals(if (roles[1] == DuelRole.INNOCENT) "Red fox" else null, secondCard.secretWord)
        }
    }

    @Test
    fun `invalid role reveal and association transitions are rejected`() {
        var match = started(40)
        assertFailsWith<IllegalStateException> {
            ClassicDuelGame.privateCardFor(match, DuelSeat.FIRST)
        }
        assertFailsWith<IllegalStateException> {
            ClassicDuelGame.revealRoleCard(match, DuelSeat.SECOND)
        }
        match = ClassicDuelGame.revealRoleCard(match, DuelSeat.FIRST)
        assertFailsWith<IllegalStateException> {
            ClassicDuelGame.hideRoleCard(match, DuelSeat.SECOND)
        }
        match = ClassicDuelGame.hideRoleCard(match, DuelSeat.FIRST)
        match = ClassicDuelGame.revealRoleCard(match, DuelSeat.SECOND)
        match = ClassicDuelGame.hideRoleCard(match, DuelSeat.SECOND)
        val turn = match.phase as ClassicDuelPhase.AssociationTurn
        assertFailsWith<IllegalStateException> {
            ClassicDuelGame.completeAssociation(match, turn.player.other())
        }
    }

    @Test
    fun `association turns strictly alternate starting with the round starter`() {
        val match = revealedRoles(started(roleTicket = 0, starterTicket = 0)).match
        val actual = mutableListOf<DuelSeat>()
        var state = match
        while (state.phase is ClassicDuelPhase.AssociationTurn) {
            val phase = state.phase as ClassicDuelPhase.AssociationTurn
            actual += phase.player
            state = ClassicDuelGame.completeAssociation(state, phase.player)
        }
        assertEquals(
            listOf(
                DuelSeat.FIRST,
                DuelSeat.SECOND,
                DuelSeat.FIRST,
                DuelSeat.SECOND,
                DuelSeat.FIRST,
                DuelSeat.SECOND,
            ),
            actual,
        )
        assertEquals(
            ClassicDuelPhase.Handoff(DuelSeat.FIRST, ClassicDuelHandoffPurpose.PRIVATE_VOTE),
            state.phase,
        )
    }

    @Test
    fun `vote is secret immutable and results remain guarded until all private turns close`() {
        var match = prepareAssociations(started(roleTicket = 68))
        assertFailsWith<IllegalStateException> {
            ClassicDuelGame.revealPrivateVote(match, DuelSeat.SECOND)
        }
        match = ClassicDuelGame.revealPrivateVote(match, DuelSeat.FIRST)
        match = ClassicDuelGame.submitVote(match, DuelSeat.FIRST, ClassicDuelVote.OPPONENT_KNOWS_WORD)
        assertFailsWith<IllegalStateException> {
            ClassicDuelGame.revealPrivateVote(match, DuelSeat.FIRST)
        }
        match = ClassicDuelGame.revealPrivateVote(match, DuelSeat.SECOND)
        match = ClassicDuelGame.submitVote(match, DuelSeat.SECOND, ClassicDuelVote.OPPONENT_IS_IMPOSTOR)
        assertFailsWith<IllegalStateException> {
            ClassicDuelGame.roundResult(match)
        }

        match = ClassicDuelGame.continuePrivateDecision(match, DuelSeat.FIRST)
        assertTrue(match.phase is ClassicDuelPhase.PrivateGuess)
        assertFailsWith<IllegalStateException> {
            ClassicDuelGame.submitGuess(match, DuelSeat.SECOND, "Red fox")
        }
        match = ClassicDuelGame.submitGuess(match, DuelSeat.FIRST, "Red fox")
        assertFailsWith<IllegalStateException> {
            ClassicDuelGame.submitGuess(match, DuelSeat.FIRST, "Red fox")
        }
        match = ClassicDuelGame.continuePrivateDecision(match, DuelSeat.FIRST)
        match = ClassicDuelGame.continuePrivateDecision(match, DuelSeat.SECOND)
        assertTrue(match.phase is ClassicDuelPhase.PrivatePass)
        assertFailsWith<IllegalStateException> {
            ClassicDuelGame.submitGuess(match, DuelSeat.SECOND, "Red fox")
        }
        match = ClassicDuelGame.completePrivatePass(match, DuelSeat.SECOND)
        match = ClassicDuelGame.continuePrivateDecision(match, DuelSeat.SECOND)
        assertEquals(ClassicDuelPhase.ReadyToRevealResults, match.phase)
        assertFailsWith<IllegalStateException> {
            ClassicDuelGame.completePrivatePass(match, DuelSeat.SECOND)
        }
        match = ClassicDuelGame.revealResults(match)
        assertEquals("Red fox", ClassicDuelGame.provisionalReveal(match).prompt.secretWord)
        assertFailsWith<IllegalStateException> {
            ClassicDuelGame.roundResult(match)
        }
        match = ClassicDuelGame.confirmAdjudication(match, DuelSeat.FIRST)
        assertFailsWith<IllegalStateException> {
            ClassicDuelGame.finalizeRound(match)
        }
        match = ClassicDuelGame.confirmAdjudication(match, DuelSeat.SECOND)
        match = ClassicDuelGame.finalizeRound(match)
        assertEquals("Red fox", ClassicDuelGame.roundResult(match).prompt.secretWord)
        assertEquals(match.scores, ClassicDuelGame.finalizeRound(match).scores)
    }

    @Test
    fun `non-identical guesses and false associations require mutual adjudication before scores`() {
        var match = prepareAssociations(started(roleTicket = 68))
        listOf(DuelSeat.FIRST, DuelSeat.SECOND).forEach { seat ->
            match = ClassicDuelGame.revealPrivateVote(match, seat)
            match = ClassicDuelGame.submitVote(match, seat, ClassicDuelVote.OPPONENT_KNOWS_WORD)
        }
        match = ClassicDuelGame.continuePrivateDecision(match, DuelSeat.FIRST)
        match = ClassicDuelGame.submitGuess(match, DuelSeat.FIRST, "red fox!")
        match = ClassicDuelGame.continuePrivateDecision(match, DuelSeat.FIRST)
        match = ClassicDuelGame.continuePrivateDecision(match, DuelSeat.SECOND)
        match = ClassicDuelGame.completePrivatePass(match, DuelSeat.SECOND)
        match = ClassicDuelGame.continuePrivateDecision(match, DuelSeat.SECOND)
        match = ClassicDuelGame.revealResults(match)

        assertEquals(0, match.scores.getValue(DuelSeat.FIRST))
        assertEquals(false, ClassicDuelGame.provisionalReveal(match).exactGuessMatches[DuelSeat.FIRST])
        match = ClassicDuelGame.recordGuessEquivalenceDecision(match, DuelSeat.FIRST, DuelSeat.FIRST, true)
        match = ClassicDuelGame.recordGuessEquivalenceDecision(match, DuelSeat.FIRST, DuelSeat.SECOND, false)
        match = ClassicDuelGame.challengeFalseAssociation(
            match,
            challenger = DuelSeat.FIRST,
            challengedPlayer = DuelSeat.SECOND,
            associationIndex = 0,
        )
        match = ClassicDuelGame.recordAssociationChallengeDecision(
            match,
            challengedPlayer = DuelSeat.SECOND,
            associationIndex = 0,
            player = DuelSeat.SECOND,
            agreesItWasFalse = true,
        )
        match = ClassicDuelGame.confirmAdjudication(match, DuelSeat.FIRST)
        match = ClassicDuelGame.confirmAdjudication(match, DuelSeat.SECOND)
        assertFailsWith<IllegalStateException> {
            ClassicDuelGame.finalizeRound(match)
        }
        assertEquals(0, match.scores.getValue(DuelSeat.FIRST))

        match = ClassicDuelGame.recordGuessEquivalenceDecision(match, DuelSeat.FIRST, DuelSeat.SECOND, true)
        assertTrue(match.phase == ClassicDuelPhase.Adjudication)
        assertTrue(match.round.let { it.adjudicationConfirmedBy.isEmpty() })
        match = ClassicDuelGame.confirmAdjudication(match, DuelSeat.FIRST)
        match = ClassicDuelGame.confirmAdjudication(match, DuelSeat.SECOND)
        val finalized = ClassicDuelGame.finalizeRound(match)
        assertEquals(5, finalized.scores.getValue(DuelSeat.FIRST))
        assertEquals(-2, finalized.scores.getValue(DuelSeat.SECOND))
        assertEquals(2, ClassicDuelGame.roundResult(finalized).scoreBreakdown.getValue(DuelSeat.FIRST).correctWordGuess)
        assertEquals(finalized.scores, ClassicDuelGame.finalizeRound(finalized).scores)
    }

    @Test
    fun `versioned snapshots round trip each phase and strictly reject malformed state`() {
        fun roundTrip(state: ClassicDuelMatch): ClassicDuelMatch {
            val snapshot = ClassicDuelGame.exportSnapshot(state)
            assertFalse(snapshot.toString().contains("Red fox"))
            return ClassicDuelGame.restoreSnapshot(snapshot).also {
                assertEquals(snapshot, ClassicDuelGame.exportSnapshot(it))
            }
        }

        var match = roundTrip(started(roleTicket = 68))
        match = roundTrip(ClassicDuelGame.revealRoleCard(match, DuelSeat.FIRST))
        match = roundTrip(ClassicDuelGame.hideRoleCard(match, DuelSeat.FIRST))
        match = roundTrip(ClassicDuelGame.revealRoleCard(match, DuelSeat.SECOND))
        match = roundTrip(ClassicDuelGame.hideRoleCard(match, DuelSeat.SECOND))
        while (match.phase is ClassicDuelPhase.AssociationTurn) {
            val player = (match.phase as ClassicDuelPhase.AssociationTurn).player
            match = roundTrip(ClassicDuelGame.completeAssociation(match, player))
        }
        match = roundTrip(ClassicDuelGame.revealPrivateVote(match, DuelSeat.FIRST))
        match = roundTrip(ClassicDuelGame.submitVote(match, DuelSeat.FIRST, ClassicDuelVote.OPPONENT_KNOWS_WORD))
        match = roundTrip(ClassicDuelGame.revealPrivateVote(match, DuelSeat.SECOND))
        match = roundTrip(ClassicDuelGame.submitVote(match, DuelSeat.SECOND, ClassicDuelVote.OPPONENT_KNOWS_WORD))
        match = roundTrip(ClassicDuelGame.continuePrivateDecision(match, DuelSeat.FIRST))
        match = roundTrip(ClassicDuelGame.submitGuess(match, DuelSeat.FIRST, "not exact"))
        match = roundTrip(ClassicDuelGame.continuePrivateDecision(match, DuelSeat.FIRST))
        match = roundTrip(ClassicDuelGame.continuePrivateDecision(match, DuelSeat.SECOND))
        match = roundTrip(ClassicDuelGame.completePrivatePass(match, DuelSeat.SECOND))
        match = roundTrip(ClassicDuelGame.continuePrivateDecision(match, DuelSeat.SECOND))
        match = roundTrip(ClassicDuelGame.revealResults(match))
        match = roundTrip(ClassicDuelGame.recordGuessEquivalenceDecision(match, DuelSeat.FIRST, DuelSeat.FIRST, false))
        match = roundTrip(ClassicDuelGame.recordGuessEquivalenceDecision(match, DuelSeat.FIRST, DuelSeat.SECOND, false))
        match = roundTrip(
            ClassicDuelGame.challengeFalseAssociation(
                match,
                challenger = DuelSeat.FIRST,
                challengedPlayer = DuelSeat.SECOND,
                associationIndex = 0,
            ),
        )
        match = roundTrip(
            ClassicDuelGame.recordAssociationChallengeDecision(
                match,
                challengedPlayer = DuelSeat.SECOND,
                associationIndex = 0,
                player = DuelSeat.SECOND,
                agreesItWasFalse = false,
            ),
        )
        match = roundTrip(ClassicDuelGame.confirmAdjudication(match, DuelSeat.FIRST))
        match = roundTrip(ClassicDuelGame.confirmAdjudication(match, DuelSeat.SECOND))
        val finishedRound = roundTrip(ClassicDuelGame.finalizeRound(match))
        assertEquals(ClassicDuelPhase.Results, finishedRound.phase)
        val next = ClassicDuelGame.nextRound(finishedRound, prompts, ScriptedRandom(0, 68))
        val nextRestored = roundTrip(next)
        assertEquals(finishedRound.round.roles, nextRestored.previousRoundRoles)
        assertEquals(finishedRound.usedPromptIds + "animal-2", nextRestored.usedPromptIds)

        val malformed = ClassicDuelGame.exportSnapshot(nextRestored)
        assertFailsWith<IllegalArgumentException> {
            ClassicDuelGame.restoreSnapshot(malformed.copy(version = 2))
        }
        assertFailsWith<IllegalArgumentException> {
            ClassicDuelGame.restoreSnapshot(malformed.copy(phase = ClassicDuelPhase.Results))
        }
        assertFailsWith<IllegalArgumentException> {
            ClassicDuelGame.restoreSnapshot(
                malformed.copy(round = malformed.round.copy(votes = mapOf(DuelSeat.FIRST to ClassicDuelVote.OPPONENT_IS_IMPOSTOR))),
            )
        }
    }

    @Test
    fun `scoring rewards correct identification bluff and guess and applies only mutual penalties`() {
        val innocentRound = ClassicDuelGame.roundResult(resolveRound(
            started(roleTicket = 0),
            votes = mapOf(
                DuelSeat.FIRST to ClassicDuelVote.OPPONENT_KNOWS_WORD,
                DuelSeat.SECOND to ClassicDuelVote.OPPONENT_KNOWS_WORD,
            ),
            challenges = mapOf(
                DuelSeat.FIRST to listOf(0 to true, 1 to true),
                DuelSeat.SECOND to listOf(0 to true),
            ),
        ))
        assertEquals(1, innocentRound.scoreBreakdown.getValue(DuelSeat.FIRST).total)
        assertEquals(-2, innocentRound.scoreBreakdown.getValue(DuelSeat.FIRST).mutualFalseAssociationPenalty)
        assertEquals(1, innocentRound.scoreBreakdown.getValue(DuelSeat.SECOND).total)

        val impostorRound = ClassicDuelGame.roundResult(resolveRound(
            started(roleTicket = 68),
            votes = mapOf(
                DuelSeat.FIRST to ClassicDuelVote.OPPONENT_KNOWS_WORD,
                DuelSeat.SECOND to ClassicDuelVote.OPPONENT_KNOWS_WORD,
            ),
            guesses = mapOf(DuelSeat.FIRST to "  red   FOX "),
        ))
        assertEquals(5, impostorRound.scoreBreakdown.getValue(DuelSeat.FIRST).total)
        assertEquals(1, impostorRound.scoreBreakdown.getValue(DuelSeat.FIRST).correctOpponentRole)
        assertEquals(2, impostorRound.scoreBreakdown.getValue(DuelSeat.FIRST).successfulBluff)
        assertEquals(2, impostorRound.scoreBreakdown.getValue(DuelSeat.FIRST).correctWordGuess)
        assertEquals(0, impostorRound.scoreBreakdown.getValue(DuelSeat.SECOND).total)
        assertEquals(mapOf(DuelSeat.FIRST to "red   FOX"), impostorRound.guesses)

        val mutualImpostorRound = ClassicDuelGame.roundResult(resolveRound(
            started(roleTicket = 96),
            votes = mapOf(
                DuelSeat.FIRST to ClassicDuelVote.OPPONENT_KNOWS_WORD,
                DuelSeat.SECOND to ClassicDuelVote.OPPONENT_KNOWS_WORD,
            ),
            guesses = mapOf(DuelSeat.FIRST to "Red fox", DuelSeat.SECOND to "red fox"),
        ))
        assertEquals(4, mutualImpostorRound.scoreBreakdown.getValue(DuelSeat.FIRST).total)
        assertEquals(4, mutualImpostorRound.scoreBreakdown.getValue(DuelSeat.SECOND).total)
        assertEquals(0, mutualImpostorRound.scoreBreakdown.getValue(DuelSeat.FIRST).mutualFalseAssociationPenalty)
        assertEquals("Red fox", mutualImpostorRound.guesses.getValue(DuelSeat.FIRST))
        assertEquals("red fox", mutualImpostorRound.guesses.getValue(DuelSeat.SECOND))

        val negativeRound = ClassicDuelGame.roundResult(resolveRound(
            started(roleTicket = 0),
            votes = mapOf(
                DuelSeat.FIRST to ClassicDuelVote.OPPONENT_IS_IMPOSTOR,
                DuelSeat.SECOND to ClassicDuelVote.OPPONENT_IS_IMPOSTOR,
            ),
            challenges = mapOf(
                DuelSeat.FIRST to listOf(0 to true, 1 to true),
                DuelSeat.SECOND to listOf(0 to true),
            ),
        ))
        assertEquals(-2, negativeRound.scoresAfterRound.getValue(DuelSeat.FIRST))
        assertEquals(-2, negativeRound.scoresAfterRound.getValue(DuelSeat.SECOND))
    }

    @Test
    fun `canonically equivalent unicode answers match without accepting different words`() {
        fun round(answer: String): ClassicDuelRoundResult {
            val match = ClassicDuelGame.start(
                setup,
                listOf(ClassicDuelPrompt("word", "animals", "Animals", "Żółć")),
                RandomSource { if (it == 100) 68 else 0 },
            )
            return ClassicDuelGame.roundResult(resolveRound(match, guesses = mapOf(DuelSeat.FIRST to answer)))
        }

        assertEquals(2, round("  Z\u0307O\u0301ŁC\u0301  ").scoreBreakdown.getValue(DuelSeat.FIRST).correctWordGuess)
        assertEquals(0, round("zolc").scoreBreakdown.getValue(DuelSeat.FIRST).correctWordGuess)
    }

    @Test
    fun `prompt IDs are not reused until available prompts are exhausted`() {
        val first = started(roleTicket = 0)
        val firstResult = resolveRound(first)
        val second = ClassicDuelGame.nextRound(firstResult, prompts, ScriptedRandom(0, 0))
        assertEquals(setOf("animal-1", "animal-2"), second.usedPromptIds)
        val secondResult = resolveRound(second)
        val third = ClassicDuelGame.nextRound(secondResult, prompts, ScriptedRandom(0, 0))
        assertEquals("animal-1", ClassicDuelGame.exportSnapshot(third).round.prompt.id)
        assertEquals(setOf("animal-1", "animal-2"), third.usedPromptIds)
    }

    @Test
    fun `match requires eleven points after a complete round and rematch resets scores`() {
        var match = started(roleTicket = 68)
        repeat(2) { roundIndex ->
            match = resolveRound(
                match,
                votes = mapOf(
                    DuelSeat.FIRST to ClassicDuelVote.OPPONENT_KNOWS_WORD,
                    DuelSeat.SECOND to ClassicDuelVote.OPPONENT_KNOWS_WORD,
                ),
                guesses = mapOf(DuelSeat.FIRST to ClassicDuelGame.exportSnapshot(match).round.prompt.secretWord),
            )
            if (roundIndex == 0) {
                assertEquals(5, match.scores.getValue(DuelSeat.FIRST))
                assertTrue(match.phase == ClassicDuelPhase.Results)
                match = ClassicDuelGame.nextRound(match, prompts, ScriptedRandom(0, 68))
            }
        }
        assertEquals(10, match.scores.getValue(DuelSeat.FIRST))
        assertEquals(ClassicDuelPhase.Results, match.phase)

        val thirdStart = ClassicDuelGame.nextRound(match, prompts, ScriptedRandom(0, 68))
        val finished = resolveRound(
            thirdStart,
            votes = mapOf(
                DuelSeat.FIRST to ClassicDuelVote.OPPONENT_KNOWS_WORD,
                DuelSeat.SECOND to ClassicDuelVote.OPPONENT_KNOWS_WORD,
            ),
            guesses = mapOf(DuelSeat.FIRST to ClassicDuelGame.exportSnapshot(thirdStart).round.prompt.secretWord),
        )
        assertEquals(15, finished.scores.getValue(DuelSeat.FIRST))
        assertEquals(ClassicDuelPhase.MatchFinished(DuelSeat.FIRST), finished.phase)
        assertFailsWith<IllegalStateException> {
            ClassicDuelGame.nextRound(finished, prompts, ScriptedRandom(0, 0))
        }

        val rematch = ClassicDuelGame.rematch(finished, prompts, ScriptedRandom(0, 0, 0))
        assertEquals(setup, rematch.setup)
        assertEquals(1, rematch.roundNumber)
        assertEquals(mapOf(DuelSeat.FIRST to 0, DuelSeat.SECOND to 0), rematch.scores)
        assertEquals(1, rematch.usedPromptIds.size)
        assertFailsWith<IllegalStateException> {
            ClassicDuelGame.rematch(rematch, prompts, ScriptedRandom(0, 0, 0))
        }
    }

    @Test
    fun `overtime remains tied below eleven and a sub-threshold lead cannot win`() {
        val correctInnocentVotes = mapOf(
            DuelSeat.FIRST to ClassicDuelVote.OPPONENT_KNOWS_WORD,
            DuelSeat.SECOND to ClassicDuelVote.OPPONENT_KNOWS_WORD,
        )
        var match = resolveRound(started(roleTicket = 0), votes = correctInnocentVotes)
        match = resolveRound(
            ClassicDuelGame.nextRound(match, prompts, ScriptedRandom(0, 96)),
            votes = correctInnocentVotes,
        )
        match = resolveRound(
            ClassicDuelGame.nextRound(match, prompts, ScriptedRandom(0, 0)),
            votes = correctInnocentVotes,
        )
        match = resolveRound(
            ClassicDuelGame.nextRound(match, prompts, ScriptedRandom(0, 0)),
            votes = correctInnocentVotes,
        )
        assertEquals(11, match.scores.getValue(DuelSeat.FIRST))
        assertEquals(11, match.scores.getValue(DuelSeat.SECOND))
        assertEquals(ClassicDuelPhase.Results, match.phase)
        assertNull(ClassicDuelGame.roundResult(match).winner)

        val wrongVotes = mapOf(
            DuelSeat.FIRST to ClassicDuelVote.OPPONENT_IS_IMPOSTOR,
            DuelSeat.SECOND to ClassicDuelVote.OPPONENT_IS_IMPOSTOR,
        )
        val bothPenalized = resolveRound(
            ClassicDuelGame.nextRound(match, prompts, ScriptedRandom(0, 0)),
            votes = wrongVotes,
            challenges = mapOf(
                DuelSeat.FIRST to listOf(0 to true),
                DuelSeat.SECOND to listOf(0 to true),
            ),
        )
        assertEquals(9, bothPenalized.scores.getValue(DuelSeat.FIRST))
        assertEquals(9, bothPenalized.scores.getValue(DuelSeat.SECOND))
        assertEquals(ClassicDuelPhase.Results, bothPenalized.phase)

        val subThresholdLead = resolveRound(
            ClassicDuelGame.nextRound(bothPenalized, prompts, ScriptedRandom(0, 0)),
            votes = wrongVotes,
            challenges = mapOf(DuelSeat.FIRST to listOf(0 to true)),
        )
        assertEquals(7, subThresholdLead.scores.getValue(DuelSeat.FIRST))
        assertEquals(9, subThresholdLead.scores.getValue(DuelSeat.SECOND))
        assertEquals(ClassicDuelPhase.Results, subThresholdLead.phase)
        assertNull(ClassicDuelGame.roundResult(subThresholdLead).winner)
    }

    @Test
    fun `setup requires exactly two distinct named players and a positive target`() {
        assertEquals(
            ClassicDuelSetupValidation.Invalid(ClassicDuelSetupValidation.Reason.PLAYER_COUNT_MUST_BE_TWO),
            validateClassicDuelSetup(setup.copy(players = setup.players.take(1))),
        )
        assertEquals(
            ClassicDuelSetupValidation.Invalid(ClassicDuelSetupValidation.Reason.DUPLICATE_PLAYER_NAMES),
            validateClassicDuelSetup(
                setup.copy(players = listOf(setup.players[0], setup.players[1].copy(displayName = " ala "))),
            ),
        )
        assertEquals(
            ClassicDuelSetupValidation.Invalid(ClassicDuelSetupValidation.Reason.INVALID_TARGET_SCORE),
            validateClassicDuelSetup(setup.copy(targetScore = 0)),
        )
        assertEquals(
            ClassicDuelSetupValidation.Invalid(ClassicDuelSetupValidation.Reason.INVALID_TARGET_SCORE),
            validateClassicDuelSetup(setup.copy(targetScore = 31)),
        )
        assertEquals(ClassicDuelSetupValidation.Valid, validateClassicDuelSetup(setup.copy(targetScore = 1)))
        assertEquals(ClassicDuelSetupValidation.Valid, validateClassicDuelSetup(setup.copy(targetScore = 30)))
    }

    private fun started(
        roleTicket: Int,
        starterTicket: Int = 0,
        setup: ClassicDuelSetup = this.setup,
    ): ClassicDuelMatch = ClassicDuelGame.start(
        setup = setup,
        prompts = prompts,
        random = ScriptedRandom(0, roleTicket, starterTicket),
    )

    private fun prepareAssociations(match: ClassicDuelMatch): ClassicDuelMatch {
        var state = revealedRoles(match).match
        while (state.phase is ClassicDuelPhase.AssociationTurn) {
            val turn = state.phase as ClassicDuelPhase.AssociationTurn
            state = ClassicDuelGame.completeAssociation(state, turn.player)
        }
        return state
    }

    private data class RevealedRoles(
        val match: ClassicDuelMatch,
        val roles: ClassicDuelRoles,
    )

    private fun revealedRoles(match: ClassicDuelMatch): RevealedRoles {
        var state = ClassicDuelGame.revealRoleCard(match, DuelSeat.FIRST)
        val firstRole = ClassicDuelGame.privateCardFor(state, DuelSeat.FIRST).role
        state = ClassicDuelGame.hideRoleCard(state, DuelSeat.FIRST)
        state = ClassicDuelGame.revealRoleCard(state, DuelSeat.SECOND)
        val secondRole = ClassicDuelGame.privateCardFor(state, DuelSeat.SECOND).role
        state = ClassicDuelGame.hideRoleCard(state, DuelSeat.SECOND)
        return RevealedRoles(state, ClassicDuelRoles(firstRole, secondRole))
    }

    private fun resolveRound(
        start: ClassicDuelMatch,
        votes: Map<DuelSeat, ClassicDuelVote> = mapOf(
            DuelSeat.FIRST to ClassicDuelVote.OPPONENT_KNOWS_WORD,
            DuelSeat.SECOND to ClassicDuelVote.OPPONENT_KNOWS_WORD,
        ),
        guesses: Map<DuelSeat, String?> = emptyMap(),
        challenges: Map<DuelSeat, List<Pair<Int, Boolean>>> = emptyMap(),
        guessDecisions: Map<DuelSeat, Map<DuelSeat, Boolean>> = emptyMap(),
    ): ClassicDuelMatch {
        var state = prepareAssociations(start)
        listOf(DuelSeat.FIRST, DuelSeat.SECOND).forEach { seat ->
            state = ClassicDuelGame.revealPrivateVote(state, seat)
            state = ClassicDuelGame.submitVote(state, seat, votes.getValue(seat))
        }
        listOf(DuelSeat.FIRST, DuelSeat.SECOND).forEach { seat ->
            state = ClassicDuelGame.continuePrivateDecision(state, seat)
            state = when (state.phase) {
                is ClassicDuelPhase.PrivateGuess ->
                    ClassicDuelGame.submitGuess(state, seat, guesses[seat])

                is ClassicDuelPhase.PrivatePass ->
                    ClassicDuelGame.completePrivatePass(state, seat)

                else -> error("Expected a private guess or pass for $seat, got ${state.phase}")
            }
            state = ClassicDuelGame.continuePrivateDecision(state, seat)
        }
        assertEquals(ClassicDuelPhase.ReadyToRevealResults, state.phase)
        state = ClassicDuelGame.revealResults(state)
        val provisional = ClassicDuelGame.provisionalReveal(state)
        provisional.guesses.forEach { (guesser, answer) ->
            if (
                answer != null &&
                provisional.exactGuessMatches[guesser] == false
            ) {
                DuelSeat.entries.forEach { judge ->
                    state = ClassicDuelGame.recordGuessEquivalenceDecision(
                        state,
                        guesser,
                        judge,
                        guessDecisions[guesser]?.get(judge) ?: false,
                    )
                }
            }
        }
        challenges.forEach { (target, rulings) ->
            rulings.forEach { (index, accepted) ->
                state = ClassicDuelGame.challengeFalseAssociation(
                    state,
                    challenger = target.other(),
                    challengedPlayer = target,
                    associationIndex = index,
                )
                state = ClassicDuelGame.recordAssociationChallengeDecision(
                    state,
                    challengedPlayer = target,
                    associationIndex = index,
                    player = target,
                    agreesItWasFalse = accepted,
                )
            }
        }
        state = ClassicDuelGame.confirmAdjudication(state, DuelSeat.FIRST)
        state = ClassicDuelGame.confirmAdjudication(state, DuelSeat.SECOND)
        return ClassicDuelGame.finalizeRound(state)
    }

    private class ScriptedRandom(vararg values: Int) : RandomSource {
        private val scripted = values.toList()
        private var index = 0

        override fun nextInt(until: Int): Int {
            val value = scripted.getOrElse(index) { 0 }
            index++
            return value.also { require(it in 0 until until) }
        }
    }
}
