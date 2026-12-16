# Classic DUEL — proposed architecture

- Proposed only; no Classic DUEL production implementation is implied. See `docs/adr/ADR-0015-classic-duel-state-and-recovery.md` and `plans/impostor-duel-classic.md`.
- Separate pure two-player domain reducer and scoring from the group game's three-player `GameSession` validation. Preserve the specified 40/28/28/4 lottery and conditional 40/96, 28/96, 28/96, 0 after II.
- Single authoritative versioned match snapshot; proposed encrypted platform-local recovery, always covered on restore. Do not copy secret state into route history, saved UI state, logs, analytics or Firebase. Both players get uniform private voting and guessing handoffs.
- Reuse current offline catalog and verified store/trial gates. Pending decision for release: accept the plan's one-trial-per-match and two-party semantic-answer adjudication interpretations.
- In the actual `App.kt` examined for this plan, `RevealScreen` uses `Animatable`/pointer input rather than `CryoReducer`, and no explicit accessible show/hide control was found; do not assume older memories/ADR claims establish runtime accessibility.
- The II-repeat prohibition makes an impostor certain the opponent is innocent immediately after an II round; document this inherent conflict rather than silently changing the lottery.
