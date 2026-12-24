# PakHub (`com.wawasan.hub`)

Native Android app of Restoran Wawasan: Kotlin and Jetpack Compose only, no WebView.
Owner: Noh. He works from a Pixel 7. Reply in casual Malay, short and blunt.

## Direction (23 Dec 2026)

- PakHub is the Android app for **admins and signed-in customers**, on par with Pu.
- Pu (`Nohkeyra/Pu`) stays for the web and iPhone. **Do not change Pu.** Read it as the reference for rules and screens.
- He likes PakHub because it is calm and well ordered. Ornament (Jawi, batik) belongs in headers and special moments, never behind lists or figures.
- 3D is welcome where it does a job (the kraft box and the paper bowl in the booking preview), not in order lists, prices, invoices or the calendar.

## Same as Pu, in native form (Noh, 23 Dec 2026)

- **The workflow of PakHub is the workflow of Pu.** Every setup, setting and function of Pu must exist in PakHub too, with the same steps, statuses and rules.
- The only exception is something that truly does not suit a native Android app. Write it with the reason in `docs/PELAN-NATIVE.md`, and tell Noh. Never leave a function out silently.
- When Pu gains or changes a function, add it to the status table in `docs/PELAN-NATIVE.md`.
- **Use what native Android offers** where it does the job better: widgets, notifications, fingerprint, swipe, long press, sharing, the back gesture. The function stays that of Pu; the form may be native.
- **Everything tidy and in order**: files, code, screens and documents. One place for each thing, no leftovers, no second way to do the same thing.

## Taste of Noh

- **Noh's latest request wins over any taste or design written here or in `docs/STANDARD-REKA-BENTUK.md`** (25 Dec 2026). When they conflict, say in one sentence what changes, do it the new way, and update these files, tests and approved pictures in the same work. Never use these files as a reason to refuse. This is about look and taste only: "Rules that must hold" below change only when he says so clearly.
- Simple screens. Show what is needed to choose or act; put the rest behind a tap or a long press.
- **Judge a page the way Noh does, before he has to** (25 Dec 2026). Ask first whether it needs to be a page at all: does its content fill the space it takes, or is a card, a sheet or a line enough? Then size it to its content, look for empty space, keep the place the person came from in sight, and only then polish. He asks "why is it this big?", not "how do I decorate it?".
- No sentences that explain how to use the app. People know how to use an app.
- No batik flower as a corner or header ornament: he had it removed (24 Dec 2026), too sweet for this app. The batik cloth stays where it is. At the foot of a page, on the navigation bar, runs his own story from edge to edge: tablet, packing, rider, venue (`storyFoot`, drawings he gave), one colour, faded, after the content and never behind it. No large faint batik behind content.
- The map differs from Pu on purpose (24 Dec 2026): 3D, charcoal in dark, cream in light, white roads; yellow or orange only for the rider.
- The look of 1.23.0 (24 Dec 2026): cards without borders, one gold panel per page for what counts, dishes that stand out of their cards, extra bold figures (`figure()`), one gold main button per page. Build new screens from `core/designsystem` (`PageHeader`, `BottomBar`, `WawasanField`, `WawasanSearch`, `WawasanChip`, `WawasanSegments`, `StatusWord`), not from Material's own fields and chips.
- **The design standard is `docs/STANDARD-REKA-BENTUK.md`** (24 Dec 2026): tokens, type, spacing, states, motion, accessibility, picture rules. Read it before any new screen or feature. Code, document and pictures change in one commit; `StandardTest` and `DesignGridTest` guard it.
- Whatever deletes or ends something asks first (`ConfirmDialog`, `isDanger`). Every failure says so with `ErrorNotice`, every finished change says it is done. Nothing fails in silence (24 Dec 2026).
- The customer gets no button to call or message the rider.
- Widgets keep the names and layout of Pu: Order! Order!, Respond, Set Price.
- Show him pictures of a visual change, in both themes.

## Work list, in order

1. One 3D kraft box in the booking preview: done, Noh approved it on his phone. The paper bowl for soupy dishes is built (1.14.0). The full table and the dining hall around it are built (1.20.0); he wants low blur, and camera, light and shadow that make sense.
2. **Parity with Pu**: the agreed list is built (1.13.0) and so are the small settings (1.21.0). Noh does not want touch sounds or an accent colour (24 Dec 2026).
3. **In-app update**: built (1.22.0). The build on `main` publishes the APK to the public repository `Nohkeyra/Wawasan-order` with the secret `APK_REPO_TOKEN`; the app reads its latest release. A version reaches phones only when `versionCode` and `versionName` go up. Write what is new in `release.json`, both languages, short and plain.
4. Noh uses it himself for a week or two.
5. **Offline-first and layers** (Room, outbox, Hilt, use cases): https://claude.ai/artifact/67EoeQwe4c6F3KRgpWMMsT. Not confirmed by Noh yet; the customer screens stay, unlike what an earlier draft proposed.

`docs/PELAN-NATIVE.md` holds the status of every function. Update it with each change.

## Rules that must hold

- **A bug is not finished because the usual case passes** (Noh, 24 Dec 2026). Also test what happens when the network drops, the app is closed, two devices act at once and the server answers late. Say plainly which of these is not covered. `CalendarNotesTest` shows how.
- The app talks to the **production server and real orders**. Never bill, e-mail, order or change data as a test.
- All writes go through the server API. The only exception is the user's own `users/{uid}` profile document.
- RW and QT numbers, totals on invoices and official PDFs come from the server only.
- A resend repeats the same request with the same idempotency key.
- Rules copied from Pu are tested against Pu's own answers (`BookingPolicyTest`, `DomainTest`). Copy the test data again when Pu's rule changes.
- Every text exists in `values` (English) and `values-ms`. No developer words on screen; `plainWords` in `ScreensTest` checks this.
- Do not touch `signingConfigs`. The key lives in the `DEBUG_KEYSTORE_BASE64` secret. Never ask for it or print it.
- minSdk 24: no `java.time`.
- Wrap contexts with `LocalizedContext`, never with a bare configuration context. Google sign-in and permissions break without the activity.

## Build and test

- `./gradlew :app:testDebugUnitTest :app:assembleDaily`. `daily` is the APK people install: same key as debug, not debuggable.
- GitHub Actions builds every pull request and `main`, about 9 minutes. The APK is the artifact `pakhub-apk`.
- Pull requests also run the APK on an emulator (`tools/emulator_smoke.py`) as a guest.
- `ScreensTest` writes pictures to `app/build/screens`. Look at them after a visual change.
- Every screen is compared with its approved picture in `app/src/test/screens` and read as TalkBack reads it (`looks/`). A new picture becomes the reference only after Noh agreed to "before | now"; the steps and the log are in section 8 of the design standard.
- `ButtonsTest` presses the buttons of the whole app against an offline server. Add every new button.

## Skills

`.claude/skills` holds Android skills for this repository; its README says where each comes from. Use the one that fits the work.

## Never tested on a real phone

Google sign-in, notifications, fingerprint lock, rider GPS, map, widget and real billing. Do not report these as working until Noh confirms.
