# PakHub (`com.wawasan.hub`)

**PakHub is the name of the repository only. The app and its APK are called Wawasan✘Order** (`Wawasan-Order.apk`), so nothing a user sees says PakHub.

Native Android app of Restoran Wawasan: Kotlin and Jetpack Compose only, no WebView.
Owner: Noh. He works from a Pixel 7. Reply in casual Malay, short and blunt.

## Direction (23 Dec 2026)

- PakHub is the Android app for **admins and signed-in customers**, on par with Pu.
- Pu (`Nohkeyra/Pu`) stays for the web and iPhone. **Do not change Pu.** Read it as the reference for rules and screens.
- He likes PakHub because it is calm and well ordered.

## Same as Pu, in native form (Noh, 23 Dec 2026)

- **The workflow of PakHub is the workflow of Pu.** Every setup, setting and function of Pu must exist in PakHub too, with the same steps, statuses and rules.
- The only exception is something that truly does not suit a native Android app. Write it with the reason in `docs/PELAN-NATIVE.md`, and tell Noh. Never leave a function out silently.
- When Pu gains or changes a function, add it to the status table in `docs/PELAN-NATIVE.md`.
- **Use what native Android offers** where it does the job better: widgets, notifications, fingerprint, swipe, long press, sharing, the back gesture. The function stays that of Pu; the form may be native.
- **Everything tidy and in order**: files, code, screens and documents. One place for each thing, no leftovers, no second way to do the same thing.

## How Noh works and judges (lasting)

These hold for every version, whatever the app looks like at the time.

- **Judge a page the way Noh does, before he has to.** Ask first whether it needs to be a page at all: does its content fill the space it takes, or is a card, a sheet or a line enough? Then size it to its content, look for empty space, keep the place the person came from in sight, and only then polish. He asks "why is it this big?", not "how do I decorate it?".
- Simple screens. Show what is needed to choose or act; put the rest behind a tap or a long press.
- No sentences that explain how to use the app. People know how to use an app.
- Decoration never makes words or figures harder to read, and says nothing that is not true (no invented ratings, numbers or people).
- Whatever deletes or ends something asks first (`ConfirmDialog`, `isDanger`). Every failure says so with `ErrorNotice`, every finished change says it is done. Nothing fails in silence.
- Show him an example picture, in both themes, before building a visual change. Build after he agrees.
- The customer gets no button to call or message the rider.
- The three widgets keep the names and functions of Pu: Order! Order!, Respond, Set Price.

## Changing the look (25 Dec 2026)

- **The look is free to change.** Colours, ornament, card shapes, layout, type and motion as they are today are a record in `docs/STANDARD-REKA-BENTUK.md`, not a condition. Noh's latest request wins. Never use the record, an approved picture or a failing picture test as a reason to refuse, to soften a request or to steer it back to the old look. Suggest something better than the record when you see it.
- **"Kemaskan"** (tidy): the layout stays, the details get better.
- **"Redesign"**, or when he asks for something new or says it looks old, plain or the same: start from the job of the page, not from its present look or components. Show **three pictures whose layouts really differ**, at least one of them bold. Put each beside the present page first: if it looks more or less the same, it is not a redesign and is not shown. New components are welcome.
- Not clear which of the two he means: treat it as a redesign.
- After he chooses: say in one sentence what changes, then change code, record, tests and pictures in the same work, so the next session does not bring the old look back.
- What he had removed (listed in the record) does not come back by itself. He may ask for it again at any time.
- A redesign changes the look only. The section above and "Rules that must hold" stay.

## Work list, in order

1. Order preview: one card for each chosen dish, coming apart in 3D (1.26.2). It replaced the kraft box, the paper bowl, the table and the hall at Noh's request.
2. **Parity with Pu**: the agreed list is built (1.13.0) and so are the small settings (1.21.0).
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
- Do not touch `signingConfigs`. The release key and its passwords live in GitHub secrets (`RELEASE_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`). Never ask for them or print them.
- minSdk 24: no `java.time`.
- Wrap contexts with `LocalizedContext`, never with a bare configuration context. Google sign-in and permissions break without the activity.

## Build and test

- `./gradlew :app:testDebugUnitTest :app:assembleDaily`. The APK people install is the `release` build; `daily` is the same build with the debug key, for the emulator and a test phone.
- GitHub Actions builds every pull request and `main`. The APK (`build-apk`, artifact `pakhub-apk`), the unit tests (`unit-tests`) and the order test (`order-flow`) run side by side, then the emulator uses the APK. Publishing needs all four.
- **Noh pays nothing for GitHub.** The repository is public, so Actions minutes are free. Still test here first (it is faster), and never propose a paid limit.
- **The app runs in the container itself** (`tools/emulator.sh`, then `tools/emulator_smoke.py`): slow, but free and with real pictures. Try a change there before GitHub sees it.
- On GitHub the emulator runs on every build. The quick run (`tools/emulator_smoke.py --quick`) gates the release: if the app does not open, nothing is published. The full run (20 minutes more: dishes, maps, turned phone) runs with the label `uji-penuh` added before the push, or by hand; every version with a new screen or flow gets it first.
- `ScreensTest` writes pictures to `app/build/screens`. Look at them after a visual change.
- **A dish comes apart only into ingredients that look like the real thing** (Noh, 25 Dec 2026). Compare each one with photos of it before building. What another ingredient covers is not made up: ask Noh for a picture of the ingredient by itself.
- Components live in `core/designsystem`; use or extend them there, not copies in a screen. `StandardTest` and `DesignGridTest` compare them with the record.
- Every screen is compared with its approved picture in `app/src/test/screens` and read as TalkBack reads it (`looks/`). A picture that differs only warns and never holds a release (Noh, 25 Dec 2026: "Ya, amaran sahaja"); read the warnings on the run before merging. A new picture becomes the reference after Noh agreed to the look; the steps and the log are in section 8 of the design standard.
- `ButtonsTest` presses the buttons of the whole app against an offline server. Add every new button.

## Skills

`.claude/skills` holds Android skills for this repository; its README says where each comes from. Use the one that fits the work.

## Never tested on a real phone

Google sign-in, notifications, fingerprint lock, rider GPS, map, widget and real billing. Do not report these as working until Noh confirms.
