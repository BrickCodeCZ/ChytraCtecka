# Chytrá čtečka textu — předávací dokument

Android appka (Kotlin) pro předčítání textu nahlas. Tenhle soubor je
shrnutí stavu k **verzi 2.70** (1. 11. 2026) pro pokračování práce
v nové relaci.

---

## 1. Základní údaje

| | |
|---|---|
| Repozitář | `github.com/marceldohnalcz/ChytraCtecka` (větev `main`) |
| Balíček | `io.github.marciano.smartreader` |
| Verze | `versionCode = 89`, `versionName = "2.70"` |
| compileSdk / targetSdk / minSdk | 34 / 34 / 26 |
| Jazyk | Kotlin, ViewBinding, bez Compose |
| Jazykové verze | 9 (cs, en, de, es, fr, it, pl, pt, ru) + `values-night` |
| Distribuce | GitHub Releases, ruční instalace APK (ne Google Play) |

**Stálý odkaz ke stažení** (vždy ukazuje na poslední build):
`https://github.com/marceldohnalcz/ChytraCtecka/releases/download/latest-build/ChytraCteckaTextu.apk`

---

## 2. Jak se vydává nová verze

Appka se **nestaví lokálně** — není tu Android SDK. Staví ji GitHub
Actions při každém pushi do `main`. Postup, který se osvědčil a drží se
beze změny:

1. Udělat změnu v kódu
2. Zkontrolovat vyváženost závorek ve všech `.kt` a platnost všech `.xml`
   (build trvá ~3 minuty, překlep se nevyplatí)
3. Zvednout `versionCode` **i** `versionName` v `app/build.gradle.kts`
4. Přidat sekci `## Nové v této verzi (X.YZ)` **nad** předchozí sekci
   v `README.md` — popsat česky a lidsky, i s příčinou chyby
5. Commit + push do `main`
6. Hlídat build přes API, dokud nedoběhne
7. Teprve pak napsat Marcelovi, že je hotovo, **a přiložit ten stálý
   odkaz výše** (ne odkaz do záložky Actions — tam je to v zipu)

Kontrola stavu buildu:
```bash
curl -sS "https://api.github.com/repos/marceldohnalcz/ChytraCtecka/actions/runs?per_page=1"
```

**Diagnostika chyb buildu**: logy z Actions nejdou z prostředí stáhnout
(Azure blob je mimo povolené adresy). Workflow proto při neúspěchu sám
commitne posledních 300 řádků výstupu do `last_build_error.txt` v kořeni
repozitáře. Po neúspěšném buildu stačí `git pull` a přečíst ten soubor.

**Verzování**: dvě desetinná místa, prosté postupné číslování
(2.69 → 2.70 → 2.71). Celé číslo (2.x → 3.0) jen po výslovné dohodě.

**Nikdy nevydávat novou verzi bez výslovného pokynu.**

---

## 3. Architektura

4 083 řádků Kotlinu v 16 souborech:

| Soubor | Řádků | Co dělá |
|---|---:|---|
| `MainActivity.kt` | 1655 | Celé UI, dialogy, zásuvné menu, zvýrazňování |
| `TextPreprocessor.kt` | 489 | Čištění textu před předáním do TTS |
| `ReadingService.kt` | 400 | Služba na popředí, MediaSession, zvukový fokus |
| `TtsManager.kt` | 382 | Obal nad Android TTS, dělení na věty |
| `BackupManager.kt` | 262 | Záloha/obnova všech dat do `.json` |
| `InteractiveScrollThumbView.kt` | 150 | Vlastní posuvník textu |
| `ReadingHistoryStore` / `TextLibraryStore` / `TrackedProfilesStore` / `AppSettings` | 84–118 | Čtyři oddělená úložiště na `SharedPreferences` |
| `WebArticleExtractor.kt` | 83 | Vytažení textu článku z odkazu (jsoup) |
| `ImageTextRecognizer.kt` | 70 | OCR z fotky (ML Kit) |
| 3× `*Adapter.kt` | 52–54 | Seznamy v dialozích |

### Mechanismy, které je dobré znát předem

**Mapování pozic.** Appka **nikdy nepřepisuje text, který uživatel vidí.**
`TextPreprocessor.clean()` vrací `CleanResult(text, originalPositions)`,
kde `originalPositions` má stejnou délku jako vyčištěný text a pro každý
znak drží index v původním textu. Zvýrazňování čte tuhle mapu. Když se
mapa ztratí (otočení obrazovky, návrat po hovoru), `restorePositionMapIfReadingContinues()`
ji dopočítá z pozice, na které čtení stojí.

**Počítadlo generací.** `TtsManager.generation` se zvyšuje při pauze
a restartu. Hlášení z TTS, která dorazí se starým číslem, se zahodí.
Bez toho se po změně rychlosti zvýrazňování rozjelo napřed.

**Řazení promluv po jedné.** Věty se do TTS neposílají dopředu do fronty —
další se zadá až v `onDone` té předchozí. Díky tomu sedí zvýrazňování
a jde kdykoli plynule navázat jiným nastavením.

**Změna nastavení za běhu.** Android TTS bere rychlost, výšku, hlasitost
i hlas až při zadání další promluvy. Společný pomocník
`restartAtCurrentPositionIfReading()` proto čtení zastaví a hned naváže od
stejné pozice. Používají ho všechna čtyři nastavení. Při běžícím čtení se
**nikdy** nepřehrává ukázková věta.

---

## 4. Čištění textu — opakující se třída chyb

Zdaleka nejčastější hlášení od Marcela je: **„čtečka mi přečetla
interpunkci jako slovo"** (tečka, otazník, lomítko). Příčina bývá pokaždé
jinde, než to vypadá, a nikdy to není tam, kde se ten zvuk ozve.

Dosud opravené případy a jejich skutečná příčina:

| Projev | Skutečná příčina | Verze |
|---|---|---|
| `(...)` čteno „tečka" | závorka s pouhou interpunkcí nebyla mazaná celá | 2.63 |
| `(!!!)` čteno doslova | pravidlo řešilo jen tři tečky | 2.63 |
| `s.r.o.?` → „otazník" | věta se rozsekla mezi tečkou zkratky a otazníkem, osamocený `?` šel do TTS sám | 2.64 |
| `odst.` nerozepsáno | zkratka nebyla ve slovníku (byla tam jen `str.`) | 2.65 |
| výpustka → „tečka" | pravidlo na opakovanou interpunkci mělo `\s*`, přeskočilo odstavcový zlom a slepilo věty na `uzavřít.pak` | 2.69 |
| `/` na vlastním řádku → „lomítko" | lomítko se neřešilo vůbec | 2.70 |

**Postup, který na tohle funguje:** vzít přesný text od Marcela, projet
ho nanečisto (Python) celou pipeline čištění **i dělením na věty**, a
podívat se, co doopravdy dorazí do TTS. Teprve pak psát opravu. Součástí
musí být i kontrola, že se nerozbilo `s.r.o.`, `např.`, `2.5`, `3.14`,
`130 km/h`, `1/2026`. U složitějších regulárních výrazů ověřit přímo
v Javě — Python a Java se v detailech liší, a na Androidu běží Java.

### Pořadí kroků čištění (`TextPreprocessor.clean`)

Pořadí je **významné**, ne náhodné:

1. Rozepsání zkratek (slovník podle jazyka zařízení)
2. VELKÁ SLOVA → Velká Slova (5+ znaků, chrání NATO/USA)
3. Závorka s pouhou interpunkcí → pryč
4. URL, IBAN, čísla účtů, dlouhá čísla, oddělovače tisíců
5. Svislítko, zpětný apostrof, vlnovka, značka citace
6. **Samostatné oddělovače** (`/`, `\`, `•`, `·`) → mezera
7. Výpustka `…` → `.`, sloučení opakované interpunkce, interpunkce na začátku řádku → pryč
8. Smajlíci, závorky a uvozovky, emoji, podtržítka, `#`, `@`, `*`
9. Bílé znaky: víc mezer → jedna, mezera před interpunkcí → pryč, víc řádků → dva

**Český slovník zkratek** obsahuje běžné (`např.`, `atd.`, `str.`) i
právní (`odst.`, `písm.`, `čl.`, `č.`, `Sb.`, `zák.`, `ust.`, `násl.`,
`sp. zn.`, `č. j.`, `obč. zák.`, `tr. zák.`, `tr. ř.`, `o. s. ř.`).
**Víceslovné musí být v mapě před jednoslovnými, které jsou jejich
začátkem** — jinak `č.` rozbije `č. j.`. Zkratka se vždy rozepíše
v 1. pádu (`v odst. 2` → „v odstavec 2"); Marcel to takhle schválil.

---

## 5. Co je otevřené

### Google Play — 4 blokátory, žádný nevyřešen

1. **Podpisový klíč je vyzrazený.** `release.keystore` i jeho heslo jsou
   ve veřejné historii Gitu, přímo v `app/build.gradle.kts`.
   - Nový klíč byl v srpnu 2026 vygenerován (alias `ctecka-upload`,
     platnost do 2056) a připraven přepis na čtení ze čtyř tajných
     hodnot GitHubu, ale **nikdy se to nenasadilo** a připravené soubory
     se ztratily s prostředím. Bude potřeba udělat znovu.
   - Starý klíč a jeho heslo už nikdy nikde nepoužívat.
   - **Výměna klíče si vyžádá přeinstalaci appky** (Android nedovolí
     update s jiným podpisem). Právě kvůli tomu se nejdřív dodělala
     záloha dat (2.61) — ta přechod zachrání.
2. **targetSdk 34** — Google Play vyžadoval 36 už od 31. 8. 2026
3. **APK místo AAB** — Play bere u nových appek jen `.aab`
4. **Chybí zásady ochrany soukromí** na veřejné adrese

Vedlejší doporučení z auditu: zdůvodnit oprávnění `CAMERA`, zapnout
`isMinifyEnabled`, zvážit `allowBackup="true"`, v repozitáři chybí
`.gitignore` (klíče a hesla by tam neměly nikdy přistát).

### Hlasy

Marcel není spokojený s přednesem českých systémových hlasů. Co se zjistilo:

- Stahovatelné hlasy Piper/sherpa-onnx (hlas „Jirka") byly **plně
  zprovozněné** ve verzích 2.47–2.51, pak odstraněné — vadila intonace,
  ne zvuk. Prosodie je natrénovaná v modelu, jiná velikost modelu nepomůže.
- Kompletní funkční kód je v Gitu pod značkou
  `piper-voice-feature-2026-08`
- Odstranění Piperu srazilo APK ze 126 MB na 5,6 MB
- Jako první placená varianta k vyzkoušení byl vybraný **Vocalizer TTS**
  (systémový modul), záložně CereProc a Acapela

### Drobnost

Při ukládání profilu pořád vyskakuje Samsung Pass s nabídkou uložit
heslo. Dva pokusy o potlačení nezabraly, chování je neprůhledné.

---

## 6. Bezpečnost

- Heslo starého klíče je **nenávratně vyzrazené** — je ve veřejné
  historii Gitu. Nikdy ho nepoužívat znovu, ani pro jiný projekt.
- Do repozitáře nikdy necommitovat klíče ani hesla.
- Přístupový token GitHubu, který se používal v srpnu 2026, je potřeba
  zrušit (github.com/settings/tokens), pokud se tak ještě nestalo.
  Přístup dnes běží přes propojený GitHub účet, token není potřeba.

---

## 7. Co se osvědčilo při práci

- **Nejdřív ověřit, pak psát.** Dvakrát se stalo, že chyba byla jinde,
  než napovídal příznak. Simulace celé pipeline nanečisto to pokaždé
  odhalila dřív než build.
- **Ověřit verzi, kterou má Marcel nainstalovanou**, než se začne honit
  chyba — jednou se ladila chyba, která už byla opravená.
- **Po hromadné úpravě textů zkontrolovat všech 9 jazyků.** Jednou
  čisticí skript omylem smazal nesouvisející texty; chytla to až
  kontrola, že každý odkaz `@string/` existuje ve všech jazycích.
- Komentáře v kódu psát česky a **vysvětlovat proč, ne co** — u většiny
  pravidel v `TextPreprocessor` není z kódu poznat, jakou chybu řeší.

---

## 8. Historie verzí

Úplný seznam změn je v `README.md`, sekce `## Nové v této verzi (X.YZ)`
odshora dolů. Poslední: 2.70 (samostatné lomítko), 2.69 (výpustka),
2.68 (obrázek a rozestupy v menu), 2.67 (změna nastavení hlasu za běhu),
2.66 (zásuvné menu), 2.65 (právní zkratky), 2.64 (otazník za zkratkou).
