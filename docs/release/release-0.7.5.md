# Release 0.7.5: a search handed to apps, the search on a swipe down, the Hub's piles

Version code 70500, version name 0.7.5, for the "Closed testing - Alpha" track. Three things one
tester wrote in the same evening: a notification of Reddit that showed as unread in the Hub after
it had been read, the search handed to apps such as ChatGPT and Gemini (as the Quick Search
launcher does), and the search bar on a swipe down.

## Status

Built and checked on the emulators on 19 December 2026; pushed to GitHub, uploaded to "Closed
testing - Alpha" and sent for review on 20 December (it takes the place of 70400, which by then
was approved and available to the testers). The only message of the Console was the usual one
about the missing deobfuscation file. It was not in a ROM and not on a phone then, and
bb2droid's `main` pinned 0.7.2.

Approved and available to the testers the same day (20 December, 01:39 in the Console); 0.7.6
was sent in its place later that day. Since 20 December it is also the launcher of the ROM
bb2droid 0.3.3-testkeys (pinned at `6a7c7f7`), which ran on the Classic.

## What changed from 0.7.4

- **A search handed to apps.** Settings, Home, Search, "Search in apps" lists the apps on the
  phone that take words from another app; the ones turned on get a line each among the results,
  with their icon: "Gemini: how tall is everest".
  - The lines stand in the Web card after the web search, or before it with the switch "Before
    the web search": then Enter on a question that finds nothing else goes to the first app.
  - An app's name typed first sends the words straight there, as a keyword does: `gemini how
    tall is everest` has that app as its first result.
  - The words reach an app in the way the app itself declares to the system, the first of: a
    web search (`ACTION_WEB_SEARCH`), a search of its own (`ACTION_SEARCH`), text shared with it
    (`ACTION_SEND`, `text/plain`), text picked out for it (`ACTION_PROCESS_TEXT`). An assistant
    usually takes shared text and shows it ready to send; a browser takes a web search. An app
    that declares none of them is not in the list.
  - Asked a second time, the app gets the new words: it is started so that it cannot just come
    back to the front as it was.
  - The launcher still has no network permission. It starts the app with the words; what the
    app does with them is the app's.
- **The search on a swipe down.** "Swipe down on the home" (Settings, Home) has a third choice
  beside the notifications and the quick settings: the search, with the on-screen keyboard.
- **Hub: a pile no longer marks words already read.** Three or more plain notifications of one
  app on the same day are gathered in one row, which is marked unread while any of them is. The
  row showed the words of the newest one, read or not: after reading the newest, its words stayed
  there with the unread mark, because older ones were still unread. The row now shows the newest
  unread one.
- **Hub: a notification posted again is the same row.** An app that posts again a notification
  that had gone, with the same words and the same time but under another id, made a second row,
  unread. It is now the row that was there, and stays read.
- **Typing after the search was closed with a touch.** With the search closed by a touch outside
  it (or by Home after a touch), the keys typed next did not start a new search: the keyboard
  still took them for the field that had gone, and on a phone that shows the on-screen keyboard
  it came up over the home. The field now tells the keyboard it is done when the search closes.

## The Reddit notification

Reddit could not be installed on the emulators, so what its notifications do was not seen. The
pile is what fits the report best: Reddit sends several notifications a day, they are gathered
from the third on, and "a notification I have read still shows as unread" is what the row looked
like. If it happens again with 0.7.5, the Diagnostics page (Settings, Hub) says what the Hub
understood of Reddit's notifications, without any of their text.

## For Google Play

- No new permission and nothing new in the manifest: `aapt2 dump permissions` on the release APK
  lists the same ten as 0.7.4. The apps that take words are found among those the launcher
  already sees (the ones with an icon on the home).
- The privacy text gains a sentence on the apps chosen for the search (`docs/privacy.md`,
  `docs/it/privacy.md`).
- The store listing was left as 0.7.1 made it.

## For a ROM

- Nothing to change in the build files.

## Release notes

On Google Play a tester may come from 0.3.0 as well as from 0.7.4, so the notes sent there cover
everything since 0.3.0:

```
<en-US>
A bigger Hub, a search that answers, widgets, work apps.
• Hub: drag a row for Later, Flag and Delete; priority; pictures, links and codes
• Search: sums, measures and dates; hand a search to an assistant or another app
• Swipe down on the home for the search, if you like
• Widgets: a page after your apps
• Work profile apps
• Hold an Active Frame to pin its app
• Hide the status bar
• "Add to Home screen" from a browser
• Your phone's font
</en-US>
<it-IT>
Un Hub più grande, una ricerca che risponde, i widget, le app di lavoro.
• Hub: trascina una riga per Più tardi, Contrassegna ed Elimina; priorità; immagini, link e codici
• Ricerca: calcoli, misure e date; passala a un assistente o a un'altra app
• Ricerca anche scorrendo in basso sulla home
• Widget: una pagina dopo le app
• Le app di lavoro
• Tieni premuto un Active Frame per fissare l'app
• La barra di stato si può nascondere
• Le scorciatoie dei browser
• Il carattere del telefono
</it-IT>
```

For a release that follows 0.7.4, English:

```
Search in your apps, and a Hub fix.
• Settings, Home, Search in apps: hand what you type to an assistant or another app. Type its name first to go straight there
• Swipe down on the home can open the search
• Hub: a group of notifications no longer shows one you have read as unread
• Typing on the home after closing the search with a touch starts a search again
```

Italian:

```
La ricerca nelle tue app, e una correzione all'Hub.
• Impostazioni, Home, Cerca nelle app: passa ciò che scrivi a un assistente o a un'altra app. Scrivi prima il suo nome per andarci subito
• Scorrendo in basso sulla home si può aprire la ricerca
• Hub: un gruppo di notifiche non mostra più come non letta una che hai letto
• Scrivere sulla home dopo aver chiuso la ricerca con un tocco riapre la ricerca
```

## How it was checked

The two demo apps take words the way real apps do (`demoapp`, activity `Ask`): Chat as shared
text and as picked-out text, Mail with a search of its own declared without the default category
(as most apps declare it) and as shared text. Each shows and logs what it got and how.

- Tall Android 16 emulator: the list of apps in the settings (the demo apps, Chrome, Contacts,
  Drive, Gmail, Google, Messages among them), two turned on, their lines after the web search and
  before it, Chat reached as shared text and Mail by its own search (chosen over shared text),
  two questions in a row to the same app (both arrived), `chat …` typed first, the line in the
  help. The swipe down with each of the three choices. Four notifications of one app, the newest
  read: the pile shows the newest unread one. The same notification posted again under another
  tag with its time (same row, read) and with a new time (a new row, unread).
- The typing after a touch: before the fix, the search closed with a touch and then two keys
  typed gave no search and the keyboard over the home, every time; after it, the search.
- Square Android 11 emulator, launcher signed as a system app: the same from the settings (swipe
  down set to the search, the two apps turned on), both apps reached, the typing after a touch.
- `tools/hub-check.sh` (with the new case of the notification posted twice) and
  `tools/hub-check.sh phone`; `tools/search-check.sh`; the builds (`assembleDebug`,
  `assemblePreview`, `bundleRelease`, `assembleRelease`), the Android 11 SDK check and `aapt2 dump
  permissions` on the release APK.

## Not checked

- **ChatGPT, Gemini and any other real assistant, and a phone.** They cannot be installed on the
  emulators. What is known comes from the source of Quick Search (see the README's credits): it
  hands a search to Gemini and to Claude as shared text, which is one of the ways taken here, and
  opens ChatGPT through the address `https://chatgpt.com/?prompt=%s`. Whether ChatGPT's app also
  takes shared text was not seen: if it does not, it is not in the list, and a keyword with that
  address (Settings, Home, Keywords) is the way to it.
- Which way an app answers to is chosen by the launcher, the same order for every app; there is
  no setting to change it for one app.
- An app in a work profile is not offered.
- Reddit itself (see above), and the typing after a touch on a phone with a keyboard.
- A pile whose newest unread entry is much older than its newest one shows the time of the newest.
