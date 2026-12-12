package com.impostor.app

import com.impostor.domain.Assignment
import com.impostor.domain.ClassicDuelSetupValidation
import com.impostor.domain.GameSession
import com.impostor.domain.Prompt
import com.impostor.domain.Role
import com.impostor.domain.validateClassicDuelSetup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AppStateSaveableTest {
    @Test
    fun `duel category access respects free categories premium and the current match trial`() {
        assertEquals(true, duelCategoryUnlocked("animals", premium = false, trialGranted = false))
        assertEquals(false, duelCategoryUnlocked("food", premium = false, trialGranted = false))
        assertEquals(true, duelCategoryUnlocked("food", premium = true, trialGranted = false))
        assertEquals(true, duelCategoryUnlocked("food", premium = false, trialGranted = true))
    }

    @Test
    fun `game session save state restores the same round and reveal index`() {
        val session = GameSession(
            sessionId = "session-1",
            prompt = Prompt("prompt-1", "places", "Wieliczka", "Sól"),
            assignments = listOf(
                Assignment("player-1", Role.AGENT),
                Assignment("player-2", Role.IMPOSTOR),
            ),
            starterPlayerId = "player-2",
            revealIndex = 1,
            hintsEnabled = true,
        )

        assertEquals(session, restoreGameSession(saveGameSession(session)))
    }

    @Test
    fun `invalid game session save state is rejected`() {
        val saved = saveGameSession(
            GameSession(
                sessionId = "session-1",
                prompt = Prompt("prompt-1", "places", "Wieliczka"),
                assignments = listOf(Assignment("player-1", Role.AGENT)),
                starterPlayerId = "player-1",
            ),
        ).toMutableList()
        saved[6] = "1"

        assertNull(restoreGameSession(saved))
    }

    @Test
    fun `should restore active routes with the same game session`() {
        val session = GameSession(
            sessionId = "session-2",
            prompt = Prompt("prompt-2", "animals", "Otter", "River"),
            assignments = listOf(Assignment("p1", Role.AGENT), Assignment("p2", Role.IMPOSTOR)),
            starterPlayerId = "p2",
            revealIndex = 1,
            hintsEnabled = true,
        )
        val routes = listOf(Route.Reveal(session), Route.GameStart(session))

        routes.forEach { assertEquals(it, restoreRoute(saveRoute(it))) }
        assertNull(restoreRoute(listOf("reveal", "invalid")))
    }

    @Test
    fun `route back stack restores routes including game sessions`() {
        val session = GameSession(
            sessionId = "session-3",
            prompt = Prompt("prompt-3", "animals", "Otter", "River"),
            assignments = listOf(Assignment("p1", Role.AGENT), Assignment("p2", Role.IMPOSTOR)),
            starterPlayerId = "p2",
            revealIndex = 1,
        )
        val routes = listOf(Route.Home, Route.Categories, Route.Reveal(session))

        assertEquals(routes, restoreRouteStack(saveRouteStack(routes)))
        assertEquals(emptyList(), restoreRouteStack(saveRouteStack(emptyList())))
        assertNull(restoreRouteStack(listOf("1", "2", "home")))
    }

    @Test
    fun `duel routes save only the neutral home route`() {
        listOf(Route.Duel).forEach { route ->
            assertEquals(listOf("home"), saveRoute(route))
            assertEquals(Route.Home, restoreRoute(saveRoute(route)))
        }
    }

    @Test
    fun `duel names are capitalized without losing spaces while typing and normalized on start`() {
        assertEquals("Łukasz ", formatDuelNameInput("  łukasz "))
        assertEquals("Anna maria", formatDuelNameInput("anna maria"))
        val setup = createClassicDuelSetup("  łukasz ", " anna maria  ", setOf("animals"), 3)
        assertEquals(listOf("Łukasz", "Anna maria"), setup.players.map { it.displayName })
        assertEquals(ClassicDuelSetupValidation.Valid, validateClassicDuelSetup(setup))
        assertEquals(11, setup.targetScore)
        assertEquals(25, createClassicDuelSetup("Ala", "Olek", setOf("animals"), 3, 25).targetScore)
    }

    @Test
    fun `blank duel names use localized player defaults at start`() {
        val setup = createClassicDuelSetup(
            duelPlayerName("", "Gracz 1"),
            duelPlayerName("  ", "Gracz 2"),
            setOf("animals"),
            3,
        )
        assertEquals(listOf("Gracz 1", "Gracz 2"), setup.players.map { it.displayName })
        assertEquals(ClassicDuelSetupValidation.Valid, validateClassicDuelSetup(setup))
        assertEquals("ania ", duelPlayerName("ania ", "Gracz 1"))
    }

    @Test
    fun `duel setup uses domain comparison for unicode duplicate names`() {
        val setup = createClassicDuelSetup("İ", "i\u0307", setOf("animals"), 3)
        assertEquals(
            ClassicDuelSetupValidation.Invalid(ClassicDuelSetupValidation.Reason.DUPLICATE_PLAYER_NAMES),
            validateClassicDuelSetup(setup),
        )
    }

    @Test
    fun `duel dialogs show storage errors and missing prompts independently with priority`() {
        assertEquals(DuelDialog.STORAGE_ERROR, currentDuelDialog(true, false, false, false))
        assertEquals(DuelDialog.NO_PROMPTS, currentDuelDialog(false, true, false, true))
        assertEquals(DuelDialog.EXIT, currentDuelDialog(false, false, true, true))
        assertEquals(DuelDialog.STORAGE_ERROR, currentDuelDialog(true, true, true, true))
        assertEquals(DuelDialog.NO_PROMPTS, currentDuelDialog(false, true, true, true))
        assertNull(currentDuelDialog(false, true, true, false))
    }
}
