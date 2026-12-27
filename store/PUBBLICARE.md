# Pubblicare ValutaMi sul Play Store

Regole controllate sulle pagine di Google il 27/12/2026. Prima di iniziare ricontrolla i link: cambiano spesso.

## Prima di iniziare: tre cose che decidono i titolari

1. **Account.** Serve avere [almeno 18 anni](https://support.google.com/googleplay/android-developer/answer/6112435). Se sei minorenne, l'account lo apre e lo gestisce un genitore, che diventa responsabile dell'app. Costa 25 $ una volta sola e chiede un documento.
2. **Fasce d'età.** Scelte: dai 13 anni in su. Chi apre l'account deve essere d'accordo, perché è chi risponde della dichiarazione.
3. **Informativa.** Completa le parentesi quadre in `docs/PRIVACY.md`, falla controllare e togli il riquadro "Bozza".

## I passi

1. **Pagine web.** Unisci il lavoro in `main`, poi su GitHub: Settings → Pages → Deploy from a branch → `main`, cartella `/docs`. Controlla che si aprano:
   - https://freeze-code-404.github.io/grades-app/PRIVACY
   - https://freeze-code-404.github.io/grades-app/elimina-account
2. **Crea l'app** in Play Console: nome ValutaMi, italiano, App, Gratuita.
3. **Firma.** Prima di caricare il file: Test e release → Integrità dell'app → Firma dell'app → cambia chiave → fornisci una copia della tua chiave (quella di `VALUTAMI_KEYSTORE_B64`). Così:
   - chi ha installato l'APK da GitHub può aggiornare dal Play Store senza perdere i dati;
   - l'accesso con Google continua a funzionare con l'impronta già registrata in Firebase.

   Si può fare [solo prima del test aperto o della produzione](https://support.google.com/googleplay/android-developer/answer/9842756). Se invece lasci la chiave creata da Google, copia la sua impronta SHA-1 in Firebase e scarica di nuovo `google-services.json`.
4. **Scheda.** Testi in `store/scheda.md`, immagini in questa cartella.
5. **Moduli** in Contenuti app: le risposte sono qui sotto.
6. **Test interno.** Da GitHub → Actions → ultima build riuscita scarica `ValutaMi-play-store-aab`, estrai `app-release.aab` e caricalo. Provalo sul telefono.
7. **Test chiuso.** Gli account personali nuovi devono avere [12 tester iscritti per 14 giorni di fila](https://support.google.com/googleplay/android-developer/answer/14151465). Chi esce e rientra ricomincia da capo: meglio trovarne 15 o più.
8. **Richiedi l'accesso alla produzione.** Google risponde di solito entro 7 giorni.

A ogni nuovo file aumenta `versionCode` in `app/build.gradle.kts`: il Play Store non accetta due volte lo stesso numero.

## Sicurezza dei dati

- Raccogli o condividi dati? **Sì.** Cifrati in transito? **Sì.** Si può chiedere l'eliminazione? **Sì**, `https://freeze-code-404.github.io/grades-app/elimina-account`
- Dati **condivisi** con altri: **nessuno** (Google qui è un fornitore del servizio).

| Tipo di dato raccolto | Obbligatorio? | Scopo | Perché |
|---|---|---|---|
| Nome, indirizzo email, ID utente | Facoltativo | Gestione account, funzioni dell'app | Accesso con Google |
| Altri contenuti generati dall'utente (voti, impegni, orario, assenze) | Facoltativo | Funzioni dell'app | Sincronizzazione |
| ID dispositivo o altri ID, diagnostica, altri dati sulle prestazioni | Obbligatorio | Analisi | ML Kit li invia da solo a Google ([dettagli](https://developers.google.com/ml-kit/android-data-disclosure)) |

**Da non dichiarare**, perché restano sul telefono: posizione, foto, calendario, file.

## Pubblico di destinazione

Scelta fatta: **13-15, 16-17, 18 e oltre**. Non selezionare le fasce fino a 12 anni.

- "La scheda dello store potrebbe attirare involontariamente i bambini?" → **No**. Testi e immagini mostrano liceo e università.
- L'app ha anche la scuola media, per chi ha 13 anni o più. Se Google non è d'accordo e chiede di includere i 9-12, valgono le [norme per le famiglie](https://support.google.com/googleplay/android-developer/answer/9893335): servirebbe una domanda neutra sull'età che nasconda l'accesso con Google ai più piccoli. Questa parte **non è nell'app**.

## Classificazione dei contenuti

Categoria "Altre app". Violenza, sesso, linguaggio, droghe, gioco d'azzardo, acquisti: **no**. Gli utenti comunicano tra loro? **No.** Condivide la posizione con altri? **No.**

## Altre dichiarazioni

- **Annunci:** no. **App governativa, finanziaria, sanitaria, di notizie:** no.
- **ID pubblicità:** non usato.
- **Accesso all'app:** tutto funziona senza accesso. "L'accesso con Google è facoltativo e serve solo a sincronizzare più telefoni."

### Posizione in background

Serve un [video di massimo 30 secondi](https://support.google.com/googleplay/android-developer/answer/9799150) da un telefono vero, caricato su YouTube come "non in elenco". Mostra, in quest'ordine: Impostazioni → Silenzioso a scuola, la finestra "La posizione, anche ad app chiusa", la scelta "Consenti sempre", poi l'app chiusa e il telefono che va in Non disturbare a scuola.

> ValutaMi mette il telefono in Non disturbare quando lo studente arriva a scuola e lo ripristina quando esce. Deve funzionare ad app chiusa, perché nessuno apre l'app entrando in classe: senza la posizione in background la funzione non può esistere. È spenta all'inizio e la attiva l'utente. La posizione viene confrontata sul telefono con quella della scuola: non viene inviata né condivisa.

Se Google non l'approva, l'app può uscire anche senza questa funzione: basta togliere il permesso.

### Servizi in primo piano (uso speciale)

Servono due video brevi.

> **Timer di studio.** L'utente avvia un timer e una notifica mostra il tempo che resta, con pausa e stop. Se il sistema lo interrompe, il timer si ferma e la sessione di studio va persa.

> **Avviso prima di una prova.** L'utente chiede di essere avvisato prima di una verifica. All'ora scelta l'avviso suona per al massimo 45 secondi, con i pulsanti per zittirlo o rimandarlo. Se viene rimandato dal sistema, arriva quando non serve più.

### Notifiche a schermo intero e sveglie esatte

> L'utente può chiedere una "chiamata" prima di una verifica o di un esame, che suona e si apre a schermo intero come una sveglia. La sceglie per ogni impegno. L'app controlla il permesso e, se manca, mostra una notifica normale.

Nel modulo sullo schermo intero **non** dichiarare che l'app è una sveglia o un telefono: non è la sua funzione principale. L'utente darà il permesso dalle impostazioni.
