# Impostor

Mobilna gra towarzyska typu pass-and-play z ukrytymi rolami. Jeden telefon krąży między graczami: agenci poznają tajne hasło, a impostor próbuje je odgadnąć, nie zdradzając swojej roli.

Strona wsparcia i polityka prywatności: [jordanrafalm.github.io/impostor](https://jordanrafalm.github.io/impostor/).

## Rozgrywka

### CLASSIC — co najmniej trzy osoby

1. Dodaj co najmniej trzech graczy.
2. Wybierz jedną lub więcej kategorii oraz liczbę impostorów.
3. Każda osoba odsłania swoją rolę, a następnie oddaje telefon kolejnej osobie.
4. Agenci widzą wspólne hasło. Impostor otrzymuje tylko oznaczenie roli lub opcjonalną wskazówkę.
5. Po ujawnieniu wszystkich ról aplikacja wskazuje osobę rozpoczynającą dyskusję.
6. Gracze zadają pytania, próbują odnaleźć impostora, a impostor stara się rozpoznać hasło.

### DUEL — dwie osoby

Gracze kolejno poznają swoje role, podają skojarzenia, głosują i zdobywają punkty. Impostor może spróbować odgadnąć hasło. Mecz trwa do osiągnięcia wybranego wyniku. Szczegóły zasad: [ADR-0015](docs/adr/ADR-0015-classic-duel.md).

Gra działa lokalnie i nie wymaga konta ani połączenia z siecią do podstawowej rozgrywki. Kategorie Zwierzęta, Miejsca i Sport pozostają darmowe; pozostałe można wypróbować w pięciu darmowych grach lub odblokować subskrypcją Premium.

## Najważniejsze funkcje

- Tryb CLASSIC dla co najmniej trzech osób i DUEL dla dwóch osób.
- Losowanie hasła, ról i osoby rozpoczynającej.
- Wybór wielu kategorii oraz liczby impostorów.
- Prywatne odsłanianie roli przez przytrzymanie ekranu lub dostępny przycisk.
- Lokalne zapamiętywanie nazw graczy i ostatnio wybranych kategorii.
- Przypomnienie o grze oraz opcjonalny dźwięk i haptyka.
- Miesięczna lub roczna subskrypcja Premium z przywracaniem zakupów.
- Android i iOS ze współdzielonym UI i logiką Kotlin Multiplatform.

## Architektura

Projekt to greenfieldowa aplikacja Kotlin Multiplatform (KMP) z w pełni współdzielonym UI w Compose Multiplatform. Kod podzielony jest na trzy moduły Gradle o jednokierunkowej zależności: `composeApp -> shared:domain` oraz `shared:data -> shared:domain`. Moduł domenowy nie zależy od żadnej infrastruktury (brak Firebase, brak Compose, brak API platformowych) — to czysty Kotlin, w pełni testowalny bez emulatora czy symulatora.

```mermaid
flowchart LR
    UI[composeApp<br/>Compose Multiplatform UI] --> Domain[shared:domain<br/>czyste reguły gry]
    Data[shared:data<br/>repozytoria] --> Domain
    UI --> Platform[Adaptery Android / iOS<br/>preferencje, haptyka, powiadomienia]
    Data --> Seed[Katalogi języków i rynków<br/>offline]
    Data -. opcjonalnie .-> Firebase[Firebase<br/>Firestore / Analytics]
    Data -. opcjonalnie .-> Store[Google Play Billing /<br/>StoreKit 2]
```

### Moduły

**`shared:domain`** — niezależne od platformy reguły CLASSIC i DUEL, odsłanianie ról, limit darmowych gier oraz uprawnienia Premium.

**`shared:data`** — repozytoria katalogów, stanu gry i subskrypcji; adaptery Firestore, Analytics, Google Play Billing i StoreKit.

**`composeApp`** — współdzielone ekrany Compose, nawigacja i adaptery platformowe. Ekrany są podzielone m.in. na `HomeScreen.kt`, `SetupScreens.kt` i `PremiumSubscriptionScreen.kt`.

**`iosApp`** — host SwiftUI oraz mosty do StoreKit i usług iOS.

### Przepływ danych w rozgrywce

1. `App.kt` pobiera wybrane kategorie i liczbę graczy/impostorów z `CategoryPreferences` / `PlayerPreferences`.
2. `shared:domain` losuje hasło z katalogu (`SeedCatalogRepository` z `shared:data`), przydziela role i kolejność ujawniania.
3. Każdy gracz przytrzymuje ekran (`CryoReducer`) — `Prompt.revealText(role, hintsEnabled)` pokazuje agentom hasło, a impostorowi podpowiedź (jeśli włączona) lub samo oznaczenie roli, nigdy alias/identyczny tekst hasła.
4. Po odsłonięciu wszystkich ról aplikacja wskazuje osobę rozpoczynającą dyskusję.

### Dane gry

Aplikacja obsługuje języki: polski, angielski, ukraiński, arabski, grecki, hiszpański, włoski, portugalski, rumuński, francuski, niemiecki i turecki. Język wybiera także lokalne kategorie aktorów i influencerów, bez dostępu do lokalizacji. Osadzone katalogi działają offline; opcjonalne dodatki z Firestore korzystają z lokalnej pamięci podręcznej i odświeżania w tle. Zob. [ADR-0016](docs/adr/ADR-0016-market-specific-celebrity-categories.md) i [docs/firebase.md](docs/firebase.md).

Tłumaczenia haseł francuskich, niemieckich i tureckich są wstępnymi tłumaczeniami maszynowymi i wymagają weryfikacji przed wydaniem. Listy znanych osób również wymagają sprawdzenia redakcyjnego.

### Firebase i płatności (opcjonalne)

Firebase jest przeznaczony wyłącznie do opcjonalnej dystrybucji treści i telemetrii — nigdy do rozgrywki offline ani logiki uprawnień. Zob. [ADR-0006](docs/adr/ADR-0006-firebase-prompt-catalog-sync.md). Jedynym źródłem prawdy dla subskrypcji premium jest zweryfikowana transakcja sklepu (Google Play Billing / StoreKit 2); lokalny cache sam nie odblokowuje kategorii. Zasady uprawnień opisuje [ADR-0003](docs/adr/ADR-0003-store-subscription-entitlements.md).

Więcej szczegółów architektonicznych, w tym decyzje projektowe, znajduje się w [docs/adr](docs/adr) oraz [docs/architecture.md](docs/architecture.md).

## Wymagania

- JDK zgodne z Android Gradle Plugin 8.10.
- Android SDK z API 36 dla Androida.
- Xcode 16+ dla iOS.
- XcodeGen dla wygenerowania hosta iOS z `iosApp/project.yml`.

## Szybki start: Android

```bash
./gradlew :shared:domain:jvmTest :shared:data:jvmTest
./gradlew :composeApp:assembleDebug
```

Plugin Google Services jest stosowany tylko wtedy, gdy istnieje `composeApp/google-services.json`. Na iOS Firebase jest inicjalizowany, gdy w pakiecie znajduje się `GoogleService-Info.plist`. Uruchomienie na urządzeniu bez konfiguracji Firebase nadal wymaga weryfikacji; zob. [ADR-0002](docs/adr/ADR-0002-optional-firebase-integration.md).

## Szybki start: iOS

```bash
./gradlew :composeApp:assembleComposeAppDebugXCFramework
cd iosApp
xcodegen generate
open Impostor.xcodeproj
```

Wybierz symulator lub urządzenie w Xcode i uruchom schemat `Impostor`. Projekt jest generowany z `iosApp/project.yml`: po zmianie tego pliku ponownie uruchom `xcodegen generate`. Jeśli XCFramework nie istnieje lub zmienił się kod Kotlin, ponów zadanie Gradle przed buildem w Xcode.

## Firebase i płatności

Podstawowa rozgrywka oraz katalog haseł działają offline. Firebase jest opcjonalny i służy do funkcji zdalnych oraz telemetrii. Produkcyjne pliki `google-services.json` i `GoogleService-Info.plist` nie są częścią repozytorium. Instrukcja lokalnej konfiguracji znajduje się w [docs/firebase-setup.md](docs/firebase-setup.md).

Subskrypcje używają identyfikatorów `com.impostor.app.premium.monthly` i `com.impostor.app.premium.yearly`. Zakupy wymagają konfiguracji produktów w Google Play Console lub App Store Connect oraz odpowiedniego konta testowego.

## Testy

```bash
./gradlew :shared:domain:jvmTest :shared:data:jvmTest
./gradlew :composeApp:assembleDebug
./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64
```

Testy domenowe obejmują walidację ustawień, przydzielanie ról, katalog haseł, trial, subskrypcje i reduktor lodowego odsłaniania.

## Prywatność

Gra nie wymaga konta. Nazwy graczy i ustawienia są przechowywane lokalnie na urządzeniu. Nie dodawaj do repozytorium plików Firebase, kluczy, identyfikatorów transakcji ani danych ze środowiska produkcyjnego.

## Licencja

Nie dodano jeszcze licencji. Przed publicznym udostępnieniem wybierz licencję odpowiadającą sposobowi wykorzystania projektu.
