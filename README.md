# Dochádzka – Android aplikácia (APK)

Tento projekt balí aplikáciu **Dochádzka & Časovač práce** do natívnej Android aplikácie (Kotlin + WebView) s trvalým natívnym ukladaním do interného súboru (`filesDir/dochadzka_state.json`), natívnym výberom súborov pre import JSON zálohy a natívnym ukladaním/zdieľaním exportov (JSON, CSV).

## Ako získať hotový `.apk` bez Android Studia (cez GitHub Actions)

1. Prihláste sa na GitHub a vytvorte nový repozitár (môže byť aj súkromný/private), napr. `dochadzka-apk`.
2. Rozbaľte tento ZIP a nahrajte **celý jeho obsah** (vrátane skrytého priečinka `.github/workflows/build-apk.yml`) do koreňa repozitára.
   - Najspoľahlivejšie cez Git (`git init`, `git add .`, `git commit -m "init"`, `git push`) alebo GitHub Desktop.
   - Ak nahrávate súbory cez webový prehliadač, skrytý priečinok `.github` sa nemusí preniesť pretiahnutím – vytvorte ho manuálne cez *Add file → Create new file* a zadajte cestu `.github/workflows/build-apk.yml`.
3. Otvorte kartu **Actions** – build sa spustí automaticky (alebo kliknite *Build Android APK → Run workflow*).
4. Po 2–3 minútach otvorte dokončený beh a v sekcii **Artifacts** stiahnite priamo súbor `Dochadzka.apk`.
5. Preneste `.apk` do Android telefónu, otvorte ho a povoľte inštaláciu z neznámeho zdroja.

## Výmena za pôvodný súbor HTML

Ak chcete zabaliť presne svoju skôr uloženú verziu `dochadzka.html`, prepíšte ňou súbor:
`app/src/main/assets/index.html`
a nahrajte zmenu na GitHub.

## Hlavné výhody tohto APK balíka
- **Trvalé natívne ukladanie:** dáta sa zapisujú atomicky do `filesDir/dochadzka_state.json` a paralelne do `localStorage` a `IndexedDB`.
- **Nepretržitý časovač:** počíta sa výlučne z časových pečiatok `Date.now()`, takže po zatvorení aplikácie alebo uspatí telefónu čas beží ďalej bez resetovania.
- **Viac úsekov za deň:** po odchode z práce si viete doma znova kliknúť **Príchod** a odpracovaný čas sa pripočíta k celému dňu.
- **Aktivity, prestávka a obed:** sledovanie konkrétnych pracovných činností na jeden klik s rýchlymi chipmi a prehľadom času na aktivitu.
- **Import / Export JSON a CSV:** natívny Android výber súboru pre import (s náhľadom, deduplikáciou pri zlúčení alebo nahradením dát), natívne ukladanie a zdieľanie cez `FileProvider`, CSV s UTF-8 BOM a bodkočiarkou pre Excel.
- **Android 15+ ready:** podpora edge-to-edge zobrazenia, svetlého/tmavého režimu a Android spätného gesta.
