# Dialer: rules for working in this project

A personal Android phone app (dialer + contacts) for one phone. It is sideloaded and never goes
on the Play Store. Background: `Idea discussion.md`. Where it differs from the owner's later
instructions, the later instructions win.

## Owner's rules (always)

- **Never commit or push.** The owner makes every git commit.
- **Never list Claude as an author, contributor or co-author anywhere**: commits, files, docs, about screens.
- **Never log, print, screenshot-share or send contacts, numbers or call history.** No `Log.d` with
  a number or name, not even in debug builds. Debug screenshots of real data stay on this machine.
- **No ads, analytics or network.** Never add the `INTERNET` permission or any SDK that phones home.
- **Libraries:** AndroidX / Google libraries and JUnit may be added freely. **Ask before any other
  library**, including image loaders, DI frameworks, and Kotlin-serialization plugins.
- **Emergency calls always go through the system.** Never intercept, block, reroute or delay them.
  Never place a test call to an emergency number (112, 100, 101, 102, 108, 911, …).
- Work in phases. Stop after each phase, tell the owner what to test on the phone, and wait for an OK.
- Check current official Android docs for Telecom, RoleManager, notifications and InCallService
  before writing that code. Don't rely on memory.

## Target device

Samsung Galaxy F62 (SM-E625F), Android 13 / API 33, One UI 5.1, not rooted, 2 SIM slots (one
SIM in), 1080 × 2400 at 450 dpi (about 384 × 853 dp), **3-button navigation**. `minSdk = 33`.
adb: `C:\Users\ayank\AppData\Local\Android\Sdk\platform-tools\adb.exe` (not on PATH).

## Build

```sh
export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"   # JBR 25
./gradlew assembleDebug testDebugUnitTest lintDebug               # must all pass with no warnings
```

**Firebase App Distribution** (owner's request, 2026-12-29): project `dialer-a52dc6` ("Dialer"),
Android app `1:345422246045:android:6d52962243d5c3d111e474`. Upload only, with the Firebase CLI:
`./distribute.sh "release notes"` (builds the release APK; testers = the CLI's logged-in account
unless `DIALER_TESTERS` is set). `./distribute.sh --no-recorder "notes"` uploads the **`noRecorder` build type**: release without
call recording, for other phones, because Play Protect blocks downloaded apps with an accessibility service
(`BuildConfig.RECORDING = false`; `app/src/noRecorder/AndroidManifest.xml` removes the recorder's
permissions, services and screens; it never touches saved recordings). The F62 keeps the full release.
Check both with `assembleNoRecorder lintNoRecorder` too. **Never add a Firebase SDK, google-services.json or the
App Distribution Gradle plugin**: the app stays without INTERNET. Uploading is outward-facing: run it
only when the owner asks, bump `versionCode` first, and never put names, numbers or tester emails in
release notes or in the repo. Release builds are signed with the debug key
(`~/.android/debug.keystore`), the same as debug builds, so either installs over the other and keeps
the dialer role and recordings. Losing that key means uninstalling, which deletes the recordings.

AGP 9.5.3 (built-in Kotlin, no `kotlin-android` plugin), Gradle 9.9.4, Kotlin 2.5.0,
Compose BOM 2026.12.00, compileSdk 37.2, targetSdk 37. Versions live only in
`gradle/libs.versions.toml`. Lint must report "No issues found"; fix findings, don't baseline them.

## Project structure

One `app` module, MVVM with `StateFlow`, Navigation Compose, manual DI. No Room unless something
can't live in the system contacts or call log.

```
app/src/main/java/com/ayan/dialer/
  MainActivity.kt            edge-to-edge, transparent bars, hosts DialerRoot
  AppContainer.kt            one instance of every repository + CallStateHolder (DialerApp.container)
  model/Models.kt            Contact, CallLogEntry, CallDirection
  domain/                    pure Kotlin, unit-tested: T9, PhoneFormat, Grouping, ContactHistory,
                             SimPreference (number → contact for the per-contact SIM)
  call/                      CallState + CallReducer (pure: Telecom snapshots → screen state),
                             CallStateHolder (the ONE call state), DialerInCallService (Telecom),
                             CallActions (+ router), CallNotifications (+ CallActionReceiver),
                             CallerText (names for withheld numbers, conferences, unknown callers),
                             PhoneCallLauncher (placeCall, else hand-off), DialerRole,
                             SampleCallDriver (debug only: pretend call, long-press "Keypad")
  data/Repositories.kt       ContactsRepository, CallLogRepository interfaces
  data/android/              ContactsContract / CallLog repositories, Sims (call-capable SIMs,
                             "SIM 1/2" by slot), BlockedNumbers (BlockedNumberContract, default dialer only)
  system/SystemApps.kt       hand-off intents: SMS (smsto:), add / edit contact, blocked-numbers list
  data/sample/SampleData.kt  phase 1 only; after phase 2, sample data is for @Preview only
  ui/DialerRoot.kt           setup, Backdrop + NavHost (tabs, contact/{id}, number/{number}) + TabBar
                             + "Return to call"; message / add contact hand off via SystemApps
  ui/call/CallActivity.kt    call screens in their own task, over the lock screen, proximity screen-off
  ui/theme/                  tokens: Color, Type, Dimens (+Radii), Glass (brushes), Theme, Previews
                             (ScreenPreview(light) for @Preview)
  ui/components/             shared components (see below)
  ui/<feature>/              <Feature>Screen.kt (stateless) + <Feature>ViewModel.kt
  ui/settings/               Settings and its pages
  ui/island/                 the call island over other apps (CallIsland window, IslandContent)
  ui/recordings/             "Call recording" screen (setup + all recordings), RecordingRow, RecordingPlayer
app/src/test/java/...        JUnit tests for domain/ and call/
recorder/                    :recorder library (call recording, kept separate so it is easy to remove):
                             CallRecorder (state, setup, files), RecordingService (microphone FGS:
                             AudioRecord → VoiceLeveler → AacFileWriter, MediaCodec + MediaMuxer),
                             RecorderAccessibilityService (does nothing; Android only lets apps with
                             an accessibility service on record during a call), RecordingNames
app/src/debug/...            DesignPreviewActivity: screen gallery with sample data (debug builds only)
```

- Screens are **stateless**: they take a `UiState` and lambdas. ViewModels expose
  `StateFlow<UiState>` built with `combine(...).stateIn(WhileSubscribed(5_000))`.
- **Call state lives only in `CallStateHolder`.** `DialerInCallService` turns Telecom's calls into
  `CallEvent.Sync(CallSnapshot, AudioSnapshot)`; the UI only reads the state and sends
  `CallActions`. Add new call behaviour to `CallReducer` with a unit test first.
- **Telecom rules:** place every call with `TelecomManager.placeCall` when Dialer holds the dialer
  role (emergency numbers included; never check, change or delay a number), otherwise hand off
  with ACTION_DIAL. Telecom plays the ringtone (no `IN_CALL_SERVICE_RINGING`). Incoming calls use a
  CallStyle notification with a full-screen intent; ongoing calls a plain ongoing notification.
  Audio uses `CallAudioState` below API 34 and `CallEndpoint` from 34. The list of endpoints only comes when it
  changes, so on received calls it can be missing: then `CallAudioState` / `setAudioRoute` are used (`audioFrom`, 0.15.4). Nothing about a call is logged.
- **Edge cases (phase 5):** withheld numbers keep why (`HiddenNumber`: private / unknown / payphone);
  call waiting shows "On a call with …" and "End call and answer" (answers only after the first call
  has really disconnected); calls inside a conference (`call.parent != null`) are hidden behind the
  conference call; Merge shows when Telecom offers it. The "ended" moment is cleared by
  `CallStateHolder` on the app scope (not the service, which Telecom may unbind at once); when the
  service is destroyed mid-call the state resets (`CallEvent.Reset`). After a restart Telecom binds
  again and `onCallAdded` rebuilds everything; `CallActivity` waits 2 s for that before closing.
  Incoming calls open the call screen directly when the full-screen notification can't ring
  (notifications or the "Incoming calls" category off, or no full-screen permission on 34+).
- **CNAP (0.11.2):** the network's caller name (`Details.callerDisplayName`) is re-read on every
  `onDetailsChanged`, since it can arrive after ringing starts (`CallParty.withNetworkName`, unit-tested).
  A saved contact's name always wins. Otherwise the call screens and notification say "Name from
  network" (`isNamedByNetwork`). It is never stored; Recents shows the number (owner's choice).
- **Operator video calls, ViLTE (0.12.0, owner's request; on Airtel video starts, then the network side drops it to voice in about 1 s, in Google Phone too):** `CallVideo` (pure
  state) + `VideoRules` (unit-tested), `VideoLink` (one per Telecom call: `InCallService.VideoCall`, camera,
  surfaces, upgrade requests), `ui/call/VideoCallScreen.kt`. The phone's calling system opens the camera and
  codes the video; Dialer only passes a camera id and surfaces, and needs CAMERA (asked for on first use).
  The camera is on only while the call sends video and `CallActivity` is showing; "Stop video" turns it off at
  once. Never turn it on without a tap: a request from the other side always asks, and Answer is always voice.
  "Video call" on the details screen shows only when a SIM reports `CAPABILITY_VIDEO_CALLING`; never for
  emergency numbers.
- **Settings (0.14.0, owner's request, laid out like Google Phone's):** gear beside each tab's title →
  `ui/settings/SettingsScreen.kt` (`SettingsPage`, `SettingsLinks`), stored as `AppSettings` in `AppPrefs.settings`
  (a StateFlow; defaults = how the app worked before). Accessibility, blocked numbers, calling accounts, voicemail
  and phone sounds hand off to the phone's pages. Not possible offline: a spam list; not built: assisted dialling.
  "Flip to silence" (`FlipRule`, unit-tested; sensor on only while ringing) and "Caller ID announcement"
  (`CallAnnouncer`: offline voices only, silent with the ringer off or DND) run in `DialerInCallService` and need
  the default-phone-app role. The Contacts order and name format are `NameOrder` (unit-tested).
- **Call island (0.15.0, two styles since 0.15.1, owner's request):** `AppSettings.island` = Off (default) / Pill / Chip.
  An app can't move the status bar's icons; only the system can, which is why there are two.
  **Pill:** `ui/island/CallIsland.kt` (one overlay window, app-scoped, in `AppContainer`) + `IslandContent.kt` (pill and
  card) + `call/IslandRule.kt` (pure, unit-tested). Needs `SYSTEM_ALERT_WINDOW`, allowed by the owner. A narrow drop (48 dp):
  hole in its top, timer below the status bar. Not beside the hole: notification and network icons reach it (seen on the OnePlus). Tap = call screen, hold = card with Mute, Speaker, End call. Shows while
  dialling or on a call, in portrait, when `CallActivity` isn't showing; never while ringing. It shows the timer, never a
  name. The status bar is drawn above it and keeps its own touches, so its window reaches 28 dp below the bar for taps.
  When on, it replaces "Return to call". Android's Settings hides all overlays: test over another app (Calculator).
  uiautomator can't see it: tap by position. Android 15+ needs "Allow restricted settings" for a sideloaded app.
  **Chip:** the ongoing notification becomes `CallStyle.forOngoingCall` + a promoted "Live Update" request (Android 16), and
  the phone draws the chip and moves its icons (seen on the F62). That style needs a full-screen intent (or a foreground
  service); the quiet channel never launches it. Try it without a call: `DesignPreviewActivity --es screen chip`, then
  Home; `chip_off` removes it.
- **Slide to answer (0.13.0, owner's request):** `AnswerSlider` replaced the incoming Decline and Answer
  buttons: right answers, left declines, only from the handle and past `SlideRule.TRIGGER` (unit-tested);
  a tap only nudges. TalkBack gets two ordinary buttons. "Answer with video" is a choice the slide then uses;
  Block and "End call and answer" need a second tap (`ConfirmButton`). One-tap Decline / Answer is only the
  owner's choice in Settings > Incoming call gesture; the slider stays the default.
- **Pocket mode and call vibration (0.10.0):** `CallState.screenOffWhenCovered` says when `CallActivity`
  holds the proximity wake lock: earpiece calls, and while ringing (it keeps ringing; only the screen
  and touches go off). After an unanswered ring the lock is released at once, because waiting for "not covered" keeps
  the phone awake in a pocket. `BuzzRule` (pure, unit-tested) picks one buzz on connect, two on end,
  none for a missed call; `CallStateHolder.onChange` feeds it and `CallVibrator` plays it with
  `USAGE_NOTIFICATION`, which Android requires for vibrating from the background.
- **Call recording:** `VOICE_CALL` / uplink / downlink need `CAPTURE_AUDIO_OUTPUT` (system
  only), so the recorder records the microphone with `VOICE_RECOGNITION` (on the F62 it captures both
  voices; tested 2026-12-28) and relies on the accessibility-service exemption. It starts only when the owner presses Record on the visible
  call screen, shows a "Recording call" notification, stops when the call ends, and is never offered on
  an emergency call. Files are .m4a in `filesDir/recordings`, named by time and input only, never by
  number or name; nothing leaves the phone unless the owner presses Share on one (the system
  share sheet gets that one file, read-only, through the non-exported `RecordingFileProvider`; no
  number, name or text is added). RECORD_AUDIO comes with the dialer role. A recording is
  linked to its call by time only (`domain/RecordingMatch`: the answered call going on when it
  started), so no number is ever stored with it. On the F62 the owner's own voice came out quieter,
  so `VoiceLeveler` (unit-tested; both voices equal on the F62, 2026-12-29) raises quiet speech towards -20 dBFS (max +15.6 dB, never clips,
  holds in pauses); "Even out voices" on the Call recording screen turns it off. The AAC writer has
  an on-device test (synthetic tone, no microphone), and so do sharing and Keep recordings (`RecordingShareTest`, `RecordingCleanupTest`, a
  throwaway file, never a real recording): `./gradlew :recorder:connectedDebugAndroidTest`.
- Setup is versioned (`AppPrefs.SETUP_VERSION`): bump it to show setup again when a step is added.
- Each permission is asked for when it's needed, with a reason, and the app must stay usable if
  it's refused (no call permission → calls go to Samsung Phone; no notifications → the call screen
  opens directly).

## Figma

File: `KTgQGXmIrCEz2LfJ0kXx7z`, design **"Phone glass"** (it replaced the earlier aurora design in
December 2026). Frames are 384 × 853 (the phone's size in dp):

| Node | Screen | Code |
|---|---|---|
| 14:38 | Keypad (with T9 match card) | `ui/dialpad/DialpadScreen.kt` |
| 14:41 | Recents | `ui/recents/RecentsScreen.kt` |
| 14:44 | Contacts (favourites, swipe guide; letters are headings above each group, not Figma's side index) | `ui/contacts/ContactsScreen.kt` |
| 14:47 | Contact details (+ "Number details" for unsaved numbers from Recents) | `ui/details/ContactDetailsScreen.kt` (Edit/Save, SIM choice 14:674 with 2+ SIMs, Block when default dialer) |
| 14:50 / 14:53 | Incoming, known (photo) / unknown | `ui/call/CallScreens.kt` → `IncomingCallScreen` |
| 14:56 | Calling | `OutgoingCallScreen` (+ Mute and Speaker, owner's request, 0.15.3: `CallState.Dialing.audio`) |
| 14:59 / 14:62 | Active call / in-call keypad | `ActiveCallScreen` (`showKeypad`) |
| 14:65 / 14:68 | Recents empty / Contacts empty | `EmptyState` in those screens, `Light.Empty` |
| 14:1871 | Swipe row states | `ContactRow` |

Other frames (search preview, reduced motion, message hand-off) are reference states, not screens.
**Call recording** (0.7.0, not in Figma, owner's choices): the active call screen has a recording row
(`RecordingControl`: Set up / Record / Stop, timer, sound-level meter; no row on emergency calls).
Recording is **manual only**: never start it automatically. Recents has a third chip, **Recorded**
(+ "Manage"), and a record icon after the name of recorded calls (`ContactRow(nameBadge)`); contact
/ number details list the person's recordings (Play / Share / Delete: Share and Delete are icons,
the bin turns into "Sure?" for the second tap); `RecordingsActivity` ("Call recording",
no launcher icon) holds setup and every recording. Share was added at the owner's request (0.8.0).
**Keep recordings** (0.9.0): Forever (default) / 1 year / 90 days / 30 days on the Call recording
screen (`KeepRecordings`, unit-tested). Older recordings are deleted on resume of MainActivity and
RecordingsActivity (`AppContainer.cleanUpRecordings`); a choice that would delete saved recordings
says how many and asks first. Never delete anything without that choice.
New message is **not built**: message actions hand off to the default SMS app. Adding and editing
contacts hands off to the system Contacts app (no WRITE_CONTACTS). 14:2419 "Green light handoff" is
`Light.Connected`, shown ~900 ms on the calling screen when a call connects (not with reduced motion).

`get_variable_defs` returns the colour, radius and text-style variables, but there are no
components to map. The tokens in `ui/theme/` mirror those variables and are the source of truth.

### Workflow for a Figma screen

1. `create_session` with the file key, then `get_design_context` (with screenshot) for the frame,
   and `get_interaction_context` for its prototype links.
2. Treat the React/Tailwind output as a **reference only**. Map every value to an existing token. If
   a value is new, add it to `ui/theme/` with a comment naming its Figma layer, then use the token.
3. Build from `ui/components/` first; only add a new component if none fits.
4. Install on the phone and compare a screenshot with the Figma screenshot; fix differences. Use
   the **debug-only** `DesignPreviewActivity` (made-up people) for screens that would otherwise show
   real data: `adb shell am start -n com.ayan.dialer/.DesignPreviewActivity --es screen recents`
   (`recents`, `recents_empty`, `recents_off`, `contacts`, `contacts_empty`, `details`, `number`, `setup`,
   `dialpad`, `settings`, `settings_callerid|display|island|gesture|sounds|announcement|flip`, `incoming_tap`, `incoming`, `network`, `network_active`, `video`, `video_asked`, `video_incoming`, `connected`, `waiting`, `private`, `sim`, `routes`, `held`, `merge`, `conference`,
   `calling`, `calling_routes`, `dial`, `unknown`, `rec_ready`, `rec_on`, `rec_setup`, `recordings`, `rec_keep`, `recorded`). Call screens: long-press the "Keypad" title in a debug build.

### Translating the design

- **Don't build** the drawn status bar, gesture bar or keyboard. Go edge to edge, pad with
  `statusBarsPadding()` / `navigationBarsPadding()` / `imePadding()`.
- **No fixed positions.** Use Column/Row with Figma's gaps; Figma's "Flexible space" becomes
  `Modifier.weight(1f)`. Key height is computed from the space left (48–59 dp).
- **Glass = vertical white gradient + hairline border + soft drop shadow, never live blur.**
  Figma's shadows (y 5, blur 7–15) are drawn by `Modifier.lift` *outside* the shape only, so the
  translucent glass isn't darkened. Don't swap in Compose's `dropShadow`: it paints under the shape.
- **"Moving light"** is one radial glow (610 × 580, warm `#D89572` or cool `#80969E`) whose centre
  and colour change per screen (`Light`). It animates between screens, and not at all with reduced motion.
- **Touch targets ≥ 48 dp** even when the drawing is smaller. Every icon-only button has a
  `contentDescription` from `strings.xml`.
- **Text scales with the system font size.** Big text uses `DText(minSize = …)` (auto-size) so it
  shrinks instead of clipping. At `fontScale ≥ 1.5` side-by-side pairs stack (setup steps, details
  buttons, row buttons on narrow screens). One-word button labels shrink instead of
  breaking mid-word. Call screens use `CallLayout`: buttons always fit, the portrait shrinks then
  hides, and the screen scrolls only as a last resort (the keypad does the same). Also test the
  worst case, 200 % with the largest display size: `adb shell wm density 540`, then `wm density reset`
  (the phone has no density override). Test at 200 %: `adb shell settings put system font_scale 2.0`, and **restore the
  owner's value afterwards**.
- **Motion lives in `ui/theme/Motion.kt`** (0.11.0, owner asked for motion throughout): screen and tab
  slides, call-screen and panel transitions, `animateOn` (selected fills cross-fade), `Modifier.glide`
  (list rows), `appear`, `callingRings`. Reuse these, don't write new `tween`s in a screen. Whole screens fade with `Modifier.screenFade`
  (no full-screen buffers) and `Modifier.lift` shares its shadows: both were measured to matter for smoothness on the F62. Values that change every
  frame are read only in draw / layout / `graphicsLayer` lambdas, never in composition.
- **Floating menus** (0.11.1, owner's request): Recents and Contacts put title + chips / search in
  `FloatingHeader`, and the tab bar overlays the screens (`bottomBar` = its height). Lists fill the whole
  space, pad by those heights and use `Modifier.fadingEdges`, so rows fade out under the menus, never cut
  off. Both titles have the same gap below (`Dimens.BelowTitle`).
- **Refresh rate:** every activity calls `preferFastestRefreshRate()` once in `onCreate` (90 / 120 Hz
  phones; does nothing on the 60 Hz F62). Never force a display mode or set it per frame.
- **Motion is subtle**: press scale (`Modifier.pressFeedback`), light glides, short slides, fades. Everything checks
  `LocalReducedMotion` (system "Remove animations"); with it on nothing moves, only colours change.
- Call-screen buttons take nullable handlers (`IncomingHandlers`, `ActiveHandlers`); a null handler
  draws the button disabled. Everything works since phase 4: quick reply (declines with a text),
  block (default dialer only), save, silence, hold, audio routes, SIM choice, add call (opens the
  dialpad; Telecom holds the first call), swap bar for the held call, More (Message / Add contact).
- Per-contact SIM preference is stored by **contact id**, never by number, and is never attached
  to an emergency number (`TelephonyManager.isEmergencyNumber`, errors count as emergency).
- Sample names and photos are placeholders. **Never bundle the Figma portraits.** Avatars show initials
  until real contact photos (`photoUri`) come from ContactsContract.

## Design tokens (`ui/theme/`)

Dark only: no light palette, no dynamic colour, no Material 3 dependency.

- **`DialerColors`** (`Color.kt`): `Background #0E1113`, `Text #F4F6F5`, `Secondary #A9B2B0`,
  `Call #3DDC97`, `End #FF8A80`, `Message #7DB0FF`, `OnAction #0E1113`, lights `LightWarm` /
  `LightCool`; border alphas (`BorderKey`, `BorderCard`, `BorderAvatar`, `BorderAction`,
  `BorderStrong`, `BorderRim`, `BorderSegment`); shadow colours (`ShadowKey` … `ShadowCall`);
  tab, call-button and message-button tints; avatar tints.
- **`DialerType`** (`Type.kt`): Inter 400/500/600 from `res/font` (SIL OFL, licence in
  `assets/licenses/Inter-OFL.txt`). Size / line height / tracking from Figma's text styles:
  `Title` 44/52/-2.4, `Caller` 52/58/-2.8, `Number` 32/40/-1.1, `Digit` 32 Medium/36/-0.7,
  `Name` 17/22/-0.28, `Details` 14/19, `Action` 14 SemiBold/18, `Caption` 12 Medium/16,
  `Eyebrow` 11 SemiBold/15/+1.4.
- **`Dimens` / `Radii`** (`Dimens.kt`): screen sides 24, key 59 (min 48), key gap 8, call button 56,
  row 72 with 8 gap, avatar 44, row button 48, search 52, tab 48, call screens (slider 72 with a 60 handle, end 60,
  control 70, pill 32), `MinTouch` 48. Radii are Figma's 16 / 20 / 22 / 24 / 28 + `Round`.
- **`Glass`** (`Glass.kt`): vertical brushes `Surface`, `Bar`, `Raised`, `Rim`, `TabSelected`,
  `ChipGlass`, `GreenWash`, `GreenPillWash`, `AvatarTints`.

```kotlin
// Never: Color(0xFF...) or 14.sp in a screen. Always:
DText(name, DialerType.Name, DialerColors.Text)
Box(Modifier.glass(Radii.R22, Glass.Surface, DialerColors.BorderCard, Lift.Card))
```

## Components (`ui/components/`)

| Component | Figma layer | Notes |
|---|---|---|
| `Backdrop(Light.X)` | background + "Moving light" | `Tabs`, `Empty`, `Incoming`, `Unknown`, `Calling`, `Connected`, `Active`, `InCallKeypad` |
| `Modifier.glass(shape, fill, border, lift)`, `Modifier.solid`, `Modifier.lift(shape, Lift.X)` | any glass or solid surface | `Lift` = shadow size: `Key`, `Bar`, `Card`, `Raised`, `Action`, `Call` |
| `ActionButton(label, icon, ButtonLooks.X)` | Call, Message, End call, Decline, Answer, utilities | looks: `Call`, `Message`, `End`, `Raised`, `Utility`; disabled = 45 % |
| `AnswerSlider(onAnswer, onDecline)`, `ConfirmButton` | (not in Figma) | incoming calls; second tap for Block |
| `RoundIconButton(icon, cd, onClick, style)` | row phone/message, backspace, back, hide keypad | 48 dp; `RoundStyle.Raised/Call/Message/Header` |
| `CallControl(label, icon, checked)` | Mute / Keypad / Speaker / Hold / Add / More | checked = light fill + state description |
| `FilterChip`, `SmallButton`, `SwipeGuide`, `SearchField` | chips, setup buttons, swipe guide, search | |
| `StatusPill(text, tone = PillTone.Neutral/Green)` | INCOMING CALL / CALLING… / ACTIVE CALL | |
| `Avatar`, `PortraitRim`, `CallerMedallion`, `Emblem` | avatars, call portraits, unknown caller, empty-state icon | initials until real photos |
| `ContactRow(...)` | "Contact row" (one card per row) | swipe right = call, left = message (40 % / 110 dp, haptic, "Release to …"), buttons + TalkBack custom actions too |
| `TabBar(items, selectedKey, onSelect)` | "Tab bar" | |
| `ScreenTitle`, `BackHeader`, `SectionLabel`, `LetterHeading`, `EmptyState` | headings, details header, list labels, contact letters, empty states | auto-size title |
| `DText`, `DIcon`, `Modifier.pressFeedback`, `Modifier.combinedClickableNoRipple` | basics | no ripples; press scale instead |

## Icons and assets

- Icons are Figma SVGs converted to **vector drawables** in `res/drawable/ic_*.xml` with white
  strokes, and **tinted at use** via `DIcon(R.drawable.ic_x, tint, size)`. Names: `ic_` + meaning
  (`ic_keypad`, `ic_recents`, `ic_contacts`, `ic_call`, `ic_message`, `ic_phone`, `ic_answer`,
  `ic_call_end`, `ic_call_incoming|outgoing|missed`, `ic_backspace`, `ic_back`, `ic_mic_off`,
  `ic_speaker`, `ic_hold`, `ic_add_call`, `ic_more`, `ic_block`, `ic_bell_off`, …).
- To add one: download the SVG from the `get_design_context` asset URL into a scratch folder,
  convert it (stroke → `android:strokeColor="#FFFFFFFF"`, keep viewport, stroke width, caps and joins),
  and never commit the temporary Figma URL.
- No raster images ship. No CDN, no network images. The launcher icon is an adaptive vector
  (`mipmap-anydpi/ic_launcher.xml`): light background, green phone (owner's choice, 0.14.0).
- `README.md` has diagrams (Mermaid) and screenshots in `docs/screenshots`: sample people only, from
  `DesignPreviewActivity`, cropped so no status bar shows. Keep it current when screens change.

## Strings and accessibility

All user-visible text lives in `res/values/strings.xml`, including content descriptions. Read
resources in Compose with `stringResource` / `LocalResources.current`, never
`LocalContext.current.getString` (lint error).
