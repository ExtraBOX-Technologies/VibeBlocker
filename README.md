# VibeBlocker

Blocks spam calls from your own list, before the phone rings. It works without Google Play
services and without internet access, and nothing leaves the phone.

VibeBlocker is not a phone app. It takes Android's **caller ID and spam app** role. The phone's
own Phone app still places and answers every call, so emergency calls, dual SIM, Bluetooth and the
in-call screen are untouched.

## What it does

- **Rejects** calls from numbers on your list.
- **Silences** calls from ranges on your list, such as `+2787*`. They ring without sound and go to
  voicemail.
- **Silence unknown callers** (off by default): silences everyone who isn't in your contacts.
- **Add a number** by hand, for example after looking it up in another app.
- Opens on your **call history**, newest first, showing which calls it blocked or silenced. Tap a
  call to block, silence or unblock its number, or to copy it.
- Shows a **silent notification** for each rejected or silenced call. The lock screen shows it
  without the number.
- A **Blocking** switch at the top turns all of it off and on. Off, every call rings as normal.
- **Imports** a plain list of numbers and **exports** the whole list.

It asks for three permissions, all optional: **Call log**, to show your call history (without it,
only the calls it rejected or silenced are listed), **Contacts**, only for Silence unknown callers,
and **Notifications**, for the notices above. It has no internet access.

Each Android profile keeps its own copy of the app's list, log and settings, and only a profile
where VibeBlocker is the caller ID and spam app screens calls. In any other profile the app says
"Off in this profile".

## The list file

The list is one plain text file, `vibeblocker.txt`, in a folder you pick with Android's file picker.
Each line holds five fields separated by tabs:

```
date                  action   number        reporter  description
2026-12-11T14:03:22Z  reject   +27000000001  me        Solar sales, same script
2026-12-11T14:05:00Z  silence  +270000*      me        Call centre range
2026-12-12T09:00:00Z  allow    +27000000001  me        Wrong block: dentist
```

- Lines are only ever added. To unblock a number, add a newer `allow` line.
- For each number or range, the latest line wins. An exact number beats a range, and the longest
  range wins.
- Two copies of the file merge without conflicts: take every line from both, once each.
- A range is a `+` prefix followed by `*`.

The app keeps a private copy of the list for screening, so a slow or missing folder never delays a
call. It copies lines both ways whenever it opens.

That copy, the log and the settings are kept in Android's device-protected storage, which is
readable from the moment the phone starts, so calls are screened even before you unlock the phone
for the first time after a restart. The phone's hardware key encrypts it; only your PIN's extra
layer is missing. Until that first unlock, contacts can't be read, so **Silence unknown callers**
lets every number ring except withheld ones.

## Install

Use [Obtainium](https://github.com/ImranR98/Obtainium) with this repository's URL. Releases are
signed APKs attached to GitHub releases.

## Build

```bash
./gradlew build
```

This builds the app, runs lint and runs the unit tests. Pushing a tag such as `v0.1.0` (matching
`versionName`) makes GitHub Actions build, sign and publish a release.

Signing uses three repository secrets: `SIGNING_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD` and
`SIGNING_KEY_ALIAS`. The key itself is never committed.

See [docs/phone-test-plan.md](docs/phone-test-plan.md) for testing on a real phone.
