# Phone test plan

Two rounds: first a regular Android phone over USB, then the GrapheneOS phone in the sandbox profile.
Each test says what to do and what should happen. Note anything that differs.

You need a second phone to call from. Its number is called **the caller** below. Put it on the list
only for the test, and take it off again (an `allow` line) when you are done.

Never test with a real emergency call. The emergency checks below test the guards instead.

## Round 1: regular Android phone (debug build, installed over USB)

The debug build is called **VibeBlocker dev** and can sit beside the release build.

| # | Do | Expect |
|---|----|--------|
| 1 | Open VibeBlocker dev and allow the call log and notifications. Turn on **Blocking** and pick VibeBlocker dev in Android's dialog. | The switch stays on and no line appears under it. |
| 2 | Tap **Add number**, add the caller's number with **Reject**, then call from the caller. | The test phone never rings. The caller gets busy or voicemail. A silent notification says "Rejected" with the number. The call is at the top of VibeBlocker's main screen as "Auto-blocked", and shows as blocked in the Phone app's history. |
| 3 | On the test phone, call the caller. | The call goes through. Outgoing calls are never screened. |
| 4 | Add a range covering the caller (its first digits followed by `*`, such as `+2782*`) with **Silence**, plus an **Allow** line for the caller's exact number. Call. | It rings normally: an exact line beats a range. |
| 5 | Tap the caller's **Allow** line in **Your list** and pick **Silence from now on**. Call. | The screen lights up but there's no sound. Unanswered, the call goes to voicemail. |
| 6 | Change the caller back to **Allow**. In **Settings**, turn on **Silence unknown callers** and allow contacts. Call from the caller, which isn't saved as a contact. | It rings silently. The call history says "Auto-silenced" and "not in contacts". |
| 7 | Save the caller as a contact, written the local way (`082…`, not `+27…`). Call again. | It rings normally. |
| 8 | Try to add `112` and `10111`. | Both refused: "That's an emergency number". |
| 9 | Restart the phone, then repeat test 2. | Still rejected. Nothing needs to run in the background. |
| 10 | In **Settings**, tap **Pick folder** and choose a folder. Then, in **Your list**, tap **Export** and save to Downloads. | `vibeblocker.txt` appears in the folder, and the export holds the same lines, sorted. |
| 11 | Change the caller to **Reject**, turn **Blocking** off, and call. Then turn **Blocking** back on and change the caller back to **Allow**. | While off, it rings normally, with no notification, and the main screen lists it as a normal call. |
| 12 | Let a call from the caller ring out, tap it on the main screen and pick **Block this number**. Call again, then tap that call and pick **Unblock this number**. Call once more. | The second call is "Auto-blocked". The third rings. |
| 13 | Tap a call and pick **Copy number**, then paste into another app. | The number is pasted in `+27…` form. |

**Speed, checked over USB:** Android waits for VibeBlocker's answer before ringing, and rings anyway
after about 5 seconds. Read the screening time from `adb shell dumpsys telecom` for one call while
the app is running and for the first call after the restart in test 9, the slowest case. Use a slow,
old phone for round 1 so that this number means something.

**When real calls can't reach the phone** (roaming, no SIM): the debug build has a pretend phone
line that sends incoming calls through Android's normal call handling, so VibeBlocker screens
them like real calls. It isn't in release builds, and only a computer over USB can use it.

```bash
adb shell telecom set-phone-account-enabled tech.extrabox.vibeblocker.dev/tech.extrabox.vibeblocker.testcall.TestCallService test-line 0
adb shell am broadcast -n tech.extrabox.vibeblocker.dev/tech.extrabox.vibeblocker.testcall.TestCallReceiver --es number +27980000055
adb shell telecom set-phone-account-disabled tech.extrabox.vibeblocker.dev/tech.extrabox.vibeblocker.testcall.TestCallService test-line 0
```

Leave out `--es number …` for a withheld caller. Each call rings for up to 20 seconds, and Android
won't ring a second call during that time. Switch the line off afterwards, or the Phone app may
offer it for outgoing calls.

## Round 2: GrapheneOS phone, sandbox profile (release build from Obtainium)

1. In the sandbox profile, install VibeBlocker with Obtainium from this repo's GitHub releases.
2. Check that **Settings → Apps → Default apps → Phone app** is GrapheneOS's Phone. If Truecaller were
   the default Phone app, it would keep screening calls alongside VibeBlocker.
3. In VibeBlocker, allow the call log and notifications, and turn on **Blocking** to take the caller ID and spam role.
   Truecaller loses it in this profile but stays installed for number lookups.
4. Pick a folder in **Settings**, then **Import** your real list from Proton Drive in **Your list**.
   Check the count (236, less any duplicates) and the "not read" lines.
5. Repeat round 1's tests 2 to 8 and 11 to 13 on **each SIM** (carrier A and carrier B).
6. **Which profile screens:** switch to the Owner profile and call from a listed number. Note
   whether it is rejected. This settles the brief's assumption that only the profile in front
   screens calls. VibeBlocker in the Owner profile has its own, empty list and says "Off in this
   profile"; that is expected.
7. **Voicemail:** confirm that a silenced call reaches voicemail on both SIMs.
8. **Contact Scopes:** if VibeBlocker gets contacts through GrapheneOS's Contact Scopes instead of
   full access, only the scoped contacts count as contacts. Everyone else is silenced while
   **Silence unknown callers** is on.
9. **Before the first unlock:** restart the phone and don't unlock it. Call from a listed number:
   it should be rejected. Call from a number not in your contacts with **Silence unknown callers**
   on: it should ring, because contacts can't be read until you unlock.
10. **Contact labels:** in GrapheneOS's Contacts app, create a contact saved to the device and look for
   a Labels field. On stock Android 17 there is none for device-only contacts.

## Then the week

Leave it running with your list for seven days. Glance at each blocked-call notification as it
comes, and each evening open VibeBlocker and check its main screen for anything that shouldn't be
there. A wrong block can be undone by tapping it and picking **Unblock this number**.
