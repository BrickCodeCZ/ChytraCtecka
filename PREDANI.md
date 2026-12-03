# Chytrá čtečka textu — předávací dokument

Android appka (Kotlin) pro předčítání textu nahlas. Tenhle soubor je
shrnutí stavu k **verzi 2.72** (3. 12. 2026) pro pokračování práce
v nové relaci.

---

## 1. Základní údaje

| | |
|---|---|
| Repozitář | `github.com/BrickCodeCZ/ChytraCtecka` (větev `main`; dřív `marceldohnalcz/ChytraCtecka`, GitHub přesměrovává) |
| Balíček | `io.github.marciano.smartreader` |
| Verze | `versionCode = 91`, `versionName = "2.72"` (Play: 2.71/90 v interním testu) |
| compileSdk / targetSdk / minSdk | 36 / 36 / 26 |
| Sestavení | AGP 8.11.1, Gradle 8.13, Kotlin 2.1.21, JDK 17 |
| Jazyk | Kotlin, ViewBinding, bez Compose |
| Jazykové verze | 9 (cs, en, de, es, fr, it, pl, pt, ru) + `values-night` |
| Distribuce | GitHub Releases (APK) + příprava na Google Play (AAB) |
| Zásady soukromí | https://brickcodecz.github.io/ChytraCtecka/privacy.html (GitHub Pages ze složky `docs/`) |

**Stálé odkazy ke stažení** (vždy ukazují na poslední build):
- APK: `https://github.com/BrickCodeCZ/ChytraCtecka/releases/download/latest-build/ChytraCteckaTextu.apk`
- AAB pro Google Play: `https://github.com/BrickCodeCZ/ChytraCtecka/releases/download/latest-build/ChytraCteckaTextu.aab`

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
gh run list -R BrickCodeCZ/ChytraCtecka -L 1
```

**Podpis**: release se podepisuje upload klíčem `ctecka-upload` (PKCS12).
Klíč ani hesla v repozitáři **nejsou** – workflow je bere ze čtyř tajných
hodnot GitHubu: `SIGNING_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD`,
`SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`. Originál klíče a heslo leží
u Marcela v `C:\_DATA\Ai\CLAUDE projekty\Aplikace\ChytraCtecka - podpisovy klic\`
(soubor `HESLO-A-POKYNY.txt` popisuje, jak tajné hodnoty obnovit). Bez
klíče nejde vydat žádná další aktualizace. Workflow po buildu ověří, že
APK i AAB jsou podepsané tímto klíčem (CN=Chytra ctecka textu), jinak
spadne a nic nezveřejní.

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

### Google Play — blokátory vyřešené ve verzi 2.71

1. **Podpisový klíč** – nový upload klíč `ctecka-upload` (platnost do 2059),
   čte se z tajných hodnot GitHubu. Starý `release.keystore` je z repozitáře
   odstraněný, ale **zůstává ve veřejné historii Gitu – nikdy ho nepoužívat**.
   Přechod na 2.71 si vyžádal jednu přeinstalaci (záloha z 2.61 přenese data).
   Na Google Play zapnout *Podepisování aplikací ve službě Google Play*
   (Google drží podpisový klíč, náš je jen upload klíč – při ztrátě jde
   požádat o reset).
2. **targetSdk 36** – hotovo. Edge-to-edge řeší `setupWindowInsets()`
   v `MainActivity` (hlavička se odsadí o stavový řádek, obsah o navigační
   lištu / klávesnici; viditelnost klávesnice se bere z IME insets, protože
   `adjustResize` už okno nezmenšuje). Služba na popředí se spouští s typem
   `mediaPlayback` přes `ServiceCompat.startForeground`.
3. **AAB** – workflow staví `assembleRelease bundleRelease` a dává
   `ChytraCteckaTextu.aab` do stejného Release jako APK.
4. **Zásady ochrany soukromí** – `docs/privacy.html` (cs + en),
   https://brickcodecz.github.io/ChytraCtecka/privacy.html. Při změně toho,
   co appka dělá s daty, je potřeba je aktualizovat (a Bezpečnost dat v Play Console).

Další úpravy kvůli Play ve 2.71:
- **Oprávnění CAMERA odstraněno** – fotka jde přes `ACTION_IMAGE_CAPTURE`
  (systémový Fotoaparát), které oprávnění nepotřebuje. Nepřidávat ho zpět:
  s deklarovaným CAMERA by Android naopak vyžadoval jeho udělení.
- **Aktualizace/sdílení**: pravidla Play zakazují aktualizovat appku jinudy
  než přes Play. `isInstalledFromPlay()` proto u instalace z Play posílá
  „Zkontrolovat aktualizace“ i „Sdílet appku“ do Obchodu Play, u APK dál na GitHub.
- `<queries>` pro `TTS_SERVICE` (bez toho Android 11+ neukáže všechny hlasové moduly).
- Přidán `.gitignore` (klíče, `*.p12`, `*.jks`, build složky).

Stále otevřené:
- `isMinifyEnabled` zůstává **vypnuté – rozhodnuto, nezapínat** (Marcel,
  29. 11. 2026). Appka má ~5,6 MB, úspora by byla malá a hrozilo by rozbití
  OCR (ML Kit) nebo stahování článků (jsoup), které nejde ověřit bez telefonu.
- Odkazy v appce (`github.com/marceldohnalcz/...`) fungují přes přesměrování
  na `BrickCodeCZ`; při příští verzi je přepsat na novou adresu.
- `allowBackup="true"` zůstává (data jdou do zálohy Google účtu); zmíněno v zásadách.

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
odshora dolů. Poslední: 2.72 (čitelné zvýraznění v tmavém režimu), 2.71 (příprava na Google Play), 2.70 (samostatné lomítko), 2.69 (výpustka),
2.68 (obrázek a rozestupy v menu), 2.67 (změna nastavení hlasu za běhu),
2.66 (zásuvné menu), 2.65 (právní zkratky), 2.64 (otazník za zkratkou).
