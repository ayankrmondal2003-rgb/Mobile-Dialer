# Dialer

A personal Android phone app: dialer, call history, contacts and call screens, with optional call
recording. It is sideloaded, not on the Play Store, and works entirely on the phone. It has **no
internet permission**, no ads and no analytics.

| | |
|---|---|
| Version | 0.15.4 |
| Package | `com.ayan.dialer` |
| Android | 13 or newer (`minSdk 33`, `targetSdk 37`) |
| Built with | Kotlin, Jetpack Compose, coroutines and `StateFlow`, Navigation Compose |
| Main test phone | Samsung Galaxy F62, Android 13 |

**Contents:** [Screenshots](#screenshots) · [Features](#features) · [Architecture](#architecture) ·
[System flow](#system-flow) · [Data and privacy](#data-and-privacy) · [Permissions](#permissions) ·
[Project structure](#project-structure) · [Build and install](#build-and-install) ·
[Tests](#tests) · [Limits](#limits)

## Screenshots

Every person and number shown is made up.

| Keypad | Recents | Contacts | Contact details |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/dialpad.png" width="200" alt="Keypad with a name match for the digits typed"> | <img src="docs/screenshots/recents.png" width="200" alt="Recents list with All, Missed and Recorded filters"> | <img src="docs/screenshots/contacts.png" width="200" alt="Contacts with search, favourites and letter groups"> | <img src="docs/screenshots/details.png" width="200" alt="Contact details with SIM choice, recordings and recent calls"> |

| Incoming call | Unknown caller | Calling | Active call |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/incoming.png" width="200" alt="Incoming call with the slide to answer bar"> | <img src="docs/screenshots/unknown.png" width="200" alt="Incoming call from an unknown number with Block and Save"> | <img src="docs/screenshots/calling.png" width="200" alt="Outgoing call with Mute and Speaker"> | <img src="docs/screenshots/rec_ready.png" width="200" alt="Active call with the recording row and call controls"> |

| Settings | Display options | Caller ID announcement | Call recording |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/settings.png" width="200" alt="Settings main page"> | <img src="docs/screenshots/settings_display.png" width="200" alt="Display options"> | <img src="docs/screenshots/settings_announcement.png" width="200" alt="Caller ID announcement choices"> | <img src="docs/screenshots/recordings.png" width="200" alt="Call recording setup and saved recordings"> |

| First setup | Answering with a single tap |
|:---:|:---:|
| <img src="docs/screenshots/setup.png" width="200" alt="First-run setup steps"> | <img src="docs/screenshots/incoming_tap.png" width="200" alt="Incoming call with Decline and Answer buttons"> |

## Features

**Dialling and lists**
- Keypad with T9 search by name or number.
- Recents with All, Missed and Recorded filters.
- Contacts with search, favourites and letter groups.
- Swipe a row right to call or left to message.
- A preferred SIM for each contact on dual-SIM phones.

**Calls**
- Slide to answer or decline, so an accidental touch does nothing. Single tap is available in Settings.
- Mute and speaker work from the moment you call, before the other side picks up.
- Quick replies, silence, block, hold, mute, keypad, audio output, second call, swap and merge.
- Caller names sent by the network (CNAP), marked "Name from network".
- Operator video calls (ViLTE), where the SIM and network support them.
- Call island: shows a call at the top of the screen over other apps. Either Dialer's narrow drop at the front camera (tap the timer for the call, hold for Mute, Speaker and End call) or the phone's own status bar chip. Off until you choose one in Settings.
- Pocket mode: the screen turns off while it's covered. A buzz marks the start and end of a call.

**Call recording** (full version only)
- Starts only when you press Record. It is never offered on emergency calls.
- Recordings stay in the app's private storage, with play, share, delete and automatic clean-up.

**Settings**, opened with the gear beside each tab's title

| Group | Setting | Where it's handled |
|---|---|---|
| Call Assist | Caller ID, Call recording | In Dialer |
| General | Accessibility, Blocked numbers, Calling accounts, Voicemail | The phone's own settings pages |
| General | Display options, Call island, Incoming call gesture, Sounds and vibration | In Dialer |
| Advanced | Caller ID announcement, Flip to silence | In Dialer |
| About | Default phone app, Version | Android settings, Dialer |

## Architecture

The app uses MVVM with one-way data flow. Screens draw a state and send events. ViewModels build
that state from repositories. Rules that need no Android code are plain Kotlin, so they can be
unit-tested. `AppContainer` creates the shared objects by hand, without a dependency injection library.

```mermaid
flowchart TB
    subgraph UI["UI layer (Jetpack Compose)"]
        Main["MainActivity<br/>DialerRoot: tabs, details, settings"]
        CallUI["CallActivity<br/>incoming, calling, active, video"]
        RecUI["RecordingsActivity"]
        VM["ViewModels<br/>StateFlow of UiState"]
    end

    subgraph Core["Shared by the whole app (AppContainer)"]
        Holder["CallStateHolder<br/>the one call state"]
        Launcher["CallLauncher<br/>places calls"]
        Prefs["AppPrefs<br/>settings"]
        Repos["Repositories<br/>contacts, call log, SIMs, blocked"]
    end

    subgraph Rules["Pure Kotlin, unit-tested"]
        Domain["domain<br/>T9, grouping, formatting, name order"]
        Reducer["call rules<br/>CallReducer, SlideRule, FlipRule, BuzzRule"]
    end

    subgraph Service["Call service"]
        InCall["DialerInCallService"]
        Notif["CallNotifications"]
        Ring["Flip to silence<br/>Caller announcement"]
    end

    Recorder["recorder module<br/>CallRecorder, RecordingService"]

    subgraph Android["Android system"]
        Telecom["Telecom"]
        Providers["Contacts and call log"]
        Files["Private app storage"]
    end

    Main --> VM
    RecUI --> VM
    VM --> Repos
    VM --> Launcher
    VM --> Domain
    Main --> Prefs
    CallUI -->|reads| Holder
    CallUI -->|CallActions| InCall
    CallUI -->|Record or Stop| Recorder
    RecUI --> Recorder
    Holder --> Reducer
    InCall -->|CallEvent| Holder
    InCall --> Notif
    InCall --> Ring
    InCall --> Prefs
    Launcher -->|placeCall| Telecom
    Telecom <--> InCall
    Repos --> Providers
    Recorder --> Files
```

Main rules in the design:

1. **One call state.** Only `CallStateHolder` holds it. The service feeds it and the screens read it.
2. **Android's phone system owns the call.** Dialer shows calls and passes on taps. It doesn't end,
   reject or reroute a call by itself.
3. **Emergency calls go straight to the system.** They are never checked, delayed or blocked.
4. **Recording is a separate module**, so it can be left out of a build or removed.

### Call states

```mermaid
stateDiagram-v2
    [*] --> Idle
    Idle --> Ringing: incoming call
    Idle --> Dialing: call placed
    Ringing --> Active: answered
    Ringing --> Ended: declined or missed
    Dialing --> Active: picked up
    Dialing --> Ended: cancelled or failed
    Active --> Ended: either side hangs up
    Ended --> Idle: after 1.2 seconds
```

Hold, mute, a second call and video are details inside `Active`, not states of their own.

## System flow

### Incoming call

```mermaid
sequenceDiagram
    autonumber
    participant T as Android Telecom
    participant S as DialerInCallService
    participant H as CallStateHolder
    participant N as Notification
    participant C as CallActivity
    actor U as You

    T->>S: onCallAdded (ringing)
    S->>S: look up the contact
    S->>H: CallEvent.Sync
    S->>N: show the incoming call
    alt Phone locked or asleep
        N->>C: open full screen
    else Phone in use
        N->>U: banner with Answer and Decline
    end
    opt Turned on in Settings
        S->>U: read the caller's name aloud
        U->>S: flip the phone to silence it
    end
    U->>C: slide right
    C->>S: answer()
    S->>T: call.answer()
    T->>S: state is active
    S->>H: CallEvent.Sync
    H->>C: show the active call
```

### Outgoing call

```mermaid
flowchart LR
    Tap["Tap Call or swipe a row"] --> Role{"Is Dialer the<br/>default phone app?"}
    Role -->|No| Hand["Open the phone's<br/>own dialer"]
    Role -->|Yes| Emergency{"Emergency<br/>number?"}
    Emergency -->|Yes| Place["TelecomManager.placeCall"]
    Emergency -->|No| Sim["Add the contact's<br/>preferred SIM, if set"]
    Sim --> Place
    Place --> Service["DialerInCallService<br/>shows the call"]
```

### Call recording

```mermaid
flowchart LR
    Press["Press Record<br/>during a call"] --> Ready{"Microphone and<br/>accessibility on?"}
    Ready -->|No| Setup["Open setup"]
    Ready -->|Yes| Mic["Record the microphone"]
    Mic --> Level["Even out both voices<br/>(optional)"]
    Level --> File["Save .m4a in<br/>private storage"]
    End["Stop pressed or<br/>call ended"] --> File
    File --> Show["Recents, contact details<br/>and Call recording"]
```

Android gives the call's own audio only to system apps, so Dialer records the microphone. It has an
accessibility service only because Android then allows recording during a call. The service itself
reads nothing on the screen.

## Data and privacy

- Contacts and call history are read from Android and kept only in memory.
- Saved settings contain no names, numbers or call history. A preferred SIM is stored by contact ID.
- Recordings are named by time, never by person or number.
- Nothing about a call is written to the log.
- A recording leaves the phone only if you press Share and choose an app.
- Caller ID announcement uses only voices stored on the phone. The text is spoken by the phone's
  own text-to-speech app.

## Permissions

| Permission | Why |
|---|---|
| Contacts, call history (read only) | Names, Contacts and Recents |
| Phone, phone state | Place calls and know which SIMs can call |
| Notifications, full-screen notifications | Show incoming calls, also when locked |
| Wake lock, vibrate | Screen off near your ear, call buzz |
| Display over other apps | Dialer's own island only, allowed by you in Android settings |
| Camera | Operator video calls only, asked the first time |
| Microphone, foreground service | Call recording, full version only |

Dialer also has to be the **default phone app** to show its own call screens.

## Project structure

```text
app/src/main/java/com/ayan/dialer/
  MainActivity.kt, AppContainer.kt   entry point and shared objects
  model/        Contact, CallLogEntry
  domain/       pure rules: T9, grouping, formatting, name order
  call/         Telecom service, call state and rules, notifications, video
  data/         repositories, settings, sample data
  system/       links to the phone's own apps and settings
  ui/           theme, shared components and one folder for each feature
app/src/debug/  screen gallery with made-up people
recorder/       call recording module
docs/           screenshots for this file
distribute.sh   uploads a build to Firebase App Distribution
CLAUDE.md       detailed project rules and design notes
```

## Build and install

You need the Android SDK and the JDK that comes with Android Studio.

```sh
export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"
./gradlew assembleDebug testDebugUnitTest lintDebug
```

| Build | Command | Use |
|---|---|---|
| Debug | `./gradlew assembleDebug` | Development, with the screen gallery |
| Release | `./gradlew assembleRelease` | The full app, with call recording |
| No recorder | `./gradlew assembleNoRecorder` | Other phones, where Play Protect may block the recording service |

Install a build over the old one. Uninstalling deletes saved recordings:

```sh
adb install -r app/build/outputs/apk/release/app-release.apk
```

Then open Dialer, follow the setup steps and make it the default phone app. After a restart, unlock
the phone once before Dialer can show calls.

To open one screen of the gallery in a debug build:

```sh
adb shell am start -n com.ayan.dialer/.DesignPreviewActivity --es screen settings
```

## Tests

```sh
./gradlew testDebugUnitTest                  # rules, call states, recorder
./gradlew :recorder:connectedDebugAndroidTest # recorder checks on a connected phone
./gradlew lintDebug lintNoRecorder           # must report no issues
```

Never place a test call to an emergency number.

## Limits

- **No spam list.** Checking numbers would mean sending them over the internet.
- **No assisted dialling.** Add the country code yourself when you're abroad.
- **Recording quality depends on the phone.** Both voices are recorded on the Galaxy F62. Other phones may differ.
- **Video calls depend on the operator**, the SIM and the other person's phone.
- **Dark theme only.**

## Credits

The [Inter](https://rsms.me/inter/) font is used under the SIL Open Font License. Its licence is
included in the app's assets.
