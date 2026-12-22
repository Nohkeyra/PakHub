# PakHub (`com.wawasan.hub`)

Native Android app of Restoran Wawasan: Kotlin and Jetpack Compose only, no WebView.
Owner: Noh. He works from a Pixel 7. Reply in casual Malay, short and blunt.

## Direction (23 Dec 2026)

- PakHub is the Android app for **admins and signed-in customers**, on par with Pu.
- Pu (`Nohkeyra/Pu`) stays for the web and iPhone. **Do not change Pu.** Read it as the reference for rules and screens.
- He likes PakHub because it is calm and well ordered. Ornament (Jawi, batik) belongs in headers and special moments, never behind lists or figures.
- 3D is welcome where it does a job (the kraft box in the booking preview), not in order lists, prices, invoices or the calendar.

## Work list, in order

1. **One 3D kraft box** in the booking preview: turn with a finger, open and close, chosen dish inside. Reference: `KraftLunchBox3D.tsx` in Pu, which builds its geometry in code. Candidate library: SceneView (Filament). Stop there and let Noh judge smoothness and battery on his phone before building the full table scene.
2. **Parity with Pu:** saved delivery locations; notification preferences; several invoices in one PDF; privacy policy; booking conflicts; sending several orders at once (OTW); invoice revisions; repair pictures and reset the menu; retry failed jobs.
3. **In-app update.** The server's `/api/app-version` describes Pu's APK, and this repository is private, so customers cannot download from its Actions page. Decide with Noh where the APK is hosted.
4. Noh uses it himself for a week or two.
5. **Offline-first and layers** (Room, outbox, Hilt, use cases): https://claude.ai/artifact/67EoeQwe4c6F3KRgpWMMsT. Not confirmed by Noh yet; the customer screens stay, unlike what an earlier draft proposed.

`docs/PELAN-NATIVE.md` holds the status of every function. Update it with each change.

## Rules that must hold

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
- `ButtonsTest` presses the buttons of the whole app against an offline server. Add every new button.

## Never tested on a real phone

Google sign-in, notifications, fingerprint lock, rider GPS, map, widget and real billing. Do not report these as working until Noh confirms.
