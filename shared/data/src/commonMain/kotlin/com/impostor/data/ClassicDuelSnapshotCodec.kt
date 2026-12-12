package com.impostor.data

import com.impostor.domain.ClassicDuelAssociation
import com.impostor.domain.ClassicDuelAssociationChallenge
import com.impostor.domain.ClassicDuelGame
import com.impostor.domain.AlwaysFreeCategoryIds
import com.impostor.domain.ClassicDuelHandoffPurpose
import com.impostor.domain.ClassicDuelPhase
import com.impostor.domain.ClassicDuelPlayer
import com.impostor.domain.ClassicDuelPrompt
import com.impostor.domain.ClassicDuelRoundResult
import com.impostor.domain.ClassicDuelRoundSnapshot
import com.impostor.domain.ClassicDuelRoles
import com.impostor.domain.ClassicDuelScoreBreakdown
import com.impostor.domain.ClassicDuelSetup
import com.impostor.domain.ClassicDuelSnapshotV1
import com.impostor.domain.ClassicDuelVote
import com.impostor.domain.DuelRole
import com.impostor.domain.DuelSeat
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * An encrypted-store payload wrapper. `trialPending` and `matchId` are part of the same
 * versioned atomic record as the match snapshot, allowing callers to recover trial accounting
 * idempotently after process death.
 */
data class PersistedClassicDuel(
    val matchId: String,
    val trialPending: Boolean,
    val snapshot: ClassicDuelSnapshotV1,
    val trialGranted: Boolean = trialPending,
) {
    override fun toString(): String =
        "PersistedClassicDuel(matchId=$matchId, trialPending=$trialPending, snapshot=<redacted>)"
}

/**
 * Encodes a valid domain snapshot as versioned JSON.
 *
 * This function has no logging or storage side effects. The returned JSON contains the secret
 * prompt and private actions; callers must encrypt it before persistence and never log it.
 */
fun encodeClassicDuelSnapshot(snapshot: ClassicDuelSnapshotV1): String {
    val canonical = ClassicDuelGame.exportSnapshot(ClassicDuelGame.restoreSnapshot(snapshot))
    return classicDuelJson.encodeToString(canonical.toDto())
}

/**
 * Decodes only supported, structurally valid snapshots. Malformed JSON, unknown versions,
 * unknown fields/enums and domain-inconsistent state all throw; no empty-state fallback occurs.
 */
fun decodeClassicDuelSnapshot(encoded: String): ClassicDuelSnapshotV1 {
    val root = parseVersionedObject(encoded)
    require(root.requiredVersion() == SNAPSHOT_VERSION) { "Unsupported Classic DUEL snapshot version" }
    val dto = classicDuelJson.decodeFromJsonElement<ClassicDuelSnapshotDto>(root)
    require(dto.version == SNAPSHOT_VERSION) { "Unsupported Classic DUEL snapshot version" }
    val decoded = dto.toDomain()
    return ClassicDuelGame.exportSnapshot(ClassicDuelGame.restoreSnapshot(decoded))
}

/** Encodes ID, pending trial decision and complete duel state in one payload. */
fun encodePersistedClassicDuel(persisted: PersistedClassicDuel): String {
    require(persisted.matchId.isNotBlank()) { "Classic DUEL match ID cannot be blank" }
    val canonical = ClassicDuelGame.exportSnapshot(
        ClassicDuelGame.restoreSnapshot(persisted.snapshot),
    )
    return classicDuelJson.encodeToString(
        PersistedClassicDuelDto(
            version = SNAPSHOT_VERSION,
            matchId = persisted.matchId,
            trialPending = persisted.trialPending,
            snapshot = canonical.toDto(),
            trialGranted = persisted.trialGranted,
        ),
    )
}

/** Decodes the persisted wrapper and validates both its ID and nested domain snapshot. */
fun decodePersistedClassicDuel(encoded: String): PersistedClassicDuel {
    val root = parseVersionedObject(encoded)
    require(root.requiredVersion() == SNAPSHOT_VERSION) { "Unsupported persisted DUEL version" }
    val dto = classicDuelJson.decodeFromJsonElement<PersistedClassicDuelDto>(root)
    require(dto.version == SNAPSHOT_VERSION) { "Unsupported persisted DUEL version" }
    require(dto.matchId.isNotBlank()) { "Classic DUEL match ID cannot be blank" }
    val snapshot = dto.snapshot.toDomain()
    val canonical = ClassicDuelGame.exportSnapshot(ClassicDuelGame.restoreSnapshot(snapshot))
    return PersistedClassicDuel(
        matchId = dto.matchId,
        trialPending = dto.trialPending,
        snapshot = canonical,
        trialGranted = dto.trialGranted ?: (dto.trialPending ||
            canonical.setup.selectedCategoryIds.any { it !in AlwaysFreeCategoryIds }),
    )
}

private const val SNAPSHOT_VERSION = 1

private val classicDuelJson = Json {
    encodeDefaults = true
    explicitNulls = true
}

private fun parseVersionedObject(encoded: String): JsonObject {
    val element = classicDuelJson.parseToJsonElement(encoded)
    return element as? JsonObject ?: throw SerializationException("Classic DUEL snapshot must be a JSON object")
}

private fun JsonObject.requiredVersion(): Int {
    val primitive = get("version")?.jsonPrimitive
        ?: throw SerializationException("Classic DUEL snapshot version is required")
    return primitive.intOrNull
        ?: throw SerializationException("Classic DUEL snapshot version must be an integer")
}

private enum class SeatDto { FIRST, SECOND }
private enum class RoleDto { INNOCENT, IMPOSTOR }
private enum class VoteDto { OPPONENT_KNOWS_WORD, OPPONENT_IS_IMPOSTOR }
private enum class HandoffPurposeDto { ROLE_CARD, PRIVATE_VOTE, PRIVATE_DECISION }
private enum class PhaseKindDto {
    HANDOFF,
    PRIVATE_ROLE_CARD,
    ASSOCIATION_TURN,
    PRIVATE_VOTE,
    PRIVATE_GUESS,
    PRIVATE_PASS,
    READY_TO_REVEAL_RESULTS,
    ADJUDICATION,
    RESULTS,
    MATCH_FINISHED,
}

@Serializable
private data class PersistedClassicDuelDto(
    val version: Int,
    val matchId: String,
    val trialPending: Boolean,
    val snapshot: ClassicDuelSnapshotDto,
    val trialGranted: Boolean? = null,
)

@Serializable
private data class ClassicDuelSnapshotDto(
    val version: Int,
    val setup: SetupDto,
    val scores: List<SeatIntDto>,
    val roundNumber: Int,
    val usedPromptIds: List<String>,
    val phase: PhaseDto,
    val currentStarter: SeatDto,
    val previousRoundRoles: RolesDto?,
    val round: RoundDto,
    val result: RoundResultDto?,
    val nextCategoryId: String? = null,
)

@Serializable
private data class SetupDto(
    val players: List<PlayerDto>,
    val selectedCategoryIds: List<String>,
    val associationsPerPlayer: Int,
    val targetScore: Int,
)

@Serializable
private data class PlayerDto(val id: String, val displayName: String)

@Serializable
private data class PromptDto(
    val id: String,
    val categoryId: String,
    val categoryName: String,
    val secretWord: String,
)

@Serializable
private data class RolesDto(val first: RoleDto, val second: RoleDto)

@Serializable
private data class PhaseDto(
    val kind: PhaseKindDto,
    val player: SeatDto? = null,
    val purpose: HandoffPurposeDto? = null,
    val index: Int? = null,
    val winner: SeatDto? = null,
)

@Serializable
private data class SeatIntDto(val seat: SeatDto, val value: Int)

@Serializable
private data class SeatBooleanDto(val seat: SeatDto, val value: Boolean)

@Serializable
private data class SeatVoteDto(val seat: SeatDto, val vote: VoteDto)

@Serializable
private data class SeatGuessDto(val seat: SeatDto, val guess: String?)

@Serializable
private data class AssociationDto(val player: SeatDto, val playerAssociationIndex: Int)

@Serializable
private data class AssociationChallengeDto(
    val challenger: SeatDto,
    val challengedPlayer: SeatDto,
    val associationIndex: Int,
    val decisions: List<SeatBooleanDto>,
)

@Serializable
private data class GuessJudgmentDto(val guesser: SeatDto, val decisions: List<SeatBooleanDto>)

@Serializable
private data class RoundDto(
    val prompt: PromptDto,
    val roles: RolesDto,
    val starter: SeatDto,
    val scoresBeforeRound: List<SeatIntDto>,
    val roleCardsCompleted: List<SeatDto>,
    val associations: List<AssociationDto>,
    val votes: List<SeatVoteDto>,
    val guesses: List<SeatGuessDto>,
    val privateTurnCompletedBy: List<SeatDto>,
    val guessJudgments: List<GuessJudgmentDto>,
    val associationChallenges: List<AssociationChallengeDto>,
    val adjudicationConfirmedBy: List<SeatDto>,
)

@Serializable
private data class ScoreBreakdownDto(
    val correctOpponentRole: Int,
    val successfulBluff: Int,
    val correctWordGuess: Int,
    val mutualFalseAssociationPenalty: Int,
)

@Serializable
private data class SeatBreakdownDto(val seat: SeatDto, val breakdown: ScoreBreakdownDto)

@Serializable
private data class RoundResultDto(
    val roundNumber: Int,
    val prompt: PromptDto,
    val roles: RolesDto,
    val votes: List<SeatVoteDto>,
    val guesses: List<SeatGuessDto>,
    val associations: List<AssociationDto>,
    val scoreBreakdown: List<SeatBreakdownDto>,
    val scoresAfterRound: List<SeatIntDto>,
    val winner: SeatDto?,
)

private fun ClassicDuelSnapshotV1.toDto() = ClassicDuelSnapshotDto(
    version = version,
    setup = SetupDto(
        players = setup.players.map { PlayerDto(it.id, it.displayName) },
        selectedCategoryIds = setup.selectedCategoryIds.sorted(),
        associationsPerPlayer = setup.associationsPerPlayer,
        targetScore = setup.targetScore,
    ),
    scores = scores.toSeatIntDtos(),
    roundNumber = roundNumber,
    usedPromptIds = usedPromptIds.sorted(),
    phase = phase.toDto(),
    currentStarter = currentStarter.toDto(),
    previousRoundRoles = previousRoundRoles?.toDto(),
    round = round.toDto(),
    result = result?.toDto(),
    nextCategoryId = nextCategoryId,
)

private fun ClassicDuelSnapshotDto.toDomain() = ClassicDuelSnapshotV1(
    version = version,
    setup = ClassicDuelSetup(
        players = setup.players.map { ClassicDuelPlayer(it.id, it.displayName) },
        selectedCategoryIds = setup.selectedCategoryIds.requireUniqueSet("selected category IDs"),
        associationsPerPlayer = setup.associationsPerPlayer,
        targetScore = setup.targetScore,
    ),
    scores = scores.uniqueMap("scores") { it.seat.toDomain() to it.value },
    roundNumber = roundNumber,
    usedPromptIds = usedPromptIds.requireUniqueSet("used prompt IDs"),
    phase = phase.toDomain(),
    currentStarter = currentStarter.toDomain(),
    previousRoundRoles = previousRoundRoles?.toDomain(),
    round = round.toDomain(),
    result = result?.toDomain(),
    nextCategoryId = nextCategoryId,
)

private fun ClassicDuelRoundSnapshot.toDto() = RoundDto(
    prompt = prompt.toDto(),
    roles = roles.toDto(),
    starter = starter.toDto(),
    scoresBeforeRound = scoresBeforeRound.toSeatIntDtos(),
    roleCardsCompleted = roleCardsCompleted.toSeats(),
    associations = associations.map { AssociationDto(it.player.toDto(), it.playerAssociationIndex) },
    votes = votes.toSeatVoteDtos(),
    guesses = guesses.toSeatGuessDtos(),
    privateTurnCompletedBy = privateTurnCompletedBy.toSeats(),
    guessJudgments = guessJudgments.toSortedEntries().map { (guesser, decisions) ->
        GuessJudgmentDto(guesser.toDto(), decisions.toSeatBooleanDtos())
    },
    associationChallenges = associationChallenges.map { it.toDto() },
    adjudicationConfirmedBy = adjudicationConfirmedBy.toSeats(),
)

private fun RoundDto.toDomain() = ClassicDuelRoundSnapshot(
    prompt = prompt.toDomain(),
    roles = roles.toDomain(),
    starter = starter.toDomain(),
    scoresBeforeRound = scoresBeforeRound.uniqueMap("round baseline scores") { it.seat.toDomain() to it.value },
    roleCardsCompleted = roleCardsCompleted.requireUniqueSet("completed role cards").map { it.toDomain() }.toSet(),
    associations = associations.map { ClassicDuelAssociation(it.player.toDomain(), it.playerAssociationIndex) },
    votes = votes.uniqueMap("votes") { it.seat.toDomain() to it.vote.toDomain() },
    guesses = guesses.uniqueMap("guesses") { it.seat.toDomain() to it.guess },
    privateTurnCompletedBy = privateTurnCompletedBy.requireUniqueSet("completed private turns")
        .map { it.toDomain() }.toSet(),
    guessJudgments = guessJudgments.uniqueMap("guess judgments") { judgment ->
        judgment.guesser.toDomain() to judgment.decisions.uniqueMap("guess decisions") {
            it.seat.toDomain() to it.value
        }
    },
    associationChallenges = associationChallenges.map { it.toDomain() },
    adjudicationConfirmedBy = adjudicationConfirmedBy.requireUniqueSet("adjudication confirmations")
        .map { it.toDomain() }.toSet(),
)

private fun RoundResultDto.toDomain() = ClassicDuelRoundResult(
    roundNumber = roundNumber,
    prompt = prompt.toDomain(),
    roles = roles.toDomain(),
    votes = votes.uniqueMap("result votes") { it.seat.toDomain() to it.vote.toDomain() },
    guesses = guesses.uniqueMap("result guesses") { it.seat.toDomain() to it.guess },
    associations = associations.map { ClassicDuelAssociation(it.player.toDomain(), it.playerAssociationIndex) },
    scoreBreakdown = scoreBreakdown.uniqueMap("score breakdown") {
        it.seat.toDomain() to it.breakdown.toDomain()
    },
    scoresAfterRound = scoresAfterRound.uniqueMap("final scores") { it.seat.toDomain() to it.value },
    winner = winner?.toDomain(),
)

private fun ClassicDuelRoundResult.toDto() = RoundResultDto(
    roundNumber = roundNumber,
    prompt = prompt.toDto(),
    roles = roles.toDto(),
    votes = votes.toSeatVoteDtos(),
    guesses = guesses.toSeatGuessDtos(),
    associations = associations.map { AssociationDto(it.player.toDto(), it.playerAssociationIndex) },
    scoreBreakdown = DuelSeat.entries.mapNotNull { seat ->
        scoreBreakdown[seat]?.let { SeatBreakdownDto(seat.toDto(), it.toDto()) }
    },
    scoresAfterRound = scoresAfterRound.toSeatIntDtos(),
    winner = winner?.toDto(),
)

private fun AssociationChallengeDto.toDomain() = ClassicDuelAssociationChallenge(
    challenger = challenger.toDomain(),
    challengedPlayer = challengedPlayer.toDomain(),
    associationIndex = associationIndex,
    decisions = decisions.uniqueMap("association challenge decisions") { it.seat.toDomain() to it.value },
)

private fun ClassicDuelAssociationChallenge.toDto() = AssociationChallengeDto(
    challenger = challenger.toDto(),
    challengedPlayer = challengedPlayer.toDto(),
    associationIndex = associationIndex,
    decisions = decisions.toSeatBooleanDtos(),
)

private fun ClassicDuelPrompt.toDto() = PromptDto(id, categoryId, categoryName, secretWord)
private fun PromptDto.toDomain() = ClassicDuelPrompt(id, categoryId, categoryName, secretWord)
private fun ClassicDuelRoles.toDto() = RolesDto(first.toDto(), second.toDto())
private fun RolesDto.toDomain() = ClassicDuelRoles(first.toDomain(), second.toDomain())

private fun ClassicDuelScoreBreakdown.toDto() = ScoreBreakdownDto(
    correctOpponentRole = correctOpponentRole,
    successfulBluff = successfulBluff,
    correctWordGuess = correctWordGuess,
    mutualFalseAssociationPenalty = mutualFalseAssociationPenalty,
)

private fun ScoreBreakdownDto.toDomain() = ClassicDuelScoreBreakdown(
    correctOpponentRole = correctOpponentRole,
    successfulBluff = successfulBluff,
    correctWordGuess = correctWordGuess,
    mutualFalseAssociationPenalty = mutualFalseAssociationPenalty,
)

private fun ClassicDuelPhase.toDto(): PhaseDto = when (this) {
    is ClassicDuelPhase.Handoff -> PhaseDto(
        kind = PhaseKindDto.HANDOFF,
        player = player.toDto(),
        purpose = purpose.toDto(),
    )

    is ClassicDuelPhase.PrivateRoleCard -> PhaseDto(PhaseKindDto.PRIVATE_ROLE_CARD, player = player.toDto())
    is ClassicDuelPhase.AssociationTurn ->
        PhaseDto(PhaseKindDto.ASSOCIATION_TURN, player = player.toDto(), index = index)

    is ClassicDuelPhase.PrivateVote -> PhaseDto(PhaseKindDto.PRIVATE_VOTE, player = player.toDto())
    is ClassicDuelPhase.PrivateGuess -> PhaseDto(PhaseKindDto.PRIVATE_GUESS, player = player.toDto())
    is ClassicDuelPhase.PrivatePass -> PhaseDto(PhaseKindDto.PRIVATE_PASS, player = player.toDto())
    ClassicDuelPhase.ReadyToRevealResults -> PhaseDto(PhaseKindDto.READY_TO_REVEAL_RESULTS)
    ClassicDuelPhase.Adjudication -> PhaseDto(PhaseKindDto.ADJUDICATION)
    ClassicDuelPhase.Results -> PhaseDto(PhaseKindDto.RESULTS)
    is ClassicDuelPhase.MatchFinished ->
        PhaseDto(PhaseKindDto.MATCH_FINISHED, winner = winner.toDto())
}

private fun PhaseDto.toDomain(): ClassicDuelPhase = when (kind) {
    PhaseKindDto.HANDOFF -> {
        require(player != null && purpose != null && index == null && winner == null)
        ClassicDuelPhase.Handoff(player.toDomain(), purpose.toDomain())
    }

    PhaseKindDto.PRIVATE_ROLE_CARD -> {
        require(player != null && purpose == null && index == null && winner == null)
        ClassicDuelPhase.PrivateRoleCard(player.toDomain())
    }

    PhaseKindDto.ASSOCIATION_TURN -> {
        require(player != null && purpose == null && index != null && winner == null)
        ClassicDuelPhase.AssociationTurn(index, player.toDomain())
    }

    PhaseKindDto.PRIVATE_VOTE -> {
        require(player != null && purpose == null && index == null && winner == null)
        ClassicDuelPhase.PrivateVote(player.toDomain())
    }

    PhaseKindDto.PRIVATE_GUESS -> {
        require(player != null && purpose == null && index == null && winner == null)
        ClassicDuelPhase.PrivateGuess(player.toDomain())
    }

    PhaseKindDto.PRIVATE_PASS -> {
        require(player != null && purpose == null && index == null && winner == null)
        ClassicDuelPhase.PrivatePass(player.toDomain())
    }

    PhaseKindDto.READY_TO_REVEAL_RESULTS -> {
        require(player == null && purpose == null && index == null && winner == null)
        ClassicDuelPhase.ReadyToRevealResults
    }

    PhaseKindDto.ADJUDICATION -> {
        require(player == null && purpose == null && index == null && winner == null)
        ClassicDuelPhase.Adjudication
    }

    PhaseKindDto.RESULTS -> {
        require(player == null && purpose == null && index == null && winner == null)
        ClassicDuelPhase.Results
    }

    PhaseKindDto.MATCH_FINISHED -> {
        require(player == null && purpose == null && index == null && winner != null)
        ClassicDuelPhase.MatchFinished(winner.toDomain())
    }
}

private fun Map<DuelSeat, Int>.toSeatIntDtos() = DuelSeat.entries.mapNotNull { seat ->
    get(seat)?.let { SeatIntDto(seat.toDto(), it) }
}

private fun Map<DuelSeat, Boolean>.toSeatBooleanDtos() = DuelSeat.entries.mapNotNull { seat ->
    get(seat)?.let { SeatBooleanDto(seat.toDto(), it) }
}

private fun Map<DuelSeat, ClassicDuelVote>.toSeatVoteDtos() = DuelSeat.entries.mapNotNull { seat ->
    get(seat)?.let { SeatVoteDto(seat.toDto(), it.toDto()) }
}

private fun Map<DuelSeat, String?>.toSeatGuessDtos() = DuelSeat.entries.mapNotNull { seat ->
    if (containsKey(seat)) SeatGuessDto(seat.toDto(), get(seat)) else null
}

private fun Set<DuelSeat>.toSeats() = DuelSeat.entries.filter { it in this }.map { it.toDto() }

private fun <T, K, V> List<T>.uniqueMap(label: String, entry: (T) -> Pair<K, V>): Map<K, V> {
    val pairs = map(entry)
    require(pairs.map { it.first }.toSet().size == pairs.size) { "Duplicate $label entries" }
    return pairs.toMap()
}

private fun <T> List<T>.requireUniqueSet(label: String): Set<T> {
    require(toSet().size == size) { "Duplicate $label" }
    return toSet()
}

private fun <T> Map<DuelSeat, T>.toSortedEntries(): List<Map.Entry<DuelSeat, T>> =
    DuelSeat.entries.mapNotNull { seat -> entries.firstOrNull { it.key == seat } }

private fun ClassicDuelHandoffPurpose.toDto(): HandoffPurposeDto = when (this) {
    ClassicDuelHandoffPurpose.ROLE_CARD -> HandoffPurposeDto.ROLE_CARD
    ClassicDuelHandoffPurpose.PRIVATE_VOTE -> HandoffPurposeDto.PRIVATE_VOTE
    ClassicDuelHandoffPurpose.PRIVATE_DECISION -> HandoffPurposeDto.PRIVATE_DECISION
}

private fun HandoffPurposeDto.toDomain(): ClassicDuelHandoffPurpose = when (this) {
    HandoffPurposeDto.ROLE_CARD -> ClassicDuelHandoffPurpose.ROLE_CARD
    HandoffPurposeDto.PRIVATE_VOTE -> ClassicDuelHandoffPurpose.PRIVATE_VOTE
    HandoffPurposeDto.PRIVATE_DECISION -> ClassicDuelHandoffPurpose.PRIVATE_DECISION
}

private fun DuelSeat.toDto(): SeatDto = when (this) {
    DuelSeat.FIRST -> SeatDto.FIRST
    DuelSeat.SECOND -> SeatDto.SECOND
}

private fun SeatDto.toDomain(): DuelSeat = when (this) {
    SeatDto.FIRST -> DuelSeat.FIRST
    SeatDto.SECOND -> DuelSeat.SECOND
}

private fun DuelRole.toDto(): RoleDto = when (this) {
    DuelRole.INNOCENT -> RoleDto.INNOCENT
    DuelRole.IMPOSTOR -> RoleDto.IMPOSTOR
}

private fun RoleDto.toDomain(): DuelRole = when (this) {
    RoleDto.INNOCENT -> DuelRole.INNOCENT
    RoleDto.IMPOSTOR -> DuelRole.IMPOSTOR
}

private fun ClassicDuelVote.toDto(): VoteDto = when (this) {
    ClassicDuelVote.OPPONENT_KNOWS_WORD -> VoteDto.OPPONENT_KNOWS_WORD
    ClassicDuelVote.OPPONENT_IS_IMPOSTOR -> VoteDto.OPPONENT_IS_IMPOSTOR
}

private fun VoteDto.toDomain(): ClassicDuelVote = when (this) {
    VoteDto.OPPONENT_KNOWS_WORD -> ClassicDuelVote.OPPONENT_KNOWS_WORD
    VoteDto.OPPONENT_IS_IMPOSTOR -> ClassicDuelVote.OPPONENT_IS_IMPOSTOR
}
