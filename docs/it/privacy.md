---
title: Informativa sulla privacy
permalink: /it/privacy
---

# Mora 10 Launcher: informativa sulla privacy

Ultimo aggiornamento: 30 dicembre 2026 · [English](../privacy)

Mora 10 Launcher ("il launcher") è un'app per la schermata home di Android. La realizza Lorenzo
Giannoccaro come progetto indipendente, non commerciale e open source; il codice è su
[github.com/giannoccarol/mora-10-launcher](https://github.com/giannoccarol/mora-10-launcher).

## In breve

Il launcher non raccoglie dati personali. Non ha il permesso di accesso a Internet, quindi non
può inviare nulla fuori dal telefono. Non ci sono account, pubblicità, statistiche, rapporti di
arresto anomalo o tracciamenti. Ciò che legge resta sul telefono, nella memoria privata del
launcher, e viene cancellato quando lo disinstalli.

Il launcher installato da Google Play è quello descritto qui. Una build fatta dal codice sorgente,
o quella che arriva con una ROM, può fare due cose in più, solo se le consenti: vedi "Build che
non vengono da Google Play" più sotto.

## Che cosa legge il launcher sul telefono, e perché

- **Le tue app.** Nomi e icone delle app che si possono aprire, per mostrarle nella home e nella
  ricerca. Mentre un'app si installa, il suo nome, la sua icona e a che punto è, che Android dà
  all'app della home.
- **Le notifiche, solo se attivi l'accesso alle notifiche.** L'Hub raccoglie messaggi e notifiche
  in un unico elenco. Conserva una copia di ogni voce (app, mittente, titolo, testo e ora) nel
  database privato del launcher per il periodo scelto nelle impostazioni, 30 giorni se non lo
  cambi; le voci che contrassegni restano finché non le elimini. Con una voce conserva, nella
  stessa memoria privata, una piccola copia della foto del mittente e delle immagini portate
  dalla notifica (le immagini si possono disattivare), e ciò che hai scritto in risposta senza
  inviarlo. "Svuota l'Hub" nelle impostazioni cancella tutto in qualsiasi momento. Lì restano anche
  le parole e i nomi che scrivi come regole per ciò che va in Priorità, finché non elimini la
  regola; sono confrontati con i messaggi sul telefono. Quando rispondi
  dall'Hub, il launcher passa il testo all'app che ha pubblicato la notifica, attraverso il
  pulsante di risposta che quell'app mette a disposizione; è quell'app a inviarlo, secondo la sua
  informativa.
- **I contatti, solo se lo consenti.** Per trovare le persone nella ricerca e usarle in azioni
  come "chiama" o "messaggio", e nell'Hub per mostrare chi ha scritto con la sua foto, trattare i
  preferiti come mittenti prioritari ed elencare numeri e indirizzi nella loro scheda. Con una
  persona il launcher mostra anche le righe che altre app tengono in quel contatto (una chat in
  un'app di messaggi, per esempio); scegliendone una si apre in quell'app. I contatti vengono
  letti quando servono; il launcher non ne conserva una copia, tranne la piccola foto mostrata
  accanto a una voce dell'Hub, che viene eliminata insieme a quella voce.
- **Il calendario, solo se lo consenti.** Per mostrare gli appuntamenti dei prossimi giorni
  quando tiri giù la lista dell'Hub. Il calendario viene letto ogni volta che l'agenda si apre;
  non ne viene conservato nulla. Lì compare anche l'ora della prossima sveglia, che Android dà a
  qualsiasi app.
- **Il telefono, solo se lo consenti.** Per avviare una chiamata che hai chiesto con un'azione
  "chiama", quando "Chiama direttamente" è attivo. Altrimenti si apre il tastierino con il numero.
- **L'accesso ai dati di utilizzo, solo se lo concedi.** Per mostrare negli Active Frames le app
  aperte fuori dal launcher e, una sola volta, per far partire la pagina delle app più usate
  dalle app che il telefono dice di aver usato di più nell'ultimo mese. Viene letto sul telefono;
  di quel mese resta solo quali app venivano prima, nella memoria privata del launcher.
- **Le app che apri di più.** Per riempire la pagina delle app più usate, il launcher conta
  quante volte apri ogni app dalla home, dalla ricerca, dagli Active Frames e dall'Hub, e ricorda
  le app che hai fissato sulla pagina o che ne hai tolto. Resta nella memoria privata del
  launcher. "Dimentica gli avvii" nelle impostazioni azzera i conteggi, e con la pagina spenta
  non viene contato nulla.
- **Ciò che scegli nella ricerca.** Per mettere per primo quello che apri di solito, la ricerca
  ricorda quali risultati hai scelto, per quali lettere, e le ultime ricerche, comprese quelle
  fatte dentro l'Hub. Resta nella memoria
  privata del launcher; puoi svuotarla o disattivarla dalle impostazioni.
- **I widget.** Un widget di un'altra app che metti nella pagina dei widget è disegnato da
  quell'app; il launcher gli dà un posto e non legge ciò che mostra. I widget del launcher mostrano
  ciò che esso legge già quando lo hai consentito: i tuoi appuntamenti, i contatti preferiti, e il
  titolo e la copertina del brano in riproduzione (con l'accesso alle notifiche). Il livello della
  batteria, lo spazio e la memoria liberi che mostrano sono dati che Android dà a qualsiasi app.
  Finché il widget Energia è nella pagina, il launcher annota il livello della batteria una volta
  all'ora, ne conserva l'ultimo giorno nella sua memoria privata e lo cancella quando togli il
  widget. Ciò che scrivi in una nota, nelle cose da fare o come giorno di un conto alla rovescia è
  conservato insieme alla disposizione della home.
- **Il blocco dello schermo, solo se ne attivi il servizio.** Android lascia bloccare lo schermo a
  un'app qualsiasi solo tramite un servizio di accessibilità. Il launcher ne ha uno per l'azione
  "Blocca lo schermo", spento finché non lo attivi dalle impostazioni di Android. Non chiede ad
  Android nessun evento e non può leggere ciò che è sullo schermo: non legge, non conserva e non
  invia nulla, e blocca lo schermo solo quando lo chiede un gesto, un tasto o un angolo scelto da
  te.
- **Mostrarsi sopra le altre app, solo se attivi "Peek dalle altre app".** Android lascia allora che
  il launcher disegni sopra l'app che hai davanti. Disegna una breve linea sul bordo sinistro dello
  schermo e, quando la tiri, i conteggi dei non letti e l'Hub. Riceve solo i tocchi fatti su quella
  linea, o su ciò che hai tirato, e non può vedere cosa mostra l'app.
- **La disposizione della home e le impostazioni**, conservate nella memoria privata del launcher.
  "Salva in un file", nelle impostazioni, le scrive in un file nel posto che scegli, solo quando
  lo chiedi: quali app sono nella home e dove, le cartelle, le app fissate e nascoste, le
  impostazioni, come l'Hub tratta ciascuna app, e i widget del launcher con ciò che contengono,
  come il testo di una nota, le cose da fare e le persone che hai scelto. Se scegli una tua immagine come icona di
  un'app, il launcher ne conserva una piccola copia in quella memoria, e anche quella copia finisce
  nel file. Il file non contiene messaggi, notifiche, la cronologia delle ricerche né le tue regole
  per la Priorità. Il launcher non lo manda da nessuna parte; chi lo riceve da te può leggerlo.

## Build che non vengono da Google Play

Google Play non permette a un launcher di leggere il registro delle chiamate o gli SMS, quindi la
build pubblicata lì non li chiede e non può leggerli. Una build fatta dal codice sorgente, o
quella che arriva dentro una ROM, ha due cose in più che puoi attivare da Impostazioni del
launcher → Hub, ciascuna con la richiesta di permesso di Android:

- **Registro chiamate.** L'Hub mostra le tue chiamate, una riga per numero. Il registro viene
  letto sul telefono ogni volta che cambia; il launcher non ne conserva una copia. Ricorda solo
  quali righe hai letto, contrassegnato o tolto dall'Hub.
- **SMS.** L'Hub mostra le conversazioni SMS e la loro storia, lette dal telefono allo stesso
  modo e non copiate. Se rispondi a una di esse dall'Hub, il launcher chiede il permesso di
  inviare SMS e poi **invia la tua risposta come SMS**, attraverso il servizio di messaggi del
  telefono, al numero di quella conversazione. Parte come qualsiasi altro SMS, con il tuo
  operatore e al suo prezzo, e il telefono la registra fra i messaggi inviati. Il launcher invia
  un SMS solo quando ne scrivi uno e premi invio.

Una ROM può concedere questi permessi in anticipo; puoi revocarli dalle impostazioni di Android.

## Che cosa esce dal telefono

Nulla, attraverso il launcher installato da Google Play. Tre cose da sapere (e, per le altre
build, gli SMS che invii dall'Hub, descritti sopra):

- **Backup di Android.** Se il backup sull'account Google è attivo, Android può includere la
  disposizione della home e le impostazioni del launcher. Il database dell'Hub è escluso. Il
  backup è gestito da Android e da Google nel tuo account; lo sviluppatore non lo riceve mai.
- **Link e azioni.** Una ricerca sul web, il link a questa pagina o al codice sorgente si aprono
  nel browser, e azioni come chiamare o scrivere un messaggio aprono l'app che le esegue. Ciò che
  accade lì dipende da quelle app.
- **Le app che scegli per la ricerca.** Se attivi "Cerca nelle app" per un'app (un assistente, per
  esempio), scegliere la sua riga nella ricerca avvia quell'app con le parole che hai scritto. Il
  launcher non le manda da nessun'altra parte; che cosa ne fa l'app, e se le invia in rete,
  dipende da quell'app e dalla sua informativa.
- **Le risposte dall'Hub** le invia l'app di messaggistica che le riceve, come descritto sopra.

## Le tue scelte

Puoi disattivare in qualsiasi momento, dalle impostazioni di Android, l'accesso alle notifiche,
l'accesso ai dati di utilizzo, la possibilità di mostrarsi sopra le altre app, i contatti, il calendario e
il telefono, svuotare l'Hub dalle impostazioni del launcher, o disinstallarlo, il che cancella tutto ciò che ha salvato.

## Minori

Il launcher non è rivolto ai minori di 13 anni.

## Modifiche

Se questa informativa cambia, la nuova versione viene pubblicata in questa pagina con una nuova
data.

## Contatti

Lorenzo Giannoccaro, [lorenzo.giannoccaro998@gmail.com](mailto:lorenzo.giannoccaro998@gmail.com)
