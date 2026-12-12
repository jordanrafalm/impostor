package com.impostor.domain

const val CLASSIC_DUEL_WINNING_SCORE = 11
const val CLASSIC_DUEL_MIN_TARGET_SCORE = 1
const val CLASSIC_DUEL_MAX_TARGET_SCORE = 30

/**
 * Pure rules for the two-player, pass-and-play Classic DUEL mode.
 *
 * A [ClassicDuelMatch] deliberately exposes no role, vote, guess, or secret prompt while a
 * round is active. The current player can obtain a role card only during their private reveal;
 * round details become available only after both players have voted and every impostor has
 * used or passed their one guess.
 */
data class ClassicDuelPlayer(val id: String, val displayName: String)

enum class DuelSeat {
    FIRST,
    SECOND,
    ;

    fun other(): DuelSeat = if (this == FIRST) SECOND else FIRST
}

enum class DuelRole {
    INNOCENT,
    IMPOSTOR,
}

data class ClassicDuelSetup(
    val players: List<ClassicDuelPlayer>,
    val selectedCategoryIds: Set<String>,
    val associationsPerPlayer: Int = 3,
    val targetScore: Int = CLASSIC_DUEL_WINNING_SCORE,
)

sealed interface ClassicDuelSetupValidation {
    data object Valid : ClassicDuelSetupValidation
    data class Invalid(val reason: Reason) : ClassicDuelSetupValidation

    enum class Reason {
        PLAYER_COUNT_MUST_BE_TWO,
        EMPTY_PLAYER_ID,
        DUPLICATE_PLAYER_IDS,
        EMPTY_PLAYER_NAME,
        DUPLICATE_PLAYER_NAMES,
        NO_CATEGORY,
        INVALID_ASSOCIATION_COUNT,
        INVALID_TARGET_SCORE,
    }
}

fun validateClassicDuelSetup(setup: ClassicDuelSetup): ClassicDuelSetupValidation {
    if (setup.players.size != 2) {
        return ClassicDuelSetupValidation.Invalid(
            ClassicDuelSetupValidation.Reason.PLAYER_COUNT_MUST_BE_TWO,
        )
    }
    if (setup.players.any { it.id.isBlank() }) {
        return ClassicDuelSetupValidation.Invalid(ClassicDuelSetupValidation.Reason.EMPTY_PLAYER_ID)
    }
    if (setup.players.map { it.id.trim() }.toSet().size != 2) {
        return ClassicDuelSetupValidation.Invalid(ClassicDuelSetupValidation.Reason.DUPLICATE_PLAYER_IDS)
    }
    if (setup.players.any { it.displayName.trim().isEmpty() }) {
        return ClassicDuelSetupValidation.Invalid(ClassicDuelSetupValidation.Reason.EMPTY_PLAYER_NAME)
    }
    if (setup.players.map { it.displayName.trim().lowercase() }.toSet().size != 2) {
        return ClassicDuelSetupValidation.Invalid(ClassicDuelSetupValidation.Reason.DUPLICATE_PLAYER_NAMES)
    }
    if (setup.selectedCategoryIds.isEmpty() || setup.selectedCategoryIds.any { it.isBlank() }) {
        return ClassicDuelSetupValidation.Invalid(ClassicDuelSetupValidation.Reason.NO_CATEGORY)
    }
    if (setup.associationsPerPlayer !in 1..5) {
        return ClassicDuelSetupValidation.Invalid(ClassicDuelSetupValidation.Reason.INVALID_ASSOCIATION_COUNT)
    }
    if (setup.targetScore !in CLASSIC_DUEL_MIN_TARGET_SCORE..CLASSIC_DUEL_MAX_TARGET_SCORE) {
        return ClassicDuelSetupValidation.Invalid(ClassicDuelSetupValidation.Reason.INVALID_TARGET_SCORE)
    }
    return ClassicDuelSetupValidation.Valid
}

data class ClassicDuelPrompt(
    val id: String,
    val categoryId: String,
    val categoryName: String,
    val secretWord: String,
) {
    override fun toString(): String =
        "ClassicDuelPrompt(id=$id, categoryId=$categoryId, categoryName=$categoryName, secretWord=<redacted>)"
}

data class ClassicDuelRoles(
    val first: DuelRole,
    val second: DuelRole,
) {
    operator fun get(seat: DuelSeat): DuelRole = if (seat == DuelSeat.FIRST) first else second

    val isDoubleImpostor: Boolean
        get() = first == DuelRole.IMPOSTOR && second == DuelRole.IMPOSTOR
}

/**
 * Draws from 100 tickets (40/28/28/4). After a double-impostor round, draws from 96 tickets:
 * 40/28/28/0, which proportionally redistributes the unavailable four tickets.
 */
fun drawClassicDuelRoles(
    previousRoundWasDoubleImpostor: Boolean,
    random: RandomSource,
): ClassicDuelRoles {
    val ticketCount = if (previousRoundWasDoubleImpostor) 96 else 100
    val ticket = random.nextInt(ticketCount)
    require(ticket in 0 until ticketCount) {
        "RandomSource returned $ticket for range 0 until $ticketCount"
    }
    return when {
        ticket < 40 -> ClassicDuelRoles(DuelRole.INNOCENT, DuelRole.INNOCENT)
        ticket < 68 -> ClassicDuelRoles(DuelRole.INNOCENT, DuelRole.IMPOSTOR)
        ticket < 96 -> ClassicDuelRoles(DuelRole.IMPOSTOR, DuelRole.INNOCENT)
        else -> ClassicDuelRoles(DuelRole.IMPOSTOR, DuelRole.IMPOSTOR)
    }
}

enum class ClassicDuelHandoffPurpose {
    ROLE_CARD,
    PRIVATE_VOTE,
    PRIVATE_DECISION,
}

sealed interface ClassicDuelPhase {
    data class Handoff(val player: DuelSeat, val purpose: ClassicDuelHandoffPurpose) : ClassicDuelPhase
    data class PrivateRoleCard(val player: DuelSeat) : ClassicDuelPhase
    data class AssociationTurn(val index: Int, val player: DuelSeat) : ClassicDuelPhase
    data class PrivateVote(val player: DuelSeat) : ClassicDuelPhase
    data class PrivateGuess(val player: DuelSeat) : ClassicDuelPhase
    data class PrivatePass(val player: DuelSeat) : ClassicDuelPhase
    data object ReadyToRevealResults : ClassicDuelPhase
    data object Adjudication : ClassicDuelPhase
    data object Results : ClassicDuelPhase
    data class MatchFinished(val winner: DuelSeat) : ClassicDuelPhase
}

data class ClassicDuelPrivateCard(
    val role: DuelRole,
    val categoryName: String,
    /** Null for an impostor: the secret word is never supplied to that private card. */
    val secretWord: String?,
) {
    override fun toString(): String =
        "ClassicDuelPrivateCard(role=$role, categoryName=$categoryName, secretWord=<redacted>)"
}

enum class ClassicDuelVote {
    OPPONENT_KNOWS_WORD,
    OPPONENT_IS_IMPOSTOR,
}

data class ClassicDuelAssociation(
    val player: DuelSeat,
    /** Zero-based association number for that player. */
    val playerAssociationIndex: Int,
)

/** A challenged clue is penalizable only when both seats explicitly decide true. */
data class ClassicDuelAssociationChallenge(
    val challenger: DuelSeat,
    val challengedPlayer: DuelSeat,
    val associationIndex: Int,
    val decisions: Map<DuelSeat, Boolean>,
)

data class ClassicDuelScoreBreakdown(
    val correctOpponentRole: Int = 0,
    val successfulBluff: Int = 0,
    val correctWordGuess: Int = 0,
    val mutualFalseAssociationPenalty: Int = 0,
) {
    val total: Int
        get() = correctOpponentRole + successfulBluff + correctWordGuess + mutualFalseAssociationPenalty
}

data class ClassicDuelRoundResult(
    val roundNumber: Int,
    val prompt: ClassicDuelPrompt,
    val roles: ClassicDuelRoles,
    val votes: Map<DuelSeat, ClassicDuelVote>,
    /** Null means that an impostor used their one attempt to pass. Innocents have no entry. */
    val guesses: Map<DuelSeat, String?>,
    val associations: List<ClassicDuelAssociation>,
    val scoreBreakdown: Map<DuelSeat, ClassicDuelScoreBreakdown>,
    val scoresAfterRound: Map<DuelSeat, Int>,
    val winner: DuelSeat?,
) {
    override fun toString(): String =
        "ClassicDuelRoundResult(roundNumber=$roundNumber, scoresAfterRound=$scoresAfterRound, privateDetails=<redacted>)"
}

/** Public reveal data, available during adjudication before any score is applied. */
data class ClassicDuelProvisionalReveal(
    val roundNumber: Int,
    val prompt: ClassicDuelPrompt,
    val roles: ClassicDuelRoles,
    val votes: Map<DuelSeat, ClassicDuelVote>,
    val guesses: Map<DuelSeat, String?>,
    val associations: List<ClassicDuelAssociation>,
    /** Exact normalized matches are known hits; non-identical guesses await both decisions. */
    val exactGuessMatches: Map<DuelSeat, Boolean>,
    val guessJudgments: Map<DuelSeat, Map<DuelSeat, Boolean>>,
    val associationChallenges: List<ClassicDuelAssociationChallenge>,
) {
    override fun toString(): String =
        "ClassicDuelProvisionalReveal(roundNumber=$roundNumber, privateDetails=<redacted>)"
}

/**
 * Versioned, serialization-friendly representation of the complete in-memory domain state.
 * The domain intentionally has no serializer dependency; data-layer code can encode these
 * public value types using its chosen encrypted store format.
 */
data class ClassicDuelSnapshotV1(
    val version: Int = 1,
    val setup: ClassicDuelSetup,
    val scores: Map<DuelSeat, Int>,
    val roundNumber: Int,
    val usedPromptIds: Set<String>,
    val phase: ClassicDuelPhase,
    val currentStarter: DuelSeat,
    val previousRoundRoles: ClassicDuelRoles?,
    val round: ClassicDuelRoundSnapshot,
    val result: ClassicDuelRoundResult?,
    val nextCategoryId: String? = null,
) {
    override fun toString(): String =
        "ClassicDuelSnapshotV1(version=$version, roundNumber=$roundNumber, phase=$phase, secretState=<redacted>)"
}

data class ClassicDuelRoundSnapshot(
    val prompt: ClassicDuelPrompt,
    val roles: ClassicDuelRoles,
    val starter: DuelSeat,
    val scoresBeforeRound: Map<DuelSeat, Int>,
    val roleCardsCompleted: Set<DuelSeat>,
    val associations: List<ClassicDuelAssociation>,
    val votes: Map<DuelSeat, ClassicDuelVote>,
    /** Present only for impostors who have submitted their one guess or pass. */
    val guesses: Map<DuelSeat, String?>,
    val privateTurnCompletedBy: Set<DuelSeat>,
    val guessJudgments: Map<DuelSeat, Map<DuelSeat, Boolean>>,
    val associationChallenges: List<ClassicDuelAssociationChallenge>,
    val adjudicationConfirmedBy: Set<DuelSeat>,
) {
    override fun toString(): String = "ClassicDuelRoundSnapshot(privateDetails=<redacted>)"
}

class ClassicDuelMatch internal constructor(
    val setup: ClassicDuelSetup,
    val scores: Map<DuelSeat, Int>,
    val roundNumber: Int,
    val usedPromptIds: Set<String>,
    val phase: ClassicDuelPhase,
    /** The starter of this round; the following round starts with the other seat. */
    val currentStarter: DuelSeat,
    /** Roles in the most recently completed round, used to validate the no-consecutive-II rule. */
    val previousRoundRoles: ClassicDuelRoles?,
    internal val round: ClassicDuelRoundState,
    internal val result: ClassicDuelRoundResult? = null,
    val nextCategoryId: String? = null,
)

internal data class ClassicDuelRoundState(
    val prompt: ClassicDuelPrompt,
    val roles: ClassicDuelRoles,
    val starter: DuelSeat,
    val scoresBeforeRound: Map<DuelSeat, Int>,
    val roleCardsCompleted: Set<DuelSeat> = emptySet(),
    val associations: List<ClassicDuelAssociation> = emptyList(),
    val votes: Map<DuelSeat, ClassicDuelVote> = emptyMap(),
    val guesses: Map<DuelSeat, String?> = emptyMap(),
    val privateTurnCompletedBy: Set<DuelSeat> = emptySet(),
    val guessJudgments: Map<DuelSeat, Map<DuelSeat, Boolean>> = emptyMap(),
    val associationChallenges: List<ClassicDuelAssociationChallenge> = emptyList(),
    val adjudicationConfirmedBy: Set<DuelSeat> = emptySet(),
) {
    override fun toString(): String = "ClassicDuelRoundState(privateDetails=<redacted>)"
}

object ClassicDuelGame {
    fun start(
        setup: ClassicDuelSetup,
        prompts: List<ClassicDuelPrompt>,
        random: RandomSource,
    ): ClassicDuelMatch {
        check(validateClassicDuelSetup(setup) == ClassicDuelSetupValidation.Valid) {
            "Invalid Classic DUEL setup: ${validateClassicDuelSetup(setup)}"
        }
        val frozenSetup = setup.copy(
            players = setup.players.toList(),
            selectedCategoryIds = setup.selectedCategoryIds.toSet(),
        )
        val prompt = selectPrompt(frozenSetup, prompts, emptySet(), random)
        val roles = drawClassicDuelRoles(previousRoundWasDoubleImpostor = false, random)
        val starter = randomSeat(random)
        val scores = initialScores()
        val round = ClassicDuelRoundState(
            prompt = prompt,
            roles = roles,
            starter = starter,
            scoresBeforeRound = scores,
        )
        return ClassicDuelMatch(
            setup = frozenSetup,
            scores = scores,
            roundNumber = 1,
            usedPromptIds = setOf(prompt.id),
            phase = ClassicDuelPhase.Handoff(DuelSeat.FIRST, ClassicDuelHandoffPurpose.ROLE_CARD),
            currentStarter = starter,
            previousRoundRoles = null,
            round = round,
        )
    }

    /** Shows a role card only to the seat currently holding the private reveal. */
    fun revealRoleCard(match: ClassicDuelMatch, player: DuelSeat): ClassicDuelMatch {
        val phase = match.phase as? ClassicDuelPhase.Handoff
        check(phase == ClassicDuelPhase.Handoff(player, ClassicDuelHandoffPurpose.ROLE_CARD)) {
            "Role card reveal is not available to $player"
        }
        return match.copy(phase = ClassicDuelPhase.PrivateRoleCard(player))
    }

    fun privateCardFor(match: ClassicDuelMatch, player: DuelSeat): ClassicDuelPrivateCard {
        check(match.phase == ClassicDuelPhase.PrivateRoleCard(player)) {
            "Private role card is not available to $player"
        }
        val role = match.round.roles[player]
        return ClassicDuelPrivateCard(
            role = role,
            categoryName = match.round.prompt.categoryName,
            secretWord = if (role == DuelRole.INNOCENT) match.round.prompt.secretWord else null,
        )
    }

    fun hideRoleCard(match: ClassicDuelMatch, player: DuelSeat): ClassicDuelMatch {
        check(match.phase == ClassicDuelPhase.PrivateRoleCard(player)) {
            "There is no role card to hide for $player"
        }
        val completed = match.round.roleCardsCompleted + player
        val updatedRound = match.round.copy(roleCardsCompleted = completed)
        val nextPhase = if (player == DuelSeat.FIRST) {
            ClassicDuelPhase.Handoff(DuelSeat.SECOND, ClassicDuelHandoffPurpose.ROLE_CARD)
        } else {
            ClassicDuelPhase.AssociationTurn(index = 0, player = associationQueue(match.setup, match.round.starter)[0])
        }
        return match.copy(round = updatedRound, phase = nextPhase)
    }

    /** Category is public during the association round; the secret word is not. */
    fun currentCategoryName(match: ClassicDuelMatch): String = match.round.prompt.categoryName

    /**
     * Advances after one association is spoken aloud. The domain intentionally stores no
     * association text: spoken clues are not captured by the game.
     */
    fun completeAssociation(
        match: ClassicDuelMatch,
        player: DuelSeat,
    ): ClassicDuelMatch {
        val phase = match.phase as? ClassicDuelPhase.AssociationTurn
        check(phase?.player == player) { "It is not $player's association turn" }
        val association = ClassicDuelAssociation(
            player = player,
            playerAssociationIndex = match.round.associations.count { it.player == player },
        )
        val updatedRound = match.round.copy(associations = match.round.associations + association)
        val queue = associationQueue(match.setup, match.round.starter)
        val nextIndex = phase.index + 1
        val nextPhase = if (nextIndex < queue.size) {
            ClassicDuelPhase.AssociationTurn(index = nextIndex, player = queue[nextIndex])
        } else {
            ClassicDuelPhase.Handoff(DuelSeat.FIRST, ClassicDuelHandoffPurpose.PRIVATE_VOTE)
        }
        return match.copy(round = updatedRound, phase = nextPhase)
    }

    fun completeAssociations(match: ClassicDuelMatch): ClassicDuelMatch {
        check(match.phase is ClassicDuelPhase.AssociationTurn) { "Associations are not active" }
        var current = match
        while (current.phase is ClassicDuelPhase.AssociationTurn) {
            val player = (current.phase as ClassicDuelPhase.AssociationTurn).player
            current = completeAssociation(current, player)
        }
        return current
    }

    /** Opens the current player's secret vote. Votes are not included in match state exposed to callers. */
    fun revealPrivateVote(match: ClassicDuelMatch, player: DuelSeat): ClassicDuelMatch {
        check(match.phase == ClassicDuelPhase.Handoff(player, ClassicDuelHandoffPurpose.PRIVATE_VOTE)) {
            "Private vote is not available to $player"
        }
        check(player !in match.round.votes) { "$player has already voted" }
        return match.copy(phase = ClassicDuelPhase.PrivateVote(player))
    }

    fun submitVote(
        match: ClassicDuelMatch,
        player: DuelSeat,
        vote: ClassicDuelVote,
    ): ClassicDuelMatch {
        check(match.phase == ClassicDuelPhase.PrivateVote(player)) { "It is not $player's private vote" }
        val updatedRound = match.round.copy(votes = match.round.votes + (player to vote))
        val nextPhase = if (updatedRound.votes.size < DuelSeat.entries.size) {
            val nextVoter = DuelSeat.entries.first { it !in updatedRound.votes }
            ClassicDuelPhase.Handoff(nextVoter, ClassicDuelHandoffPurpose.PRIVATE_VOTE)
        } else {
            ClassicDuelPhase.Handoff(DuelSeat.FIRST, ClassicDuelHandoffPurpose.PRIVATE_DECISION)
        }
        return match.copy(
            round = updatedRound,
            phase = nextPhase,
        )
    }

    /** Older snapshots may already contain a vote without its separate private decision. */
    fun usesCombinedPrivateTurn(match: ClassicDuelMatch, player: DuelSeat): Boolean {
        check(match.phase == ClassicDuelPhase.PrivateVote(player))
        return match.round.votes.keys.all { it in match.round.privateTurnCompletedBy }
    }

    fun canGuessDuringVote(match: ClassicDuelMatch, player: DuelSeat): Boolean {
        check(match.phase == ClassicDuelPhase.PrivateVote(player))
        return usesCombinedPrivateTurn(match, player) && match.round.roles[player] == DuelRole.IMPOSTOR
    }

    /** True when this combined private turn is the last one, so confirming it ends the round. */
    fun completesPrivateTurns(match: ClassicDuelMatch, player: DuelSeat): Boolean {
        check(match.phase == ClassicDuelPhase.PrivateVote(player))
        return usesCombinedPrivateTurn(match, player) &&
            DuelSeat.entries.all { it == player || it in match.round.votes }
    }

    /** Records a vote and the same player's optional guess before passing the device. */
    fun submitPrivateTurn(
        match: ClassicDuelMatch,
        player: DuelSeat,
        vote: ClassicDuelVote,
        guess: String?,
    ): ClassicDuelMatch {
        check(match.phase == ClassicDuelPhase.PrivateVote(player))
        require(guess == null || guess.isNotBlank())
        if (!usesCombinedPrivateTurn(match, player)) {
            require(guess == null)
            return submitVote(match, player, vote)
        }
        val isImpostor = match.round.roles[player] == DuelRole.IMPOSTOR
        require(isImpostor || guess == null)
        val updatedRound = match.round.copy(
            votes = match.round.votes + (player to vote),
            guesses = if (isImpostor) match.round.guesses + (player to guess?.trim()) else match.round.guesses,
            privateTurnCompletedBy = match.round.privateTurnCompletedBy + player,
        )
        val next = DuelSeat.entries.firstOrNull { it !in updatedRound.votes }
        return match.copy(
            round = updatedRound,
            phase = if (next == null) ClassicDuelPhase.ReadyToRevealResults
                else ClassicDuelPhase.Handoff(next, ClassicDuelHandoffPurpose.PRIVATE_VOTE),
        )
    }

    /**
     * Completes the current private decision handoff. Every player gets a second private turn:
     * an impostor can make one guess, while an innocent sees a neutral completion screen.
     * This keeps the handoff count the same regardless of roles.
     */
    fun continuePrivateDecision(match: ClassicDuelMatch, player: DuelSeat): ClassicDuelMatch {
        check(match.phase == ClassicDuelPhase.Handoff(player, ClassicDuelHandoffPurpose.PRIVATE_DECISION)) {
            "Private decision handoff is not available to $player"
        }
        check(player in match.round.votes) { "$player must vote before continuing" }
        if (player !in match.round.privateTurnCompletedBy) {
            return match.copy(
                phase = if (match.round.roles[player] == DuelRole.IMPOSTOR) {
                    ClassicDuelPhase.PrivateGuess(player)
                } else {
                    ClassicDuelPhase.PrivatePass(player)
                },
            )
        }
        val nextVoter = DuelSeat.entries.firstOrNull { it !in match.round.privateTurnCompletedBy }
        return match.copy(
            phase = if (nextVoter == null) {
                ClassicDuelPhase.ReadyToRevealResults
            } else {
                ClassicDuelPhase.Handoff(nextVoter, ClassicDuelHandoffPurpose.PRIVATE_DECISION)
            },
        )
    }

    /** A null guess is an explicit pass. Each impostor can submit exactly one guess or pass. */
    fun submitGuess(
        match: ClassicDuelMatch,
        player: DuelSeat,
        guess: String?,
    ): ClassicDuelMatch {
        check(match.phase == ClassicDuelPhase.PrivateGuess(player)) { "It is not $player's guessing turn" }
        require(guess == null || guess.isNotBlank()) { "A guess must be non-blank or an explicit pass" }
        val updatedRound = match.round.copy(
            guesses = match.round.guesses + (player to guess?.trim()),
            privateTurnCompletedBy = match.round.privateTurnCompletedBy + player,
        )
        return match.copy(
            round = updatedRound,
            phase = ClassicDuelPhase.Handoff(player, ClassicDuelHandoffPurpose.PRIVATE_DECISION),
        )
    }

    /** Completes the same private second turn for an innocent, without exposing whether guessing was available. */
    fun completePrivatePass(match: ClassicDuelMatch, player: DuelSeat): ClassicDuelMatch {
        check(match.phase == ClassicDuelPhase.PrivatePass(player)) {
            "A neutral private pass is not available to $player"
        }
        check(match.round.roles[player] == DuelRole.INNOCENT)
        val updatedRound = match.round.copy(privateTurnCompletedBy = match.round.privateTurnCompletedBy + player)
        return match.copy(
            round = updatedRound,
            phase = ClassicDuelPhase.Handoff(player, ClassicDuelHandoffPurpose.PRIVATE_DECISION),
        )
    }

    /** Reveals the shared facts, but does not calculate or apply any score yet. */
    fun revealResults(match: ClassicDuelMatch): ClassicDuelMatch {
        check(match.phase == ClassicDuelPhase.ReadyToRevealResults) {
            "The reveal cannot start before both votes and both private turns are complete"
        }
        return match.copy(phase = ClassicDuelPhase.Adjudication)
    }

    fun provisionalReveal(match: ClassicDuelMatch): ClassicDuelProvisionalReveal {
        check(match.phase == ClassicDuelPhase.Adjudication) { "There is no provisional reveal yet" }
        val exactMatches = match.round.guesses.mapValues { (_, guess) ->
            guess != null && normalizeAnswer(guess) == normalizeAnswer(match.round.prompt.secretWord)
        }
        return ClassicDuelProvisionalReveal(
            roundNumber = match.roundNumber,
            prompt = match.round.prompt,
            roles = match.round.roles,
            votes = match.round.votes.toMap(),
            guesses = match.round.guesses.toMap(),
            associations = match.round.associations.toList(),
            exactGuessMatches = exactMatches,
            guessJudgments = match.round.guessJudgments.mapValues { it.value.toMap() },
            associationChallenges = match.round.associationChallenges.toList(),
        )
    }

    /** Records one player's decision on a non-identical impostor answer. */
    fun recordGuessEquivalenceDecision(
        match: ClassicDuelMatch,
        guesser: DuelSeat,
        judge: DuelSeat,
        isEquivalent: Boolean,
    ): ClassicDuelMatch {
        requireAdjudication(match)
        check(match.round.roles[guesser] == DuelRole.IMPOSTOR) { "$guesser is not an impostor" }
        val guess = match.round.guesses[guesser]
        check(guess != null) { "$guesser did not submit a guess" }
        check(normalizeAnswer(guess) != normalizeAnswer(match.round.prompt.secretWord)) {
            "An exact guess does not need semantic adjudication"
        }
        val decisions = match.round.guessJudgments[guesser].orEmpty() + (judge to isEquivalent)
        val updatedRound = match.round.copy(
            guessJudgments = match.round.guessJudgments + (guesser to decisions),
            adjudicationConfirmedBy = emptySet(),
        )
        return match.copy(round = updatedRound)
    }

    /** Starts a mutual false-association ruling; the challenger explicitly votes that it was false. */
    fun challengeFalseAssociation(
        match: ClassicDuelMatch,
        challenger: DuelSeat,
        challengedPlayer: DuelSeat,
        associationIndex: Int,
    ): ClassicDuelMatch {
        requireAdjudication(match)
        require(challenger != challengedPlayer) { "A player cannot challenge their own association" }
        check(match.round.roles[challengedPlayer] == DuelRole.INNOCENT) {
            "Only an innocent player's association can receive this penalty"
        }
        requireAssociationExists(match, challengedPlayer, associationIndex)
        check(match.round.associationChallenges.none {
            it.challengedPlayer == challengedPlayer && it.associationIndex == associationIndex
        }) { "This association already has a challenge" }
        val challenge = ClassicDuelAssociationChallenge(
            challenger = challenger,
            challengedPlayer = challengedPlayer,
            associationIndex = associationIndex,
            decisions = mapOf(challenger to true),
        )
        val updatedRound = match.round.copy(
            associationChallenges = match.round.associationChallenges + challenge,
            adjudicationConfirmedBy = emptySet(),
        )
        return match.copy(round = updatedRound)
    }

    /** Either player may confirm or reject a proposed false-association penalty. */
    fun recordAssociationChallengeDecision(
        match: ClassicDuelMatch,
        challengedPlayer: DuelSeat,
        associationIndex: Int,
        player: DuelSeat,
        agreesItWasFalse: Boolean,
    ): ClassicDuelMatch {
        requireAdjudication(match)
        val challengeIndex = match.round.associationChallenges.indexOfFirst {
            it.challengedPlayer == challengedPlayer && it.associationIndex == associationIndex
        }
        check(challengeIndex >= 0) { "No challenge exists for this association" }
        val challenge = match.round.associationChallenges[challengeIndex]
        check(player == challenge.challenger || player == challenge.challengedPlayer) {
            "Only the challenger and challenged player may decide this ruling"
        }
        val updatedChallenge = challenge.copy(decisions = challenge.decisions + (player to agreesItWasFalse))
        val updatedChallenges = match.round.associationChallenges.toMutableList()
        updatedChallenges[challengeIndex] = updatedChallenge
        return match.copy(
            round = match.round.copy(
                associationChallenges = updatedChallenges,
                adjudicationConfirmedBy = emptySet(),
            ),
        )
    }

    /** Explicitly closes a player's adjudication review; finalization requires both confirmations. */
    fun confirmAdjudication(match: ClassicDuelMatch, player: DuelSeat): ClassicDuelMatch {
        requireAdjudication(match)
        return match.copy(
            round = match.round.copy(adjudicationConfirmedBy = match.round.adjudicationConfirmedBy + player),
        )
    }

    /** Applies a round's score once, after all answer judgments and review confirmations are resolved. */
    fun finalizeRound(match: ClassicDuelMatch): ClassicDuelMatch {
        if (match.phase == ClassicDuelPhase.Results || match.phase is ClassicDuelPhase.MatchFinished) {
            return match
        }
        requireAdjudication(match)
        check(match.round.adjudicationConfirmedBy.containsAll(DuelSeat.entries)) {
            "Both players must confirm adjudication before finalizing"
        }
        check(match.round.associationChallenges.all { it.decisions.keys.containsAll(DuelSeat.entries) }) {
            "Both players must decide every proposed association challenge"
        }
        check(unresolvedGuessJudgments(match.round).isEmpty()) {
            "Every non-identical answer needs matching decisions from both players"
        }
        val penalizedInnocents = match.round.associationChallenges.asSequence()
            .filter { challenge ->
                challenge.decisions.keys.containsAll(DuelSeat.entries) &&
                    challenge.decisions.values.all { it }
            }
            .map { it.challengedPlayer }
            .toSet()
        val breakdown = DuelSeat.entries.associateWith { seat ->
            scoreFor(match.round, seat, seat in penalizedInnocents)
        }
        val updatedScores = DuelSeat.entries.associateWith { seat ->
            match.round.scoresBeforeRound.getValue(seat) + breakdown.getValue(seat).total
        }
        val winner = findWinner(updatedScores, match.setup.targetScore)
        val result = ClassicDuelRoundResult(
            roundNumber = match.roundNumber,
            prompt = match.round.prompt,
            roles = match.round.roles,
            votes = match.round.votes.toMap(),
            guesses = match.round.guesses.toMap(),
            associations = match.round.associations.toList(),
            scoreBreakdown = breakdown,
            scoresAfterRound = updatedScores,
            winner = winner,
        )
        return match.copy(
            scores = updatedScores,
            phase = if (winner == null) ClassicDuelPhase.Results else ClassicDuelPhase.MatchFinished(winner),
            result = result,
        )
    }

    /** Finalizes without new disputes, preserving already agreed legacy guess decisions. */
    fun finalizeTrustedRound(match: ClassicDuelMatch): ClassicDuelMatch {
        if (match.phase == ClassicDuelPhase.Results || match.phase is ClassicDuelPhase.MatchFinished) return match
        val revealed = if (match.phase == ClassicDuelPhase.ReadyToRevealResults) revealResults(match) else match
        requireAdjudication(revealed)
        val judgments = revealed.round.guesses.mapNotNull { (seat, guess) ->
            if (guess == null || normalizeAnswer(guess) == normalizeAnswer(revealed.round.prompt.secretWord)) {
                null
            } else {
                val old = revealed.round.guessJudgments[seat].orEmpty()
                val accepted = old.keys.containsAll(DuelSeat.entries) && old.values.all { it }
                seat to DuelSeat.entries.associateWith { accepted }
            }
        }.toMap()
        return finalizeRound(revealed.copy(round = revealed.round.copy(
            guessJudgments = judgments,
            associationChallenges = emptyList(),
            adjudicationConfirmedBy = DuelSeat.entries.toSet(),
        )))
    }

    fun roundResult(match: ClassicDuelMatch): ClassicDuelRoundResult {
        check(match.phase == ClassicDuelPhase.Results || match.phase is ClassicDuelPhase.MatchFinished) {
            "Round results are still private"
        }
        return checkNotNull(match.result)
    }

    fun selectNextCategory(match: ClassicDuelMatch, categoryId: String): ClassicDuelMatch {
        check(match.phase == ClassicDuelPhase.Results) { "Category can only be changed after a round" }
        require(categoryId.isNotBlank()) { "Category ID cannot be blank" }
        return match.copy(nextCategoryId = categoryId)
    }

    /** Starts a full new round, alternating the starter and avoiding used prompt IDs while possible. */
    fun nextRound(
        match: ClassicDuelMatch,
        prompts: List<ClassicDuelPrompt>,
        random: RandomSource,
    ): ClassicDuelMatch {
        check(match.phase == ClassicDuelPhase.Results) { "A new round is available only after non-final results" }
        return createNextRound(
            previous = match,
            prompts = prompts,
            random = random,
            starter = match.currentStarter.other(),
        )
    }

    /** Rematch retains setup but starts a fresh match with reset scores and used prompt IDs. */
    fun rematch(
        match: ClassicDuelMatch,
        prompts: List<ClassicDuelPrompt>,
        random: RandomSource,
    ): ClassicDuelMatch {
        check(match.phase is ClassicDuelPhase.MatchFinished) { "A rematch is available only after a winner is decided" }
        return start(match.setup, prompts, random)
    }

    /** Exports every piece of recoverable state, including active secrets and adjudication. */
    fun exportSnapshot(match: ClassicDuelMatch): ClassicDuelSnapshotV1 = ClassicDuelSnapshotV1(
        setup = match.setup.copy(
            players = match.setup.players.toList(),
            selectedCategoryIds = match.setup.selectedCategoryIds.toSet(),
        ),
        scores = match.scores.toMap(),
        roundNumber = match.roundNumber,
        usedPromptIds = match.usedPromptIds.toSet(),
        phase = match.phase,
        currentStarter = match.currentStarter,
        previousRoundRoles = match.previousRoundRoles,
        round = ClassicDuelRoundSnapshot(
            prompt = match.round.prompt.copy(),
            roles = match.round.roles,
            starter = match.round.starter,
            scoresBeforeRound = match.round.scoresBeforeRound.toMap(),
            roleCardsCompleted = match.round.roleCardsCompleted.toSet(),
            associations = match.round.associations.toList(),
            votes = match.round.votes.toMap(),
            guesses = match.round.guesses.toMap(),
            privateTurnCompletedBy = match.round.privateTurnCompletedBy.toSet(),
            guessJudgments = match.round.guessJudgments.mapValues { it.value.toMap() },
            associationChallenges = match.round.associationChallenges.map { it.copy(decisions = it.decisions.toMap()) },
            adjudicationConfirmedBy = match.round.adjudicationConfirmedBy.toSet(),
        ),
        nextCategoryId = match.nextCategoryId,
        result = match.result?.copy(
            votes = match.result.votes.toMap(),
            guesses = match.result.guesses.toMap(),
            associations = match.result.associations.toList(),
            scoreBreakdown = match.result.scoreBreakdown.toMap(),
            scoresAfterRound = match.result.scoresAfterRound.toMap(),
        ),
    )

    /**
     * Restores a typed snapshot after strict structural and phase validation. It does not write
     * storage; callers must encrypt persisted snapshots and must never log their contents.
     */
    fun restoreSnapshot(snapshot: ClassicDuelSnapshotV1): ClassicDuelMatch {
        require(snapshot.version == 1) { "Unsupported Classic DUEL snapshot version: ${snapshot.version}" }
        val round = ClassicDuelRoundState(
            prompt = snapshot.round.prompt,
            roles = snapshot.round.roles,
            starter = snapshot.round.starter,
            scoresBeforeRound = snapshot.round.scoresBeforeRound.toMap(),
            roleCardsCompleted = snapshot.round.roleCardsCompleted.toSet(),
            associations = snapshot.round.associations.toList(),
            votes = snapshot.round.votes.toMap(),
            guesses = snapshot.round.guesses.toMap(),
            privateTurnCompletedBy = snapshot.round.privateTurnCompletedBy.toSet(),
            guessJudgments = snapshot.round.guessJudgments.mapValues { it.value.toMap() },
            associationChallenges = snapshot.round.associationChallenges.map {
                it.copy(decisions = it.decisions.toMap())
            },
            adjudicationConfirmedBy = snapshot.round.adjudicationConfirmedBy.toSet(),
        )
        val restored = ClassicDuelMatch(
            setup = snapshot.setup,
            scores = snapshot.scores.toMap(),
            roundNumber = snapshot.roundNumber,
            usedPromptIds = snapshot.usedPromptIds.toSet(),
            phase = snapshot.phase,
            currentStarter = snapshot.currentStarter,
            previousRoundRoles = snapshot.previousRoundRoles,
            round = round,
            result = snapshot.result?.copy(
                votes = snapshot.result.votes.toMap(),
                guesses = snapshot.result.guesses.toMap(),
                associations = snapshot.result.associations.toList(),
                scoreBreakdown = snapshot.result.scoreBreakdown.toMap(),
                scoresAfterRound = snapshot.result.scoresAfterRound.toMap(),
            ),
            nextCategoryId = snapshot.nextCategoryId,
        )
        validateRestoredMatch(restored)
        return restored
    }

    private fun createNextRound(
        previous: ClassicDuelMatch,
        prompts: List<ClassicDuelPrompt>,
        random: RandomSource,
        starter: DuelSeat,
    ): ClassicDuelMatch {
        val setup = previous.nextCategoryId?.let {
            previous.setup.copy(selectedCategoryIds = setOf(it))
        } ?: previous.setup
        val prompt = selectPrompt(setup, prompts, previous.usedPromptIds, random)
        val roles = drawClassicDuelRoles(
            previousRoundWasDoubleImpostor = previous.round.roles.isDoubleImpostor,
            random = random,
        )
        val round = ClassicDuelRoundState(
            prompt = prompt,
            roles = roles,
            starter = starter,
            scoresBeforeRound = previous.scores,
        )
        return ClassicDuelMatch(
            setup = setup,
            scores = previous.scores,
            roundNumber = previous.roundNumber + 1,
            usedPromptIds = previous.usedPromptIds + prompt.id,
            phase = ClassicDuelPhase.Handoff(DuelSeat.FIRST, ClassicDuelHandoffPurpose.ROLE_CARD),
            currentStarter = starter,
            previousRoundRoles = previous.round.roles,
            round = round,
        )
    }

    private fun selectPrompt(
        setup: ClassicDuelSetup,
        prompts: List<ClassicDuelPrompt>,
        usedPromptIds: Set<String>,
        random: RandomSource,
    ): ClassicDuelPrompt {
        val eligible = prompts.filter {
            it.categoryId in setup.selectedCategoryIds &&
                it.id.isNotBlank() &&
                it.categoryName.isNotBlank() &&
                it.secretWord.isNotBlank()
        }
        require(eligible.isNotEmpty()) { "No usable prompts are available for the selected categories" }
        require(eligible.map { it.id }.toSet().size == eligible.size) { "Prompt IDs must be unique" }
        val unused = eligible.filterNot { it.id in usedPromptIds }
        val pool = unused.ifEmpty { eligible }
        val index = random.nextInt(pool.size)
        require(index in pool.indices) { "RandomSource returned $index for range 0 until ${pool.size}" }
        return pool[index]
    }

    private fun randomSeat(random: RandomSource): DuelSeat {
        val index = random.nextInt(DuelSeat.entries.size)
        require(index in DuelSeat.entries.indices) {
            "RandomSource returned $index for range 0 until ${DuelSeat.entries.size}"
        }
        return DuelSeat.entries[index]
    }

    private fun associationQueue(setup: ClassicDuelSetup, starter: DuelSeat): List<DuelSeat> = buildList {
        repeat(setup.associationsPerPlayer) {
            add(starter)
            add(starter.other())
        }
    }

    private fun validateRestoredMatch(match: ClassicDuelMatch) {
        val seats = DuelSeat.entries.toSet()
        require(validateClassicDuelSetup(match.setup) == ClassicDuelSetupValidation.Valid)
        require(match.roundNumber > 0)
        require(match.scores.keys == seats && match.round.scoresBeforeRound.keys == seats)
        require(match.usedPromptIds.isNotEmpty() && match.usedPromptIds.all { it.isNotBlank() })
        require(match.usedPromptIds.size <= match.roundNumber)
        require(match.round.prompt.id.isNotBlank() && match.round.prompt.id in match.usedPromptIds)
        require(match.round.prompt.categoryId in match.setup.selectedCategoryIds)
        require(match.nextCategoryId == null ||
            (match.phase == ClassicDuelPhase.Results && match.nextCategoryId.isNotBlank()))
        require(match.round.prompt.categoryName.isNotBlank() && match.round.prompt.secretWord.isNotBlank())
        require(match.currentStarter == match.round.starter)
        require(match.roundNumber == 1 && match.previousRoundRoles == null ||
            match.roundNumber > 1 && match.previousRoundRoles != null)
        require(match.previousRoundRoles?.isDoubleImpostor != true || !match.round.roles.isDoubleImpostor) {
            "Consecutive double-impostor rounds are forbidden"
        }

        val scoreFloor = -2L * (match.roundNumber - 1)
        val scoreCeiling = 5L * (match.roundNumber - 1)
        require(match.round.scoresBeforeRound.values.all { it.toLong() in scoreFloor..scoreCeiling })
        val finalized = match.phase == ClassicDuelPhase.Results || match.phase is ClassicDuelPhase.MatchFinished
        if (finalized) {
            require(match.result != null)
            require(match.scores == match.result.scoresAfterRound)
        } else {
            require(match.result == null)
            require(match.scores == match.round.scoresBeforeRound)
        }

        val queue = associationQueue(match.setup, match.round.starter)
        require(match.round.associations.size <= queue.size)
        match.round.associations.forEachIndexed { index, association ->
            require(association.player == queue[index])
            require(association.playerAssociationIndex == match.round.associations
                .take(index).count { it.player == association.player })
        }
        require(match.round.roleCardsCompleted.all { it in seats })
        require(match.round.votes.keys.all { it in seats })
        require(match.round.privateTurnCompletedBy.all { it in seats })
        val completedTurnOrder = DuelSeat.entries.filter { it in match.round.privateTurnCompletedBy }
        require(completedTurnOrder == DuelSeat.entries.take(completedTurnOrder.size))
        require(match.round.guesses.keys.all { match.round.roles[it] == DuelRole.IMPOSTOR })
        require(match.round.guesses.keys.all { it in match.round.privateTurnCompletedBy })
        require(match.round.privateTurnCompletedBy.all { it in match.round.votes })
        require(match.round.privateTurnCompletedBy.none { match.round.roles[it] == DuelRole.INNOCENT && it in match.round.guesses })
        require(match.round.privateTurnCompletedBy
            .filter { match.round.roles[it] == DuelRole.IMPOSTOR }
            .toSet() == match.round.guesses.keys)

        when (val phase = match.phase) {
            is ClassicDuelPhase.Handoff -> when (phase.purpose) {
                ClassicDuelHandoffPurpose.ROLE_CARD -> {
                    require(match.round.associations.isEmpty() && match.round.votes.isEmpty())
                    require(
                        phase.player == DuelSeat.FIRST && match.round.roleCardsCompleted.isEmpty() ||
                            phase.player == DuelSeat.SECOND && match.round.roleCardsCompleted == setOf(DuelSeat.FIRST),
                    )
                }

                ClassicDuelHandoffPurpose.PRIVATE_VOTE -> {
                    require(match.round.roleCardsCompleted == seats)
                    require(match.round.associations.size == queue.size)
                    require(match.round.votes.size < seats.size)
                    require(phase.player == seats.first { it !in match.round.votes })
                }

                ClassicDuelHandoffPurpose.PRIVATE_DECISION -> {
                    require(match.round.votes.keys == seats)
                    val next = seats.firstOrNull { it !in match.round.privateTurnCompletedBy }
                    require(phase.player == next || phase.player == completedTurnOrder.lastOrNull())
                }
            }

            is ClassicDuelPhase.PrivateRoleCard -> {
                require(match.round.associations.isEmpty() && match.round.votes.isEmpty())
                require(
                    phase.player == DuelSeat.FIRST && match.round.roleCardsCompleted.isEmpty() ||
                        phase.player == DuelSeat.SECOND && match.round.roleCardsCompleted == setOf(DuelSeat.FIRST),
                )
            }

            is ClassicDuelPhase.AssociationTurn -> {
                require(match.round.roleCardsCompleted == seats)
                require(match.round.votes.isEmpty())
                require(phase.index == match.round.associations.size && phase.index in queue.indices)
                require(phase.player == queue[phase.index])
            }

            is ClassicDuelPhase.PrivateVote -> {
                require(match.round.roleCardsCompleted == seats)
                require(match.round.associations.size == queue.size)
                require(match.round.votes.size < seats.size)
                require(phase.player == seats.first { it !in match.round.votes })
            }

            is ClassicDuelPhase.PrivateGuess, is ClassicDuelPhase.PrivatePass -> {
                val player = when (phase) {
                    is ClassicDuelPhase.PrivateGuess -> phase.player
                    is ClassicDuelPhase.PrivatePass -> phase.player
                    else -> error("Unreachable private phase")
                }
                require(match.round.votes.keys == seats)
                require(player == seats.first { it !in match.round.privateTurnCompletedBy })
                if (phase is ClassicDuelPhase.PrivateGuess) {
                    require(match.round.roles[player] == DuelRole.IMPOSTOR)
                } else {
                    require(match.round.roles[player] == DuelRole.INNOCENT)
                }
            }

            ClassicDuelPhase.ReadyToRevealResults -> {
                require(match.round.votes.keys == seats)
                require(match.round.privateTurnCompletedBy == seats)
                require(match.round.associations.size == queue.size)
            }

            ClassicDuelPhase.Adjudication -> {
                require(match.round.votes.keys == seats)
                require(match.round.privateTurnCompletedBy == seats)
                require(match.round.associations.size == queue.size)
            }

            ClassicDuelPhase.Results, is ClassicDuelPhase.MatchFinished -> {
                require(match.round.votes.keys == seats)
                require(match.round.privateTurnCompletedBy == seats)
                require(match.round.associations.size == queue.size)
            }
        }

        val hasAdjudication = match.phase == ClassicDuelPhase.Adjudication || finalized
        if (!hasAdjudication) {
            require(match.round.guessJudgments.isEmpty())
            require(match.round.associationChallenges.isEmpty())
            require(match.round.adjudicationConfirmedBy.isEmpty())
        } else {
            require(match.round.adjudicationConfirmedBy.all { it in seats })
            require(match.round.guessJudgments.keys.all { guesser ->
                val guess = match.round.guesses[guesser]
                guess != null &&
                    match.round.roles[guesser] == DuelRole.IMPOSTOR &&
                    normalizeAnswer(guess) != normalizeAnswer(match.round.prompt.secretWord)
            })
            require(match.round.guessJudgments.values.all { it.keys.all { judge -> judge in seats } })
            require(match.round.associationChallenges.map { it.challengedPlayer to it.associationIndex }.toSet().size ==
                match.round.associationChallenges.size)
            match.round.associationChallenges.forEach { challenge ->
                require(challenge.challenger != challenge.challengedPlayer)
                require(challenge.challenger == challenge.challengedPlayer.other())
                require(challenge.challenger in challenge.decisions)
                require(challenge.decisions.keys.all { it == challenge.challenger || it == challenge.challengedPlayer })
                require(match.round.roles[challenge.challengedPlayer] == DuelRole.INNOCENT)
                requireAssociationExists(match, challenge.challengedPlayer, challenge.associationIndex)
            }
        }

        when (match.phase) {
            ClassicDuelPhase.Results -> {
                require(match.round.adjudicationConfirmedBy == seats)
                require(match.round.associationChallenges.all { it.decisions.keys == seats })
                require(unresolvedGuessJudgments(match.round).isEmpty())
                require(match.result?.winner == null)
                require(match.result?.let { findWinner(it.scoresAfterRound, match.setup.targetScore) } == null)
            }

            is ClassicDuelPhase.MatchFinished -> {
                require(match.round.adjudicationConfirmedBy == seats)
                require(match.round.associationChallenges.all { it.decisions.keys == seats })
                require(unresolvedGuessJudgments(match.round).isEmpty())
                require(match.result?.winner == match.phase.winner)
                require(findWinner(match.scores, match.setup.targetScore) == match.phase.winner)
            }

            else -> Unit
        }
        match.result?.let { result ->
            require(result.roundNumber == match.roundNumber)
            require(result.prompt == match.round.prompt)
            require(result.roles == match.round.roles)
            require(result.votes == match.round.votes)
            require(result.guesses == match.round.guesses)
            require(result.associations == match.round.associations)
            require(result.scoreBreakdown.keys == seats && result.scoresAfterRound.keys == seats)
            val penalized = match.round.associationChallenges.asSequence()
                .filter { it.decisions.keys == seats && it.decisions.values.all { agreed -> agreed } }
                .map { it.challengedPlayer }
                .toSet()
            require(result.scoreBreakdown == seats.associateWith { scoreFor(match.round, it, it in penalized) })
            require(seats.all { result.scoresAfterRound.getValue(it) ==
                match.round.scoresBeforeRound.getValue(it) + result.scoreBreakdown.getValue(it).total })
            require(result.winner == findWinner(result.scoresAfterRound, match.setup.targetScore))
        }
    }

    private fun scoreFor(
        round: ClassicDuelRoundState,
        player: DuelSeat,
        hasMutualFalseAssociationPenalty: Boolean,
    ): ClassicDuelScoreBreakdown {
        val role = round.roles[player]
        val opponentRole = round.roles[player.other()]
        val voteIsCorrect = round.votes.getValue(player) == if (opponentRole == DuelRole.INNOCENT) {
            ClassicDuelVote.OPPONENT_KNOWS_WORD
        } else {
            ClassicDuelVote.OPPONENT_IS_IMPOSTOR
        }
        val recognitionPoints = if (voteIsCorrect) {
            if (role == DuelRole.INNOCENT) 3 else 1
        } else {
            0
        }
        val bluffPoints = if (
            role == DuelRole.IMPOSTOR &&
            round.votes.getValue(player.other()) == ClassicDuelVote.OPPONENT_KNOWS_WORD
        ) {
            2
        } else {
            0
        }
        val guessPoints = if (role == DuelRole.IMPOSTOR && guessIsCorrect(round, player)) {
            2
        } else {
            0
        }
        val penalty = if (role == DuelRole.INNOCENT && hasMutualFalseAssociationPenalty) -2 else 0
        return ClassicDuelScoreBreakdown(
            correctOpponentRole = recognitionPoints,
            successfulBluff = bluffPoints,
            correctWordGuess = guessPoints,
            mutualFalseAssociationPenalty = penalty,
        )
    }

    private fun findWinner(scores: Map<DuelSeat, Int>, targetScore: Int): DuelSeat? {
        val first = scores.getValue(DuelSeat.FIRST)
        val second = scores.getValue(DuelSeat.SECOND)
        return when {
            first >= targetScore && first > second -> DuelSeat.FIRST
            second >= targetScore && second > first -> DuelSeat.SECOND
            else -> null
        }
    }

    private fun initialScores(): Map<DuelSeat, Int> = DuelSeat.entries.associateWith { 0 }

    private fun requireAdjudication(match: ClassicDuelMatch) {
        check(match.phase == ClassicDuelPhase.Adjudication) { "The round is not in adjudication" }
    }

    private fun requireAssociationExists(match: ClassicDuelMatch, player: DuelSeat, index: Int) {
        require(index >= 0)
        check(match.round.associations.any {
            it.player == player && it.playerAssociationIndex == index
        }) { "No association exists for $player at index $index" }
    }

    private fun unresolvedGuessJudgments(round: ClassicDuelRoundState): Set<DuelSeat> =
        round.guesses.keys.filterTo(mutableSetOf()) { guesser ->
            val guess = round.guesses.getValue(guesser)
            if (guess == null || normalizeAnswer(guess) == normalizeAnswer(round.prompt.secretWord)) {
                false
            } else {
                val decisions = round.guessJudgments[guesser].orEmpty()
                !decisions.keys.containsAll(DuelSeat.entries) || decisions.values.distinct().size != 1
            }
        }

    private fun guessIsCorrect(round: ClassicDuelRoundState, player: DuelSeat): Boolean {
        val guess = round.guesses[player] ?: return false
        if (normalizeAnswer(guess) == normalizeAnswer(round.prompt.secretWord)) return true
        val decisions = round.guessJudgments[player].orEmpty()
        return decisions.keys.containsAll(DuelSeat.entries) &&
            decisions.values.all { it }
    }

    private fun normalizeAnswer(text: String): String =
        normalizeDuelUnicode(text.trim().lowercase().split(Regex("\\s+")).joinToString(" "))

}

internal expect fun normalizeDuelUnicode(text: String): String

private fun ClassicDuelMatch.copy(
    setup: ClassicDuelSetup = this.setup,
    scores: Map<DuelSeat, Int> = this.scores,
    roundNumber: Int = this.roundNumber,
    usedPromptIds: Set<String> = this.usedPromptIds,
    phase: ClassicDuelPhase = this.phase,
    currentStarter: DuelSeat = this.currentStarter,
    previousRoundRoles: ClassicDuelRoles? = this.previousRoundRoles,
    round: ClassicDuelRoundState = this.round,
    result: ClassicDuelRoundResult? = this.result,
    nextCategoryId: String? = this.nextCategoryId,
): ClassicDuelMatch = ClassicDuelMatch(
    setup = setup,
    scores = scores,
    roundNumber = roundNumber,
    usedPromptIds = usedPromptIds,
    phase = phase,
    currentStarter = currentStarter,
    previousRoundRoles = previousRoundRoles,
    round = round,
    result = result,
    nextCategoryId = nextCategoryId,
)
