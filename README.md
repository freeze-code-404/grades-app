# ValutaMi

App Android gratuita per studenti di scuola media, superiore e università: voti, orario, agenda e studio in un posto solo. Funziona senza internet.

| Oggi | Agenda | Orario |
|:---:|:---:|:---:|
| <img src="docs/screenshots/oggi.webp" width="240" alt="Schermata Oggi con la media e le cose da studiare"> | <img src="docs/screenshots/agenda.webp" width="240" alt="Agenda con gli impegni raggruppati per giorno"> | <img src="docs/screenshots/orario.webp" width="240" alt="Orario settimanale a colori"> |
| **Voto** | **Piano di studio** | **Tema scuro** |
| <img src="docs/screenshots/voto.webp" width="240" alt="Scelta del voto con i pulsanti"> | <img src="docs/screenshots/piano.webp" width="240" alt="Piano di studio per una verifica"> | <img src="docs/screenshots/tema-scuro.webp" width="240" alt="Piano di studio con il tema scuro"> |

## Scaricala

Le versioni pronte sono nella pagina [Releases](https://github.com/freeze-code-404/grades-app/releases). Serve Android 8.0 o successivo.

L'ultima versione pubblicata è la 2.2.0. Questo README descrive la **2.6.0, ancora in sviluppo**: alcune funzioni qui sotto non sono nella versione da scaricare.

## Cosa fa

- **Voti e medie**: voti con `+`, `−` e `½`, pesi, obiettivi e "quanto devo prendere?". Per l'università: CFU, lode, parziali e voto di laurea.
- **Agenda**: scrivi "verifica mate venerdì 8:15" e l'impegno è pronto.
- **Orario**: si importa da una foto o da un testo, gestisce le settimane A e B e si esporta in PDF, immagine o Excel.
- **Piano di studio**: divide gli argomenti nei giorni che hai, tenendo conto di lezioni, impegni e altre prove. Senza AI e senza internet.
- **Timer per studiare**: con suonerie, pause e blocco delle altre app.
- **Promemoria**: prima delle prove, e dopo per chiederti com'è andata.
- **Silenzioso a scuola**: il telefono va in Non disturbare quando arrivi.
- **Widget**: oggi, orario, agenda e timer.
- **Assenze**: quante ore puoi ancora perdere.
- **Backup**: una copia automatica al giorno dove vuoi tu, anche su Google Drive.

## Privacy

- I dati restano sul telefono. Niente pubblicità e niente statistiche d'uso.
- La posizione della scuola non esce mai dal telefono e non entra nei backup.
- Le foto dell'orario vengono lette sul telefono.
- La sincronizzazione tra telefoni è facoltativa, richiede l'accesso con Google ed è ancora in prova.
- Il file di backup non è cifrato: va tenuto in un posto privato.

## Contatti

Per problemi o idee: [valutami.assistenza@gmail.com](mailto:valutami.assistenza@gmail.com)

## Per chi sviluppa

Kotlin, Jetpack Compose (Material 3), Room, DataStore, WorkManager, Glance, ML Kit e, facoltativo, Firebase.

Servono JDK 17 o successivo e l'SDK Android 36.

```bash
./gradlew assembleDebug
```

```bash
./gradlew testDebugUnitTest lintDebug
```

Senza `app/google-services.json` l'app si compila lo stesso, con la sincronizzazione spenta. Il file non va caricato nel repository.

| Cartella | Contenuto |
|---|---|
| `app/src/main/java/com/valutami/app/domain` | Calcoli, piani di studio, lettura dell'orario: Kotlin senza interfaccia |
| `app/src/main/java/com/valutami/app/data` | Database, backup, sincronizzazione, esportazioni |
| `app/src/main/java/com/valutami/app/system` | Notifiche, timer, sveglie, scuola |
| `app/src/main/java/com/valutami/app/ui` | Schermate e componenti |
| `app/src/main/java/com/valutami/app/widget` | Widget |

Decisioni, stato dei lavori e configurazione di Firebase sono in [PROJECT.md](PROJECT.md).

### Pubblicare una versione

GitHub Actions esegue i test e compila l'APK firmato. Un tag `v*` crea anche la release. Le chiavi stanno nei secret del repository, mai nel codice.

## Licenze

Il carattere Fraunces è distribuito con licenza [SIL Open Font License](licenses/Fraunces-OFL.txt). Per il codice non è ancora stata scelta una licenza: finché manca, tutti i diritti sono riservati.
