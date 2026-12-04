# TradutSanta 🌍

App Android nativa (Kotlin + Jetpack Compose, Material 3) per traduzione **offline**:
SCRIVI · PARLA · CONVERSAZIONE · VISUALIZZA · AGGIUNGI LINGUE.
minSdk 26 (Android 8.0) · targetSdk 35.

## APK senza Android Studio (GitHub Actions)
1. Crea un account gratuito su github.com e un nuovo repository.
2. Carica **tutti** i file di questo progetto (incluso `.github/workflows/build-apk.yml`).
3. Scheda *Actions* → *Build APK* → attendi ~5 minuti (spunta verde).
4. Apri l'esecuzione → in fondo *Artifacts* → scarica `TradutSanta-apk` → dentro c'è `app-debug.apk`.

## Come generare l'APK con Android Studio
1. Installa **Android Studio** (Ladybug o successivo) e apri la cartella `TradutSanta`.
   Alla prima apertura scarica da solo Gradle wrapper, SDK 35 e le dipendenze (serve internet).
2. **APK di debug**: menu *Build → Build Bundle(s) / APK(s) → Build APK(s)*
   oppure da terminale `./gradlew assembleDebug`
   → `app/build/outputs/apk/debug/app-debug.apk`
3. **APK release** (ridotto e ottimizzato): `./gradlew assembleRelease`
   → `app/build/outputs/apk/release/app-release.apk`
   (firmato con la chiave di debug per poterlo installare subito; per pubblicare sullo store crea una tua keystore
   in *Build → Generate Signed App Bundle / APK*).
4. Copia l'APK sul telefono e installalo (abilita "origini sconosciute").

> Per `targetSdk 36` basta aggiornare AGP (≥ 8.9) e `compileSdk/targetSdk` in `app/build.gradle.kts`.

## Primo avvio
Al primo avvio parte la **Configurazione guidata** (6 passi: permessi, lingue, voci, ascolto offline, prova cuffie); si riapre da «Guida passo passo» nella home.

## Dettaglio manuale (unico momento in cui serve internet)
1. Apri **AGGIUNGI LINGUE** → *Scarica le 5 lingue base* (IT, EN, FR, ES, AR) + eventuali altre lingue.
2. Nella sezione **Pacchetti vocali offline** verifica/scarica:
   - **Voce (TTS)**: pulsante *Voci* → installa le voci mancanti.
   - **Ascolto (STT)**: da Android 13 l'app controlla e scarica i modelli on-device;
     su versioni precedenti: *Impostazioni → Lingua e immissione → Riconoscimento vocale offline*
     (o app Google → Impostazioni → Voce → Riconoscimento vocale offline).
3. Concedi i permessi Microfono / Fotocamera / Bluetooth quando richiesti.
Poi puoi attivare la modalità aereo: tutto funziona in locale.

## Struttura
```
app/src/main/java/com/tradutsanta/app/
  MainActivity.kt, AppViewModel.kt        navigazione + stato condiviso
  data/        Lang.kt (lingue), LanguageManager.kt (download/elimina pacchetti ML Kit)
  engine/      TranslationEngine (ML Kit Translate + Language ID), SpeechController (STT),
               TtsEngine (TTS), HeadsetMonitor (cuffie cablate/USB/Bluetooth)
  ui/          Theme, Components, Home, Write, Speak, Conversation, View, Languages
```

## Limiti tecnici (da conoscere)
- **OCR arabo offline**: ML Kit Text Recognition non ha un modulo per lo script arabo. VISUALIZZA legge offline
  latino, cinese, giapponese, coreano e devanagari (hindi); un cartello solo in arabo NON viene letto.
  Estensione possibile: integrare Tesseract (`ara.traineddata`) come ulteriore riconoscitore.
  Il *testo* arabo è invece gestito pienamente in SCRIVI/PARLA/CONVERSAZIONE (traduzione, TTS, layout RTL).
- **Riconoscimento vocale multilingua simultaneo**: il riconoscitore Android lavora con UNA lingua alla volta,
  non esiste un "auto-detect" vocale prima della trascrizione. In PARLA (modo *Automatico*) e CONVERSAZIONE
  l'app alterna le lingue di ascolto e poi conferma la lingua con ML Kit Language ID sul testo trascritto.
  Funziona bene con due lingue; con molte lingue in "Automatico" può servire qualche secondo in più o la
  selezione manuale (sempre disponibile, e in CONVERSAZIONE ci sono i tasti *Parla 1 / Parla 2*).
- **STT offline "garantito"**: su Android 13+ l'app usa il riconoscitore *on-device* se disponibile.
  Su versioni precedenti (o dispositivi senza riconoscitore on-device) viene richiesta la modalità offline
  (`EXTRA_PREFER_OFFLINE`), ma se il modello vocale non è installato il servizio di sistema può usare la rete.
- **Auricolare**: la lettura TTS parte solo con cuffie collegate (cablate, USB, Bluetooth A2DP/SCO/LE),
  rilevate in tempo reale; il microfono resta spento durante la lettura. Ogni card ha anche un tasto 🔊
  per forzare la lettura dall'altoparlante.
- Traduzione ML Kit: modelli da circa 30 MB a lingua; le coppie senza modello diretto passano da inglese.
