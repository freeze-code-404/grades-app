package com.valutami.app.domain.help

enum class HelpSection(val title: String) {
    GRADES("Voti e medie"),
    UNIVERSITY("Università"),
    AGENDA("Agenda e orario"),
    STUDY("Studiare"),
    SCHOOL("Assenze e scuola"),
    REMINDERS("Notifiche"),
    SETTINGS("Aspetto e impostazioni"),
    DATA("Dati e privacy")
}

/**
 * Every explanation of the app, written once: the "?" beside each item and the guide show the same
 * words. Written for students from 10 to 18: short sentences, a real example when numbers are involved.
 */
enum class HelpTopic(val section: HelpSection, val title: String, val text: String, val example: String? = null) {
    // Voti e medie
    AVERAGE(
        HelpSection.GRADES, "La tua media",
        "Prima calcolo la media di ogni materia, poi faccio la media delle materie. Così una materia con tanti voti non pesa più delle altre.",
        "Matematica 6 e storia 8: la tua media è 7, anche se in storia hai preso cinque voti e in matematica uno."
    ),
    GRADE_SIGNS(
        HelpSection.GRADES, "Più, meno e mezzo",
        "Tocca il numero e poi il segno. Di solito il più aggiunge un quarto di punto, il meno lo toglie e ½ aggiunge mezzo punto. Se i tuoi prof fanno in un altro modo, cambialo in Impostazioni, Il tuo percorso, Come si calcola.",
        "7+ vale 7,25. 7½ vale 7,50. 7− vale 6,75."
    ),
    WEIGHT(
        HelpSection.GRADES, "Quanto pesa un voto",
        "Un voto al 100% conta per intero. Uno al 50% conta la metà: va bene per i compitini o le interrogazioni brevi.",
        "Un 8 al 100% e un 5 al 50% fanno 7, non 6,5."
    ),
    TARGETS(
        HelpSection.GRADES, "I tuoi obiettivi",
        "Per ogni materia scegli la media che vuoi raggiungere. La tacca sulla barra la segna, e il verde vuol dire che ci sei. Per cambiarla apri la materia e tocca la matita."
    ),
    NEEDED_GRADE(
        HelpSection.GRADES, "Che voto mi serve",
        "Ti dice quanto devi prendere nella prossima prova per arrivare alla media che vuoi. Se una prova non basta, ti dice quante ne servono.",
        "Hai 6 e 7 e vuoi la media del 7: ti serve un 8."
    ),
    WHAT_IF(
        HelpSection.GRADES, "E se prendo…",
        "Sposta il cursore su un voto e guarda come cambierebbe la media. È solo una prova: i tuoi voti restano come sono."
    ),
    REPORT_CARD(
        HelpSection.GRADES, "Il voto in pagella",
        "È la media arrotondata: da mezzo punto in su si sale. È una previsione, perché il voto vero lo decidono i prof. Quando lo ricevi, toccalo e scrivi quello ufficiale.",
        "6,49 diventa 6. 6,50 diventa 7."
    ),
    CREDITS(
        HelpSection.GRADES, "I crediti",
        "Negli ultimi tre anni delle superiori i voti di fine anno danno crediti per la maturità, fino a 40 in tutto. Qui vedi i due punteggi possibili con la tua media di oggi. Quello più alto dipende anche dal comportamento e da come decide la tua scuola."
    ),
    TREND(
        HelpSection.GRADES, "L'andamento",
        "La linea mostra la tua media dopo ogni voto. Se sale, stai migliorando. Scorri il dito per vedere i singoli voti. Qui tutti i voti contano insieme, quindi l'ultimo punto può essere un po' diverso dalla media generale."
    ),
    DISTRIBUTION(HelpSection.GRADES, "Quante volte ogni voto", "Ogni colonna conta quante volte hai preso quel voto. I voti con la virgola vanno nella colonna più vicina."),
    MIDDLE(
        HelpSection.GRADES, "Più basso, più alto e metà",
        "Oltre al voto peggiore e al migliore vedi quello di metà: metà dei tuoi voti è più bassa e metà è più alta. Un singolo voto strano non lo sposta."
    ),
    CONSISTENCY(HelpSection.GRADES, "Costanza", "È alta quando i tuoi voti si somigliano, variabile quando passi spesso da voti alti a voti bassi. Non è un giudizio: ti dice solo se puoi fidarti della media."),
    SYLLABUS(HelpSection.GRADES, "Gli argomenti", "Scrivi gli argomenti della materia e spunta quelli studiati. Quando crei un piano di studio, quelli che mancano te li propongo io."),
    FORMULAS(
        HelpSection.GRADES, "Come si calcola",
        "Qui decidi quanto valgono i segni e come si fa la media di una materia. Puoi mettere tutti i voti insieme, oppure fare prima la media di scritti, orali e pratici e poi la media dei tre.",
        "Scritti 6 e 6, orale 9. Tutti insieme fanno 7. Con la media dei tre fanno 7,5."
    ),
    ESTIMATE(HelpSection.GRADES, "Il voto stimato", "Dopo una prova puoi segnare quanto pensi di aver preso. Non entra nella media, e quando arriva il voto vero lo sostituisce."),

    // Università
    UNI_AVERAGE(
        HelpSection.UNIVERSITY, "Media ponderata",
        "Gli esami con più CFU contano di più. È la media usata quasi sempre per il voto di laurea.",
        "30 da 6 CFU e 24 da 12 CFU fanno 26, non 27."
    ),
    CFU(HelpSection.UNIVERSITY, "CFU", "Sono i crediti che ricevi con ogni esame. Contano anche le idoneità, che però non entrano nella media."),
    DEGREE(
        HelpSection.UNIVERSITY, "Il voto di laurea",
        "Trasformo la tua media in centodecimi e aggiungo i punti della tesi e quelli extra. Ogni corso ha regole sue: guarda il regolamento e sposta i cursori.",
        "Media 27: si parte da 99. Con 5 punti di tesi arrivi a 104."
    ),
    PARTIALS(HelpSection.UNIVERSITY, "I parziali", "Segna il voto di ogni parziale e quanto conta. Ti propongo il voto finale e ti dico quanto ti serve in quello che manca."),

    // Agenda e orario
    QUICK_ADD(
        HelpSection.AGENDA, "Scrivi e basta",
        "Scrivi l'impegno come lo diresti a voce: riconosco il tipo, la materia, il giorno e l'ora. Prima di salvare vedi cosa ho capito.",
        "verifica mate venerdì 8:15"
    ),
    AGENDA(HelpSection.AGENDA, "L'agenda", "Verifiche, interrogazioni e compiti in ordine di data. Tocca il cerchio quando hai finito, tocca l'impegno per cambiarlo. Dopo una prova ti chiedo com'è andata."),
    MONTH(HelpSection.AGENDA, "Il mese", "I puntini hanno il colore delle materie. Tocca un giorno per vedere lezioni e impegni."),
    TIMETABLE(
        HelpSection.AGENDA, "L'orario",
        "Tocca uno spazio vuoto per aggiungere una lezione. Dal menu in alto puoi importarlo da una foto o da un testo, e poi stamparlo o condividerlo."
    ),
    WEEKS_AB(HelpSection.AGENDA, "Settimana A e B", "Alcune scuole hanno due orari che si alternano. Per ogni lezione scegli se c'è tutte le settimane, solo nella A o solo nella B. Se l'app sbaglia settimana, correggila dal menu dell'orario."),
    TODOS(HelpSection.AGENDA, "Cose da fare", "Per tutto quello che non è una prova: comprare un quaderno, finire una ricerca. Puoi dividerle in piccoli passi. Senza data finiscono tra le idee."),
    DAY_LOAD(HelpSection.AGENDA, "Com'è la giornata", "Guardo quante cose hai oggi e quanto sono impegnative. Se la giornata è intensa, prova a spostare quello che può aspettare."),

    // Studiare
    STUDY_PLAN(
        HelpSection.STUDY, "Il piano di studio",
        "Scegli la prova e gli argomenti: li divido nei giorni che hai, saltando lezioni e impegni. Prima studi, il giorno dopo ti eserciti, poi ripassi. Studiare poco alla volta fa ricordare di più che fare tutto la sera prima."
    ),
    REORGANIZE(HelpSection.STUDY, "Se resti indietro", "Riorganizza sposta quello che non hai fatto nei prossimi momenti liberi. Senza data lo mette tra le idee. Se cambi idea, tocca Annulla."),
    TIMER(HelpSection.STUDY, "Il timer", "Studi per un po' senza distrazioni, poi fai pausa. Il classico è 25 minuti di studio e 5 di pausa. Continua anche con lo schermo spento, e il tempo studiato viene salvato."),
    APP_BLOCK(HelpSection.STUDY, "Blocco delle altre app", "Durante il timer a schermo intero il telefono resta su ValutaMi. Android ti chiede conferma la prima volta. Per uscire ferma il timer, oppure usa i tasti che Android ti indica."),
    RINGTONES(HelpSection.STUDY, "Suonerie", "Scegli il suono di fine timer: toccando il triangolo lo ascolti. Se studi in biblioteca puoi spegnerlo e lasciare solo la vibrazione."),
    STUDY_CHART(HelpSection.STUDY, "Quanto hai studiato", "Confronta il tempo che avevi in programma con quello studiato davvero negli ultimi sette giorni. Serve a fare programmi più realistici, non a darti un voto."),

    // Assenze e scuola
    ABSENCES(
        HelpSection.SCHOOL, "Le assenze",
        "Per passare l'anno di solito devi frequentare almeno tre quarti delle ore. Qui vedi quante ne hai perse e quante te ne restano. I numeri ufficiali sono quelli del registro.",
        "Con 1.000 ore all'anno puoi perderne al massimo 250."
    ),
    SUBJECT_ABSENCES(HelpSection.SCHOOL, "Limite di assenze", "Dopo tante ore perse in una materia conviene fare attenzione. Scegli tu il numero: quando ti avvicini lo vedi nella schermata Oggi."),
    SILENT_SCHOOL(
        HelpSection.SCHOOL, "Silenzioso a scuola",
        "Quando arrivi a scuola il telefono va in Non disturbare, e torna com'era quando esci o finiscono le lezioni. Funziona solo negli orari di scuola. Il controllo avviene circa ogni 15 minuti, quindi può arrivare un po' in ritardo."
    ),
    SCHOOL_PLACE(HelpSection.SCHOOL, "Dov'è la scuola", "Quando sei a scuola tocca Usa posizione attuale. Se l'app non ti riconosce, aumenta la distanza. La posizione resta solo sul telefono."),

    // Notifiche
    EVENING(HelpSection.REMINDERS, "Riepilogo della sera", "Ogni sera ti dico cosa hai domani. Se non c'è niente, non ti disturbo."),
    EVENT_REMINDERS(HelpSection.REMINDERS, "I promemoria", "Scegli quanto prima vuoi essere avvisato: puoi sceglierne più di uno. Quelli che scegli nelle impostazioni valgono per i nuovi impegni, e ogni impegno può avere i suoi."),
    CALL_ALERT(HelpSection.REMINDERS, "Chiamami prima della prova", "Il telefono suona a schermo intero, come una chiamata: 15 minuti prima, o alle 7:30 se la prova non ha un'ora. A scuola non suona. Si attiva impegno per impegno."),
    HOW_DID_IT_GO(HelpSection.REMINDERS, "Com'è andata?", "Dopo una prova ti chiedo com'è andata, e più avanti che voto hai preso. Puoi rispondere dalla notifica."),
    EXACT_ALARMS(HelpSection.REMINDERS, "Orari precisi e chiamate", "Android vuole il tuo permesso per suonare all'ora esatta e per mostrare la chiamata a schermo intero. Senza, gli avvisi arrivano lo stesso ma possono tardare."),

    // Aspetto e impostazioni
    LOOK(HelpSection.SETTINGS, "Aspetto", "Quaderno è chiaro e tranquillo, Vivace ha più colore. Cambia solo l'aspetto: i dati restano gli stessi."),
    FONT(HelpSection.SETTINGS, "Il carattere", "OpenDyslexic è pensato per chi ha la dislessia. Per ingrandire tutte le scritte usa le impostazioni del telefono."),
    WALLPAPER_COLORS(HelpSection.SETTINGS, "Colori del telefono", "Da Android 12 l'app può prendere i colori dallo sfondo del telefono, al posto di quelli scelti qui sopra."),
    APP_ICON(HelpSection.SETTINGS, "Icona dell'app", "Cambia l'icona nella schermata del telefono. Può servire qualche secondo perché compaia."),
    VIBRATION(HelpSection.SETTINGS, "Vibrazioni", "Piccole vibrazioni quando tocchi o salvi qualcosa. Se non le senti, controlla che siano attive anche nel telefono."),
    CAREER(HelpSection.SETTINGS, "Il tuo percorso", "È la scuola e l'anno che stai facendo. Puoi averne più di uno, per esempio per tenere i voti dell'anno scorso, e passare dall'uno all'altro dalla schermata Oggi."),
    WIDGETS(HelpSection.SETTINGS, "I widget", "Tieni premuto su uno spazio vuoto della schermata del telefono, tocca Widget e cerca ValutaMi: ci sono oggi, orario, agenda e timer."),

    // Dati e privacy
    BACKUP(HelpSection.DATA, "La copia automatica", "Scegli una volta dove salvarla, per esempio Google Drive, e ogni giorno la aggiorno. Se cambi telefono, alla prima apertura tocca Ho già una copia dei miei dati."),
    RESTORE(HelpSection.DATA, "Ripristinare", "Quello che c'è nella copia torna al suo posto e quello che hai aggiunto dopo resta. Se una cosa è in entrambi, vince la copia. Subito dopo puoi annullare."),
    SYNC(HelpSection.DATA, "Più telefoni insieme", "Con l'account Google ritrovi gli stessi dati su telefono e tablet. Se cambi la stessa cosa in due posti, vale l'ultima modifica. I dati vanno su internet: se sei minorenne, parlane prima con un genitore."),
    PHONE_CALENDAR(HelpSection.DATA, "Il calendario del telefono", "Se vuoi, verifiche e impegni compaiono anche nel calendario del telefono, in uno a parte chiamato ValutaMi. Si aggiorna da solo e gli altri tuoi eventi non vengono toccati. Le modifiche si fanno in ValutaMi. Prima di disinstallare l'app, spegnilo."),
    EXPORT(HelpSection.DATA, "Esportare i voti", "Il PDF è una pagella da stampare o mandare. I voti per Excel si aprono con un foglio di calcolo, e puoi anche importarli da lì."),
    APP_LOCK(HelpSection.DATA, "Blocco dell'app", "Per aprire ValutaMi servono la tua impronta, il volto o il PIN del telefono. Utile se lo presti a qualcuno."),
    PROTECT(HelpSection.DATA, "Azioni importanti", "Prima di cancellare o ripristinare qualcosa ti chiedo l'impronta o il PIN, così nessun altro può farlo."),
    HISTORY(HelpSection.DATA, "La cronologia", "L'elenco di quello che hai aggiunto, cambiato o cancellato. Resta sul telefono e puoi svuotarla quando vuoi.");

    companion object {
        /** Topics that match every word typed, so "media laurea" finds the right one. */
        fun search(query: String): List<HelpTopic> {
            val words = query.lowercase().split(' ').filter { it.isNotBlank() }
            return entries.filter { t ->
                val all = "${t.title} ${t.text} ${t.example.orEmpty()} ${t.section.title}".lowercase()
                words.all { it in all }
            }.sortedBy { t -> if (words.isNotEmpty() && words.all { it in t.title.lowercase() }) 0 else 1 }
        }
    }
}
