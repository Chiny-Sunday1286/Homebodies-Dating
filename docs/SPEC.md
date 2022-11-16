# Homebodies — Product & Compliance Spec

Source: `Desktop/DatingApp.txt` (drafted 2022-11-16), reformatted — numbering made
sequential, bullets split one per line, section order fixed, nothing added
except headings and the client-status appendix at the end.

## 1. Overview

Homebodies is a dating app for adults who would rather be cozy than busy.
A small deck, a mutual-like match, and a conversation that starts with her.
This document sets the functional, safety, privacy, and acceptance
requirements every release is measured against.

## 2. What we measure

Measure these in aggregate, with privacy-conscious retention limits:

- Profile completion rate.
- Percentage of new members who receive at least one relevant recommendation.
- Match-to-conversation rate.
- Member-reported profile and recommendation relevance.
- Safety-report response time and resolution rate.
- Block and report rates, reviewed in context rather than treated as simple
  product failures.
- App crashes, message delivery failures, and moderation false-positive rates.

Do not optimize for time spent in the app, number of swipes, or pressure to
send messages.

## 3. Target members and eligibility

- Adults aged 18 or older.
- Members seeking dating or relationships, with optional, clearly labeled
  relationship-intention settings.
- Launch market and supported languages must be configured before release.

**Age policy:** Do not allow minors to create accounts or appear in
discovery. Provide an age-gating flow and a process for reporting suspected
underage accounts. Do not represent age checks as foolproof.

## 4. Core member experience

1. A member signs up and confirms they meet the minimum age requirement.
2. They create a profile with photos, a bio, prompts, interests, and optional
   dating intentions.
3. They choose discovery preferences, including distance and age range.
4. The app presents potential matches in a browsable feed and optional
   curated recommendations.
5. A member likes or passes on a profile. A mutual like creates a match.
6. Matched members chat. Either member can unmatch, block, or report.
7. Before meeting, either member can use date-planning and safety tools.

## 5. Functional requirements

### 5.1 Account creation and access

- Support sign-up with phone number or email, subject to market availability.
- Verify control of the sign-up channel with a one-time code.
- Support secure sign-in, sign-out, account recovery, and session management.
- Ask for only the information needed to operate the service.
- Let members delete their account and request deletion of associated
  personal data.

### 5.2 Member profile

A profile can include:

- Display name and age.
- City or approximate area; never show precise live location to other
  members.
- Photos, with member-controlled ordering and removal.
- Short bio and optional question-and-answer prompts.
- Interests and activities.
- Languages.
- Relationship intentions, if the member chooses to display them.
- Optional identity or photo verification status, with a clear explanation of
  what verification does and does not establish.

Requirements:

- Members control which profile fields are visible.
- Do not require disclosure of sensitive identity information to use basic
  app features.
- Do not infer or display sensitive traits from photos, messages, or
  behavior.
- Provide photo and bio reporting controls.

### 5.3 Preferences and discovery

- Let members set age range, approximate distance, and other supported
  preferences.
- Make optional filters understandable and easy to clear.
- Exclude blocked, reported-and-restricted, already-passed, and unavailable
  accounts from recommendations as appropriate.
- Offer a standard discovery feed and a small optional set of curated
  suggestions.
- Explain recommendations with member-visible reasons such as "You both enjoy
  hiking" or "You selected similar relationship intentions."
- Do not use protected traits or inferred sensitive data to rank, exclude, or
  target members.
- Do not imply that a compatibility score is scientific or predictive of
  relationship success.
- Let members pause discovery or hide their profile without deleting their
  account.

### 5.4 Likes, matches, and conversation starters

- Members can like or pass on profiles.
- A match is created only when both members have expressed interest.
- Provide optional profile prompts that members can set for matches to
  answer.
- Allow each member to choose whether to answer a prompt, send a message, or
  do both.
- Let members edit or remove their prompts at any time.
- Do not impose a short expiration timer by default. If a timed feature is
  introduced later, make it optional, clearly explained, and accessible to
  both members.

### 5.5 Messaging

- Text chat is available only between matched members.
- Support message delivery status, unmatch, block, report, and conversation
  deletion controls.
- Provide rate limits and anti-spam controls.
- Offer optional AI-generated conversation suggestions based on visible
  profile details and the current conversation, only after the member
  requests them.
- Suggestions must be editable, non-deceptive, respectful, and clearly
  presented as drafts.
- Do not train models on private messages unless a separate, explicit,
  revocable consent flow is approved.
- Do not use private messages for advertising targeting.

### 5.6 Safety and trust

- Provide visible block and report actions on profiles and in chat.
- Allow members to leave a conversation immediately.
- Support report categories such as impersonation, harassment, suspected
  underage account, scam, and unwanted content.
- Confirm receipt of a report and show its status where practical.
- Maintain documented moderation procedures, escalation paths, and appeal
  handling.
- Provide optional date-sharing tools that let a member share meeting details
  with a trusted contact.
- Include reminders not to share financial details, passwords, or precise
  home addresses with new matches.
- Provide a safety center with practical guidance and emergency-resource
  links appropriate to the launch market.
- Do not promise that verification, AI moderation, or date sharing guarantees
  safety.

### 5.7 Notifications

- Support configurable notifications for matches, messages, safety updates,
  and account changes.
- Allow members to turn off non-essential notifications.
- Use discreet notification previews by default where the operating system
  allows it.
- Do not use guilt, shame, or urgency to drive engagement.

### 5.8 Accessibility and inclusion

- Support screen readers, scalable text, sufficient contrast, keyboard
  navigation on web, and captions for supported media.
- Avoid requiring color alone to communicate status.
- Use respectful, inclusive language.
- Let members describe themselves using available options without forcing
  unnecessary categories.
- Ensure matching settings are based on the member's own preferences, not
  assumptions about identity.

### 5.9 Paid features

The first release should be usable without payment. If paid features are
added:

- Clearly label prices, renewal terms, and cancellation steps.
- Do not sell safety, basic reporting, or account deletion.
- Do not make payment a requirement to see or use core safety controls.
- Avoid misleading claims about guaranteed matches or relationship outcomes.

## 6. Screens and navigation

1. **Welcome and sign-up** — eligibility, account creation, verification,
   consent.
2. **Profile setup** — photos, bio, prompts, interests, intentions.
3. **Discovery** — profile cards, like/pass actions, filters.
4. **Curated suggestions** — optional recommendations with plain-language
   reasons.
5. **Likes and matches** — incoming interest where supported, mutual matches,
   match status.
6. **Chat** — messaging, conversation prompts, safety actions.
7. **Date planning** — optional plan sharing and trusted-contact controls.
8. **Profile and settings** — profile editing, privacy controls,
   notifications, account deletion.
9. **Safety center** — reporting, blocking, help, appeal, and safety
   information.
10. **Admin console** — restricted tools for moderation, support, and audit
    review.

## 7. Data model

Minimum logical entities:

- `User`: id, account status, sign-up channel, age-eligibility status,
  created_at.
- `Profile`: user_id, display name, bio, location area, visibility settings.
- `ProfilePhoto`: id, user_id, storage reference, order, moderation status.
- `PromptAnswer`: id, user_id, prompt, answer, visibility.
- `Interest`: user_id, interest_id.
- `Preference`: user_id, selected age range, distance range, discovery
  settings.
- `Like`: actor_user_id, target_user_id, created_at, state.
- `Match`: id, user_a_id, user_b_id, created_at, state.
- `Message`: id, match_id, sender_id, encrypted content reference, created_at,
  moderation state.
- `Block`: actor_user_id, target_user_id, created_at.
- `SafetyReport`: reporter_id, reported_user_id, category, status,
  created_at.
- `Verification`: user_id, verification type, status, provider reference,
  retention metadata.
- `Subscription`: user_id, plan, status, renewal metadata.
- `AuditEvent`: actor, action, timestamp, limited operational metadata.

Apply data minimization, access controls, retention schedules, and deletion
workflows to every entity. Keep precise location data out of public profile
responses.

## 8. API outline

Example REST endpoints; implementation may use another API style.

- `POST /v1/auth/signup`
- `POST /v1/auth/verify`
- `GET /v1/me`
- `PATCH /v1/me/profile`
- `POST /v1/me/photos`
- `GET /v1/discovery`
- `POST /v1/likes`
- `POST /v1/passes`
- `GET /v1/matches`
- `POST /v1/matches/{matchId}/messages`
- `POST /v1/users/{userId}/block`
- `POST /v1/reports`
- `PATCH /v1/me/preferences`

## 9. MVP scope

### Include

- Adult-only sign-up and account controls.
- Profile creation and editing.
- Preferences and basic discovery.
- Likes and mutual matches.
- Match-only text chat.
- Optional profile prompts and AI writing suggestions.
- Block, report, moderation queue, and account deletion.
- Basic admin console with restricted access.

### Defer

- Video and voice calls.
- Events and group meetups.
- Social or professional networking modes.
- Paid tiers.
- Advanced recommendation models.
- Automated identity checks beyond a carefully reviewed provider integration.

## 10. Acceptance criteria

- A new eligible member can sign up, create a profile, set preferences, and
  enter discovery.
- A member cannot message someone unless a match exists.
- A match is created only after mutual interest.
- A blocked member is no longer shown to the blocker and cannot message them.
- A member can report a profile or message from the relevant screen.
- AI suggestions are never published or sent without explicit member
  approval.
- Members can pause discovery, control notifications, and request account
  deletion.
- Recommendations display understandable, non-sensitive reasons where
  available.
- Moderators can review reports using least-privilege access and record an
  outcome.
- Automated moderation decisions have an appeal path.
- Tests verify that precise location is never exposed in public profile
  responses.

## 11. Launch checklist

- Confirm product name, branding, and original visual design.
- Review age-gating, privacy, consumer-protection, and safety requirements for
  each launch market.
- Publish clear terms, community rules, privacy notice, and AI-feature
  disclosures.
- Test reporting, blocking, appeals, account deletion, and data-retention
  workflows.
- Conduct accessibility, security, abuse, and load testing.
- Train support and moderation staff.
- Launch with a monitored pilot before broad availability.

---

## Appendix — client status at v0.5.0 (offline build)

Legend: **met** in the shipped client · **partial** · **server/ops** scope
(not implementable offline) · **deferred** per §9.

| § | Requirement | Status |
|---|---|---|
| 3 | Adult-only sign-up, 18+ gate | met (age validated ≥ 18) |
| 3 | Report suspected underage | met (report category) |
| 4 | Sign-up → profile → discovery → like → match → chat | met |
| 4 | Unmatch / block / report | met |
| 4 | Date planning + safety tools | partial (safety center; plan sharing server) |
| 5.1 | Email sign-up, sign-in/out, deletion | met |
| 5.1 | One-time-code verification, recovery | server |
| 5.2 | Name, age, approximate distance, bio, prompts, interests | met |
| 5.2 | Photos with ordering/removal | deferred (needs storage) |
| 5.2 | Languages, per-field visibility, verification badge | deferred |
| 5.2 | Report a profile or bio | met |
| 5.3 | Age range, distance, exclude passed/blocked | met |
| 5.3 | Curated suggestions with reasons | deferred (§9 advanced models) |
| 5.3 | Pause discovery / hide profile | met |
| 5.4 | Like/pass, mutual-only match | met |
| 5.4 | No default expiry timer | met (countdown removed at v0.5.0) |
| 5.5 | Match-only chat, delivery status | met |
| 5.5 | Unmatch, block, report, delete conversation | met |
| 5.5 | Suggestions only on request, editable drafts | met (chips are drafts) |
| 5.5 | Rate limits, anti-spam | server |
| 5.6 | Block/report on profiles and in chat | met |
| 5.6 | Report categories + receipt confirmation | met |
| 5.6 | Safety center + reminders | met (static guidance) |
| 5.6 | Moderation queue, appeals, escalation | server/ops |
| 5.6 | Date sharing with a trusted contact | deferred |
| 5.7 | Configurable notification categories | met (settings + local match notification) |
| 5.7 | Discreet previews, no urgency copy | met |
| 5.8 | Screen readers, scalable text, no color-only status | met (content descriptions, text stamps) |
| 5.8 | Captions, keyboard navigation | n/a (no media player, no web) |
| 5.9 | Free first release | met |
| 6 | Welcome, discovery, matches, chat, settings, safety | met |
| 6 | Profile setup photos, date planning, admin console | deferred / server |
| 10 | Sign-up → discovery, match-only messaging, mutual-only match, block hides, report from screen, drafts never auto-sent, pause/notifications/deletion, no precise location | met |
