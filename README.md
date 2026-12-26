# 珈 Coffee

A coffee bean log for the Mudita Kompakt, in the style of the tea app: each bag you
drink, where it is from, its altitude, and how you brew it (water temperature, grind,
dose, ratio, time).

- **Add from a link.** Press **+ Add**, paste the coffee's page and press **Fetch**,
  or share the page from the browser and pick **Add to Coffee**. The app reads the
  name, roaster, origin, region, altitude, process, variety, producer, roast and
  tasting notes it can find, fills only empty fields, and tells you what the page
  did not say. Check the fields before saving.
- **Getting around**: three tabs at the bottom, Beans · Profile · Settings. The volume keys
  turn the page on every screen (Settings can switch that off). No animations, for e-ink.
- **A coffee's screen** has the coffee's name at the top, then sections you open and close:
  My recipe and Brews start open, The bag and The bean start closed and show a one-line summary.
  The app remembers which you keep open. **+ Log a brew** stays at the bottom of the screen.
- **Your recipe** sits at the top of each coffee's screen, for reading at the kettle.
  Choose the method from a grid of tiles (espresso, pour-over, AeroPress, French press, moka pot, cold brew)
  and the form shows what that method needs: for espresso the coffee in, the yield in
  the cup and the shot time; for pour-over the bloom and the pours; for cold brew the
  steep time in hours, and so on. Coffee, ratio and yield stay in step: 17 g at 1:2
  fills in 34 g.
- **Espresso, classic or soup**: Shot style sets which advice you get. Classic aims for about 1:2
  in 25–30 s. Soup is a coarse, fast shot with hardly any pressure, for lighter roasts: the app
  compares each shot with the one before (same coffee and yield) and tells you to grind coarser
  until it gets no faster, then finer until the time just starts to rise, and only then to change
  the ratio. It shows the flow in g/s, and says so when the beans had under 7 days' rest. For this
  the grind has to be one number ("14", "22 clicks"), where higher is coarser; time the shot from
  the first drops and put the preinfusion in its own field.
- **Espresso, after Cameron et al. 2020** (doi.org/10.1016/j.matt.2019.12.019): a sour shot that ran
  long is told to grind coarser first, as the puck is probably clogged, and to lower the pressure
  if it can. A shot that tasted right can be tried with a quarter less coffee, ground much
  coarser. With a refractometer, fill in TDS and the app works out the extraction (17–23% is usual).
- **Brew log**: press **+ Log a brew** on a coffee each time you make it. It starts
  from your last brew, dated today; change what you did differently, tap the stars and add a
  note. The coffee's screen lists your brews by day, newest first; tap one to see or
  change it. The first brew also dates the day the bag was opened.
- **The bag**: its size and price, the day you opened it and the day it ran out.
  Each coffee shows how long the bag lasted and about how many grams a day you drank.
  **Add another bag of this coffee** starts a fresh bag with the same details.
- **Profile**: after 5 different coffees (more bags of one coffee count once), a profile of
  your taste: where your coffee grows (countries, continents, altitude), your flavours from the
  roasters' tasting notes (fruity, floral, sweet, nutty…), what you drink against what you like
  (from your ratings), process, roast and variety, how you brew and where your cups land on the
  taste compass, a one-line summary, and what to try next. Worked out on the phone.
  The Profile tab also shows how much coffee you bought this year and in all, what it cost,
  how long a bag lasts on average and how much you drink a day.
- **Filter** by roast, and tick Show finished bags to see those too. **Search** looks through
  everything.
- **The look**: one black button per screen for the main thing to do; square tiles to choose;
  checkboxes for on and off; rows ending in › go somewhere (↗ leaves the app); Delete is dashed,
  at the very end, and always asks first.
- **Backup folder**: choose a folder once (Settings › Backup) and the app keeps
  `coffee-beans.json` there, updated after every change, so your beans survive even
  removing the app. It can also bring beans in from that file, or send the list as text.

## Brews from Two Tone

The Two Tone launcher writes the brews it logs to `coffee-brews.json` in the backup folder.
Coffee reads that file (it never writes it) whenever the app opens, or from Settings › Two Tone, and adds
each brew to its coffee's log: matched by `beanId`, else by `beanName`; `date` sets the day,
`time` the time of day. In `coffee-beans.json` such a brew has the id `tt-<its Two Tone id>`,
`"source": "Two Tone"` and `"sourceId": "<its Two Tone id>"`, so Two Tone can tell which of
its brews Coffee already has. A brew you change in Coffee keeps your change; a brew you
delete in Coffee is not brought in again.

Everything stays on the phone. The only network use is fetching a page you asked for.

## Two Tone

Coffee shares its beans and brews with the Two Tone launcher directly, as Music Wheel and Two
Tone share playlists: Two Tone reads and saves through Coffee's link (`app.kohi.share`), so
there is one coffee log in both apps, with nothing to sync. Only apps signed with the Coffee
or the Two Tone key may use the link (see `res/values/partners.xml`). Two Tone's coffee section
uses the same code as Coffee for the brew methods, the advice and the taste compass: `Bean`,
`Brew`, `Methods`, `Advice` and `Taste` are in both repositories (package `app.kohi`); change
both copies together.

Install the newest Coffee before the newest Two Tone, so Android lets Two Tone use the link.

## Building

GitHub builds it: every change pushed to this repository runs `.github/workflows/build.yml`,
which publishes `coffee.apk` as the latest release (from another branch than main, as a
pre-release to try first):

    https://github.com/<you>/<repo>/releases/latest/download/coffee.apk

On a computer with the Android SDK and Gradle 8.9: `gradle assembleRelease`.

The signing key in `signing/` is there so every build installs over the previous one
without losing your beans. It is only for this personal app.
