# Ram

An Android voice assistant that works with the screen off. Say "Ram" or "Hey Ram", then speak normally in
Hindi, Hinglish or English. It writes down money in and out, keeps a list of work, and sets alarms that are spoken aloud.

| You say | Ram does |
|---|---|
| "petrol mein 500 aur chai mein 200 kharch" | two expenses, each in its category |
| "Sharma ji se 5000 mile" | money in, from Sharma ji |
| "kal subah 7 baje utha dena" | wake-up alarm, spoken |
| "har mahine 5 tareekh ko EMI bharna hai" | monthly reminder |
| "Sharma ji ko call karna hai" / "call wala kaam ho gaya" | adds work / marks it done |
| "aaj kitna kharch hua", "kal kya karna hai", "balance batao" | answers aloud |
| "galat hai" | takes back the last entry |
| "band karo", "10 minute baad" | stops or snoozes an alarm |

## How it listens

1. A foreground service keeps the microphone open. `Gate` runs the recogniser only while someone is speaking.
2. Vosk, offline, looks for the name among look-alike words (`WakeWord`).
3. `VoiceLock` compares the caller with the owner's recordings, using two voice models together.
4. Only then does the phone's own speech recogniser hear the sentence. On most phones that is Google's, and it uses
   the internet. Without it, Ram falls back to the offline model, which makes more mistakes.
5. `Brain` turns the sentence into entries. No server, no account; everything is stored on the phone.
   ONNX Runtime's usage reporting to Microsoft is removed in the manifest.

Measured with `ListeningCheck` on recordings, not on a phone: 94% of 71 calls heard (machine-made Hindi voices), 3 false
calls in 41 minutes of people reading Hindi before the voice lock, and a lock that accepts its owner 97% of the time and a
stranger 1.8% (58 people, short English words).

## Limits set by Android

- After a restart the microphone stays off until the app is opened once. Alarms still ring.
- Some phone makers stop background apps. Allow autostart and lift battery saving in Ram's settings.
- During a phone call Ram cannot hear.

## Build

Needs JDK 17+ and the Android SDK (platform 36). The first build downloads about 70 MB of speech models.

    gradle :app:assembleRelease                 # APK in app/build/outputs/apk/release
    gradle :core:test :app:testDebugUnitTest    # screens are drawn to app/build/screens
    gradle -PcoreOnly :core:test                # language part only, no Android SDK
    gradle -Pemulator :app:connectedDebugAndroidTest   # on a running emulator

To ship a build that already knows its owner's voice, record "Hey Ram" or "Ram" eight times with a second of silence
between, and run this before building. Git ignores the result; never publish it or an APK built with it.

    tools/teach.sh recording.m4a <dir with hi/ and voice/resnet34.onnx>

Sign releases with your own key, and keep it: an update installs over the app only with the same key. Put these in
`~/.gradle/gradle.properties`, never in the repository:

    ram.keystore=/path/to/ram.keystore
    ram.password=...

## Licences of bundled parts

- Vosk and vosk-model-small-hi-0.22: Apache-2.0
- WeSpeaker voxceleb_resnet34_LM: CC-BY-4.0
- Resemblyzer voice encoder (`assets/voice/ge2e.onnx`, converted by `tools/ge2e_to_onnx.py`): Apache-2.0
- ONNX Runtime: MIT
- Rozha One, Poppins, IBM Plex Mono: SIL Open Font License 1.1
