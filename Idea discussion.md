# Personal Android Phone + Contacts App

Context from an earlier planning chat. No code exists yet.

## What I want

- My own Android phone (dialer) and contacts app, replacing the Google phone app.
- I like Samsung's phone app, but it can't be installed on other Android phones.
- I want call recording. I don't like that Google's app tells the other person the call is being recorded.
- For use on my own phone only. It will not be published on the Play Store.

## Settled

- Personal, sideloaded app, so Play Store policies don't apply.
- Recording is wanted, but whether it works depends on my phone and is not yet tested.

## Suggested, not confirmed by me

Treat these as defaults and check with me before relying on them.

- Kotlin + Jetpack Compose
- `InCallService` for the call screens, with the app set as the default phone app (`RoleManager.ROLE_DIALER`)
- Features:
  - Contacts with T9 search, favourites and duplicate merging
  - Call history with filters and stats
  - Spam blocking and quiet hours
  - Notes and reminders after a call
  - SIM choice per contact (dual SIM)
  - Themes, no ads

## Call recording: what we know

Since Android 10, normal apps can't capture call audio directly. Being the default phone app does not change this. Clean call audio needs `CAPTURE_AUDIO_OUTPUT`, which only system/privileged apps get.

| Method | Root? | Expected result |
|---|---|---|
| Mic + speakerphone | No | My voice clear, other person rough. Silence on some phones. |
| Accessibility service | No | Works on some phones. Other person faint or missing on others. |
| Installed as a system app | Yes | Clean audio from both sides on most phones. |

- These results are general expectations, not tests on my phone.
- Reference for the root method: BCR (Basic Call Recorder), open source. Check its licence before reusing any code.
- Root downsides: unlocking the bootloader usually wipes the phone, may affect warranty, and can break banking/UPI apps. Not recommended on my main phone.
- Legal: recording your own call without telling the other person is a grey area in India. The advice was to tell people when recording and be careful about sharing files.

## Build order

1. **Recording test app.** One record button plus an accessibility service. Call a friend who knows it's a test, then check that both voices are audible.
2. **Core app.** Contacts, dialpad, call history.
3. **Call screens.** Incoming and in-call UI. Needs a lot of testing on a real phone, including emergency calls still working through the system dialer.
4. **Recording**, only if step 1 worked. Keep it as a separate module so the dialer still works if an Android update breaks it.
5. **Extras.** Spam blocking, notes and reminders, themes.

## Ask me first

- Which phone do I have, and which Android version?
- Is it rooted, or do I have a spare phone for testing root?
- What annoys me most about the Google app apart from recording: look, speed or missing features?
- What should the app be called, and what package name should it use?

## Working rules

- I make git commits myself. Do not commit for me.
- Never list Claude as a contributor or co-author on commits.
