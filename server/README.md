# ONLINE · polski pilotaż

Domyślnie kompilacja nie łączy się z serwerem ONLINE. W polskiej wersji Debug otwórz ONLINE i wybierz kategorię. Trening korzysta z lokalnych reguł i gotowych wypowiedzi. Sprawdza przebieg gry, ale nie jakość języka ani dedukcji modelu. Po błędzie sieci gra z serwerem nie przełączy się na trening. W Release bez adresu serwera trzeci tryb jest ukryty.

## Sprawdzenie bez usług zewnętrznych

Z katalogu projektu przy pobranych wcześniej zależnościach uruchom:

```sh
./gradlew --offline :server:jvmTest :server:bundleServer :shared:domain:jvmTest :shared:data:jvmTest :composeApp:test :composeApp:assembleDebug :composeApp:linkDebugFrameworkIosSimulatorArm64
```

Wynik serwera trafia do server/build/service. Dockerfile przyjmuje kontekst server po zbudowaniu pakietu. Do uruchomienia poza kontenerem na skonfigurowanym środowisku Google z tożsamością usługi służy JRE 21 i polecenie:

```sh
java -cp 'server/build/service/*' com.impostor.server.MainKt
```

Serwer wymaga metadanych środowiska Google do dostępu do Firestore. Sam proces lokalny bez tego środowiska nie obsłuży sesji. Testy używają pamięci, kontrolowanego zegara i FakeAiBotService.

## Konfiguracja przed włączeniem

1. Po zgodzie na usługi przygotować odseparowane środowisko testowe. Ustawić GOOGLE_CLOUD_PROJECT, PROJECT_NUMBER i APP_IDS (identyfikatory aplikacji Firebase rozdzielone przecinkiem bez spacji), DAILY_MAX_STARTS (dodatni limit globalny w UTC), opcjonalnie PORT (domyślnie 8080). OPENAI_API_KEY wstrzyknąć wyłącznie do procesu serwera z magazynu sekretów. Sprawdzić dostęp do modelu gpt-6-luna i zgodność schematu odpowiedzi na małej zatwierdzonej próbie.
2. Włączyć logowanie anonimowe oraz App Check z Play Integrity i App Attest. Zweryfikować podpisy, uprawnienie App Attest w profilu iOS i odrzucanie niezaufanych urządzeń. Firestore w bazie domyślnej ma być dostępny wyłącznie dla serwera. Zablokować bezpośredni dostęp klientów do onlineUsers, onlineSessions, onlinePurchases, onlineBudget oraz onlineRanks wraz z podkolekcjami, także przez ogólne reguły. Na onlineSessions ustawić TTL pola purgeAfter. Usuwanie TTL jest asynchroniczne. Liczniki konta pozostają po usunięciu sesji.
3. Dla Google Play ustawić PLAY_VERIFIER_EMAIL i ograniczone uprawnienie do uzyskania tokenu konta z dostępem do statusu zakupów. Dla Apple przygotować APPLE_KEY_ID, APPLE_ISSUER_ID, APPLE_PRIVATE_KEY_DER_BASE64 i APPLE_ROOT_DER_BASE64. Klucz prywatny PKCS#8 przechowywać w magazynie sekretów. Zweryfikować zaufany certyfikat główny. Aktualny weryfikator Apple używa produkcyjnego serwera sklepu. Przed testami Sandbox dodać osobną konfigurację środowiska testowego. Sprawdzić odnowienie, zwrot, wygaśnięcie oraz przywrócenie subskrypcji na innym urządzeniu. Zakup jest przypisany do jednego UID, więc po utracie konta anonimowego potrzebna będzie obsługa odzyskania.
4. Adres publiczny HTTPS z końcówką /v1/game przekazać przez właściwość Gradle onlineEndpoint przy budowaniu obu aplikacji. Przykład składni to `-PonlineEndpoint=https://example.invalid/v1/game`. Przy budowaniu z Xcode właściwość musi być widoczna dla procesu Gradle generującego framework. Odświeżyć projekt iOS przez XcodeGen z iosApp/project.yml. Nie przekazywać kluczy w aplikacji ani w adresie.
5. Przed publikacją przetestować urządzenia fizyczne, pełne wznowienie sesji, wyścigi zapisów, odrzucenie fałszywych zakupów, czas i koszt gry. Wyłączyć logowanie treści, nagłówków autoryzacji i dowodów zakupu. Ustalić retencję liczników, procedurę usuwania danych, informację o przetwarzaniu czatu i moderację. Filtr wzorców w Session nie zapewnia pełnej moderacji. Przed szerszym dostępem ograniczyć ruch na wejściu, także dla nowych anonimowych kont, ustawić alerty i limit instancji. Awaryjnie zatrzymać ruch do usługi. Kolejną wersję klienta zbudować bez adresu.

## Rozliczenie i ograniczenia

- Trzy gry na darmowy UID. Premium do 10 dziennie i 60 miesięcznie według UTC. Osobna pula ONLINE. Bez premium działają zwierzęta, miejsca i sport. Po potwierdzeniu zakupu dochodzą jedzenie i zawody. Lokalny okres próbny pozostałych trybów nie jest dowodem zakupu.
- Globalny limit rezerwowany na starcie, próba użytkownika po odkryciu roli i potwierdzeniu gotowości. Awaria modelu kończąca grę zwraca próbę, ręczne wyjście jej nie zwraca. Maksymalnie 17 wywołań modelu na grę. Limit startów nie ogranicza kosztu wszystkich żądań HTTP i Firestore.
- Klient wywołuje kolejne kroki gry. W tle nie działa niezależny zegar serwera wykonujący ruchy botów. Po powrocie serwer sprawdza termin. Zbyt długa przerwa może zakończyć sesję. Nick trafia do rankingu po ukończeniu partii. Do modelu trafiają aliasy i treść wiadomości. W testach używać fikcyjnych danych.

## Dyskusja i ostatnia szansa

W głównej dyskusji każda z dwóch postaci ma do dwóch krótkich wypowiedzi, w dogrywce po jednej. Wzmianka o przeciwniku daje mu pierwszeństwo, o ile ma jeszcze wypowiedź. Po wiadomości użytkownika następna odpowiedź może ruszyć już po 1,5 s. Zakończenie okna czasowego lub opóźnienie może zmniejszyć liczbę odpowiedzi.

Każdy ruch to niezależne żądanie bez identyfikatora wcześniejszej odpowiedzi. Przy zgadywaniu bot otrzymuje kategorię, publiczne skojarzenia, końcówkę dyskusji i własny styl. Pole karty impostora jest pomijane. Serwer sprawdza treść żądania przed wysłaniem. Test zmiany hasła przy tej samej historii wymaga identycznego żądania do modelu. Test HTTP uruchamia lokalny serwer z testową tożsamością, pamięcią i atrapą modelu. Nie sprawdza Google ani jakości generacji.

## Usunięcie konta gościa

Przed wydaniem włącz regułę TTL dla pola `purgeAfter` w grupie kolekcji `onlineUsers`. Zweryfikuj na koncie testowym w izolowanym środowisku możliwość listowania okresów rankingu oraz zapytania po polu `owner` w `onlinePurchases`. Wdróż serwer przed klientem. Nie uruchamiaj starszych procesów zapisujących dane równolegle z nową wersją.

Uwierzytelniony POST na `/v1/game` z treścią `{"op":"DELETE_ACCOUNT"}` dotyczy tylko właściciela tokenu z poprawnym App Check. Jeden zapis atomowy usuwa sesję, wszystkie pozycje gracza w rankingach i przypisania zakupów. Zamiast liczników pod skrótem UID pozostaje tylko termin usunięcia za 24 godziny, aby spóźnione żądania nie odtworzyły danych. Firestore realizuje TTL asynchronicznie. Dopiero po `{"deleted":true}` klient usuwa anonimowe konto z Firebase Authentication. Po błędzie ponów z tą samą tożsamością. Usunięcie nie anuluje subskrypcji sklepowej.
