# ADR-0016: Market-specific celebrity categories

## Status

Accepted.

## Context

The offline catalog contained Polish actors and influencers in every language. A translation of a
category's label does not make its people familiar to players in another market. A language can
also be shared by multiple countries, so this is a content choice, not a claim about a player's
country.

## Options

1. Infer the user's location from GPS or IP. Rejected: neither is needed for an offline game, and
   location does not necessarily reflect the players' preferred cultural context.
2. Use a market-specific catalog and ask the player to choose a country. Rejected for now because
   the requested behavior is determined by the app language.
3. Use one fixed content market per supported app language. Chosen.

## Decision

- Bundle actor and influencer categories for each supported app language, independent of any
  network or Firebase connection. Map Polish to Poland, Greek to Greece, Ukrainian to Ukraine,
  Italian to Italy, Romanian to Romania, Spanish to Spain, Portuguese to Portugal, English to the
  USA, Arabic to Egypt, French to France, German to Germany, and Turkish to Turkey. Unsupported
  languages fall back to English and the USA.
- Do not infer a player's location, distinguish regional variants of a language, or offer a
  separate market selector. Names and clues for a category need only its own app language.
- Give each market-specific category and prompt its own stable ID. Do not repurpose the existing
  Polish category IDs for different people. Migrate an existing selection to the equivalent
  category when changing markets; do not disturb an active game.
- Preserve the existing category access rules, visual treatment, analytics and offline-first
  behavior. Remote additions and cached snapshots must not leak celebrity prompts between
  markets; legacy Polish additions must remain compatible.
- New markets require reviewed, localized labels, prompts and hints before they are exposed. A
  missing market must never present Polish people as if they were local celebrities.

```mermaid
flowchart LR
    Language[App language] --> Market[Fixed language-to-market mapping]
    Market --> Bundle[Bundled local celebrity categories]
    Bundle --> Catalog[Offline-first catalog]
    Remote[Optional eligible remote additions] --> Catalog
    Catalog --> Game[Game setup and immutable active round]
```

## Consequences

- Each supported market needs ongoing content curation and translation; names and hints are not
  interchangeable translations of a single Polish list. The initial non-Polish lists and
  localized spellings still need independent editorial review before release.
- Selection migration, entitlement rules, analytics, catalog refresh and offline startup require
  regression coverage. A market change must not mutate a round already in progress.
- Expanding into another country is a separate content release, not evidence that language alone
  determines country.
