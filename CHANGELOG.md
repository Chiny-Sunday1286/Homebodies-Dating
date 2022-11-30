# Changelog

## v0.12.0 — 2022-11-30
- You can add your own photos now. Up to six, picked from your gallery, saved
  in the app's own storage - no server needed. The first one leads your
  profile; long-press any tile to lead with it or remove it.
- Picked photos are resized down to 1080 and re-encoded as JPEG, which drops
  the EXIF junk (GPS, phone model, exact timestamps) your camera left in.
- Your real photos show where sample art used to: the deck lead stays theirs,
  but your side of the match dialog, the full-size viewer and the accessibility
  labels all use your actual pictures. Viewer captions say "kept on this
  device" instead of the sample-frame note.
- The photo picker is the system one, so the app never gets blanket gallery
  access - it only sees what you tap.
- Signing out or deleting the account deletes the stored photos with it.

## v0.11.0 — 2022-11-28
- The app now has a night face that is actually night: near-black plum canvas,
  rose accent, soft ink text. Light mode stays put under Account → Appearance.
- Cards lead with the person and nothing else. Name, pronouns, distance and the
  facts you can filter on sit on a scrim over the photo; everything else -
  bio, prompts, lifestyle - moved to the full profile, where it is readable.
- The full profile gained the sections people expect: About, More info, and the
  lifestyle labels, each with a heading instead of a wall of text.
- Every sample person is now drawn artwork bundled with the app: thirteen flat
  portraits, deterministic from the profile name, licence-free and with no
  EXIF or real faces. Content descriptions say "sample person".
- Deck buttons are a set now: three equal circles, evenly spaced, a plain X for
  pass and a real undo arrow, so nothing is a mystery glyph.
- Inbox: search your matches by name, and unread counts show on the row.
- Match dialog shows their photo next to yours.
- Fixed the profile photo being cut in half, tags clipped at the edge of the
  dialog, and the card text printing over the face.

## v0.10.0 — 2022-11-26
- Advanced filters in the same place as your other preferences: height band and
  education. Both optional — "Any height" and no education selected means no
  filter, exactly like before.
- Filters narrow the whole pool at once, so someone you filtered out cannot
  reappear in another Discover section or slip into the deck.
- The Discover count now says how many filters are on, and an empty list tells
  you it was the filters, not an empty town.
- One "Clear filters" button that also saves. Nothing to unpick twice.
- Height and education are other people's to volunteer too: they show on a
  profile line only when they filled them in.
- Demo profiles carry heights and education so the offline build can be
  exercised end to end.

## v0.9.0 — 2022-11-24
- Profiles got depth. Pronouns (pick one or write your own) sit under your name
  on every card. Up to three prompts: choose from ten, answer in your own
  words, and the first one is what people read first.
- Optional lifestyle labels — drinking, smoking, fitness, kids — shown the same
  way on other profiles: "Drinks: Socially", nothing you did not volunteer.
- New profile-strength meter: a percentage plus one suggestion, always the
  biggest gap left. It never gates anything; a thin profile still swipes.
- In this offline build your profile edits are kept on the device, so the
  account behaves as if it were saved between sessions.

## v0.8.0 — 2022-11-21
- First time you make an account you now answer a short quiz: what you are
  here for, who to show you, the ages you like, how far to look, and the
  things you love. Five questions, one screen each, Skip always available —
  and it never comes back once you have seen it.
- Answers are the same settings the Account screen edits, so nothing is
  duplicated: change your mind later and the deck follows.
- Distance needs your permission, so the quiz asks for location once. We take
  the approximate area only, never a pin: "3 km away" is the most precise
  thing anyone sees, about you or anyone else.
- The interests you pick are what the "Shared interests" rows on Discover
  match against, so the answers have a visible effect straight away.

## v0.7.0 — 2022-11-19
- A Discover tab that opens the app: a short daily list built from the quiz
  answers instead of an endless deck. Sections are honest about why someone
  is there — same intentions, shared interests, near you, or because they
  liked you first — and the order is fixed for the day, so the list is the
  same if you come back to it.
- Liking from Discover rides the same path as the deck: her-first rule,
  match celebration and the match list all behave exactly as before.
- Pause discovery and the tab says so instead of showing stale rows.
- Discover is the first thing you see; the deck, matches and account sit
  beside it.

## v0.6.0 — 2022-11-18
- Everyone in the demo is a full profile now: each generated member has
  sample photos, and so does the account you sign in as. Ten hand-built
  frames ship inside the app, so the deck, the matches list, chat and your
  own profile all look like a real installation instead of an empty shell —
  with no network involved, and no real person's face anywhere.
- Tap any photo for a proper viewer: full screen, prev/next through the set,
  and a "Report this photo" action that rides the same safety path as
  reporting a profile.
- Every photo carries a spoken label ("Nora, photo 1 of 4") so a screen
  reader gets the same picture as your eyes, and the emoji tile is now only
  a fallback for a profile that has no photo.
- Profiles grew two real fields: languages spoken, and an approximate area
  ("3 km away · near Mill District") — still no precise location, ever.
- Your own profile shows its photos at the top of Account, standing in for
  the ones you would add yourself.

## v0.5.0 — 2022-11-17
- Safety, both ways: report a profile or a conversation with a reason that
  actually reaches someone, block so they vanish from the deck, the matches
  list and messaging, and unmatch or delete a thread from the chat overflow
  menu. Everything is a local action in the offline build — nothing leaves
  the phone.
- A safety center with the short version of meeting safely: before you meet,
  what to keep private, how to report and block, appeals, and the honest
  note that verification reduces risk but never guarantees safety.
- Discovery pause: hide your profile without deleting anything, resume from
  Account whenever you like.
- Notifications you choose: one quiet channel, discreet previews, separate
  switches for new matches, messages, safety updates and account news, plus
  the Android 13+ permission asked exactly once.
- Icebreakers are drafts now, never auto-sends: "Suggest an opener" stays
  out of the way until you ask, and a suggestion fills the box for you to
  edit before sending.
- No countdown on a new match — she makes the first move, and you say hi
  whenever you are ready.
- Guest sessions survive a restart, and the offline build walks straight
  back into your deck instead of asking you to log in again.

## v0.4.0 — 2022-11-15
- The deck answers to your thumb: drag cards around with tilt and LIKE/PASS
  stamps, fling to decide, or tap a card for the full profile — prompts,
  interests, and Pass/Like in a bottom sheet.
- "It's a match!" celebration when a like lands on someone who already
  liked you, with "liked you" tags on the deck so you know who to fling.
- Break-the-ice chips, a typing indicator, and warm first messages in chat;
  matches you spark appear in the list right away.
- Unread pip on the Matches tab that settles once you look; the deck keeps
  its place across tabs even fully offline.
- First-run welcome pages with a Get Started button before the login screen.

## v0.3.0 — 2022-11-14
- The WebView shell is retired: a native Kotlin (Views) client under
  `android/` with pinned self-signed TLS and a warm-up request, so launch
  to deck takes under a second.
- Full offline mode: a demo world of sample homebodies ships inside the
  APK and the whole GUI runs with no network at all.
- First start shows the login screen, with Google sign-in and guest login.
- Pastel glass design language: gradient canvas with a soft top glow,
  glass cards, bubbles, and navigation, gradient accents, dark mode.

## v0.2.1 — 2022-11-11
- The Android app is now self-contained: the whole UI ships inside the APK
  and opens with no network at all; only data calls reach the server
  (`wrapper/build-www.sh` generates the bundled `www/` with the API base).
- Mobile sign-in keeps a session token (Bearer) instead of relying on
  cookies; the API now answers cross-origin requests from the app webview.
- Friendlier "check your connection" errors when offline.

## v0.1.0 — 2022-10-26
- Account shell: register, login/logout (session cookie), password
  reset flow, per-user settings, health check.
- Apache-2.0 license, fastlane metadata, fdroiddata recipe template.

## v0.2.0 — 2022-11-03
- Cozy single-page front end: card deck, matches list with first-move
  countdown, women-first chat, onboarding, settings.
- One purple-on-cold-ice theme across the app, light and dark modes.