# ADR-0015: Classic DUEL

## Status

Proposed.

## Context

Classic DUEL is a two-player, offline pass-and-play match. The existing group game requires at
least three players and reveals a fixed number of impostors, so it cannot represent DUEL's
independently hidden roles, secret votes, scoring and multiple rounds without changing group rules.

## Decision

- Implement DUEL rules and transitions in `shared:domain`, separate from the existing group game.
  Compose owns presentation and the current state-based navigation; existing catalog and
  entitlement services remain authoritative.
- The home screen selects CLASSIC or DUEL. DUEL names are edited directly on the home screen and
  the match starts there using three spoken associations per player. Players alternate without
  advancing each turn on the device, then proceed to voting together; the existing group setup
  and rules remain unchanged.
- Store one active DUEL snapshot locally using authenticated encryption and platform-protected
  keys. Do not persist secrets in navigation state, analytics, Firebase or logs. Restore an
  interrupted game behind a neutral handoff screen. Persist each transition before presenting it,
  reject stale transitions and surface storage failures without silently discarding the match.
- Use identical private handoffs for both players; each player votes and, if applicable, guesses
  during the same private turn. Never expose another player's role or answer before both turns
  have finished. The existing ice thaw interaction
  protects the role card. Backgrounding or opening a match dialog covers the screen until the
  player confirms readiness again. Resizing or rotating the window does not require confirmation;
  resizing the thaw card still ends an active reveal. Android handles orientation and screen-size
  configuration changes without recreating the activity so the current turn and drafts are retained.
- A visible exit control uses the same confirmation as system Back during a match; deleting a
  saved match is never implied by dismissing a storage error.
- Compare guesses after case, whitespace and Unicode NFC normalization. Platform Unicode
  primitives provide NFC; non-identical answers score zero, without a review screen. Players are
  trusted on spoken clues, so new rounds do not apply challenged-clue penalties. Legacy in-progress
  snapshots remain recoverable.
- A new match uses one trial game when its chosen category requires it; rounds do not consume
  additional games. Retrying a pending start must use the same match ID, including after a crash.
  A rematch has a new ID and is charged as a new match. Between rounds, players may select one
  category for the next round; the choice is stored with the encrypted match before it is applied.
  A match started on free categories cannot switch to a paid category without Premium. A match
  started with a trial retains that match's access, without consuming another trial. Legacy
  matches already using paid categories retain access for the current match.
- After finalizing a complete round, a player wins only with the chosen target score (1–30,
  default 11) and a lead, including after a tied round.
- Apply the requested 40/28/28/4 role lottery and suppress consecutive double-impostor rounds.
  This implies that after a double-impostor round an impostor can infer the opponent is innocent;
  that mathematical consequence cannot be avoided without changing the requested lottery.

## Consequences

Both platforms need protected storage adapters and device verification for lifecycle, confidentiality
and recovery. Shared tests must cover lottery boundaries, scoring, penalties, private handoffs,
recovery and the win threshold. Existing group-game navigation and category access must not regress.
