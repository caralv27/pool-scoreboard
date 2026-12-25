# Pool Scoreboard — launch plan and feature roadmap

Updated: 2026-12-24
Status: active — M0 code and Android/JVM verification ready; iOS runtime gate blocked. Later milestones remain planned.

## 1. Goal and release strategy

Build an offline-first Android/iOS Kotlin Multiplatform pool companion that makes it easy to keep score at the table, retain a useful history, and agree on shared results.

Ship in usable increments, not one large release:

1. **Private alpha:** guest-friendly offline quick scoring and history, initially singles.
2. **Feature-complete scoring beta:** detailed mode, fixed 2v2, all agreed game/match formats, reliable offline recovery.
3. **First public release:** beta features plus account backup/sync, QR connections and match invitations, and mutually confirmed results.
4. **Follow-up releases:** venues, leaderboards, then tournaments. These must not block the first public release.

No fixed deadline was supplied. Android and iOS are both public-release targets. A milestone is complete only when its acceptance checks pass; compilation alone is not release qualification. Do not estimate calendar dates until the integration spike and initial scoring slice expose actual effort.

## 2. Confirmed product decisions

| Area | Decision |
| --- | --- |
| Platforms | Existing KMP app in `pool-scoreboard`; Android and iOS. |
| Guest access | Start playing without registration, including on first launch without internet. |
| Games | 8-ball, 9-ball, 10-ball, and casual/house rules. |
| Scoring modes | Quick: rack outcomes and fouls. Detailed: optional shot-by-shot inputs. Both in first public release. |
| Rules | Manual outcomes, not an automatic referee. Presets help labeling; players decide penalties and winners. |
| Match formats | Open-ended, race-to-N, and best-of-N. |
| Participants | Singles and fixed teams of two. No rotating lineups or substitutes within a match initially. |
| Recording | One designated scoring device per match. Other players view synced data and approve results. |
| Offline | Start, score, pause/resume, finish, and review local/downloaded history without connectivity. |
| Social | Profile QR connections and match QR invitations, with shareable links/codes as fallback. |
| Confirmation | At match end, one registered representative per side approves the exact result revision. Singles require both players. Guest teammates are allowed. |
| Priority | Scoring first, social second; venues, leaderboards, and tournaments later. |

### Working defaults, not additional user commitments

- Keep the existing Laravel backend in `../pool-scoreboard-api`; use `../dobify-api` only as a read-only PowerSync reference. Do not couple the applications or their production data.
- Preserve existing English/Spanish localization, theme settings, individual account lifecycle, and module-owned dependency injection.
- Matches are private to participants by default. Public identity/ranking participation will be opt-in when leaderboards are designed.
- Confirmation establishes agreement between participants, not proof of skill or protection against collusion. Competitive ranking eligibility is a later, separate decision.
- Use in-app pending invitations/confirmations first. Push notifications, chat, monetization, and media uploads are not launch requirements.

## 3. Current foundation and evidence

Read-only inspection on 2026-12-24:

- App: `/Users/carlosalvarado/Projects/pool-scoreboard`, clean `main`, HEAD `6c7faf151e8079c2e909623a814242936cf85cdd`; one worktree. Local `origin/main` matches HEAD; no fetch/pull performed, so remote freshness is not established.
- Backend: `/Users/carlosalvarado/Projects/pool-scoreboard-api`, clean `main`, HEAD `10f823cd7460f5fb4021ce9de07dbdaa6ce3c95a`; one worktree. Same remote-freshness limitation.
- Reference: `/Users/carlosalvarado/Projects/dobify-api`, `develop` at `1adf6e55237cb8489788cf08862eacf9cf014781`, with an unrelated modified `PublicReceiptController.php`. Preserve it and all existing worktrees.
- App already has Compose Multiplatform, Koin, Ktor, account/settings/Home domain-data-feature boundaries, secure platform token storage, and English/Spanish resources. No PowerSync dependency is currently declared in the version catalog.
- `shared/.../App.kt` currently sends signed-out users to login and shows a blocking connection screen for `AuthState.Unavailable`. That shell is incompatible with guest/offline play and must change without weakening account-only operations.
- Backend already has registration, verification, Sanctum sessions, account management, and unversioned API routes. Pool-specific tables/endpoints are not present in the inspected routes/migrations.
- Dobify demonstrates client UUID uploads and tenant-filtered PowerSync streams. Reuse the integration pattern, not its tenant permissions, business models, or whole controllers.
- Earlier template task notes contain Android verification and unresolved iOS runtime qualification. Those are historical evidence, not proof that this roadmap or a future release works.

During the initial planning-only inspection, no builds, tests, database mutations, dependency installations, implementation edits, branch changes, or deployments were performed. Subsequent M0 implementation and verification are described in section 11.

## 4. First-public-release experience

### Play and score

- Home emphasizes **New match** and **Resume match**, not account management. History and player connections remain easy to reach; profile/settings are secondary.
- Create/select local player names or previously downloaded connected players; distinguish guests from registered identities.
- Select game, singles/2v2, format/target, scoring mode, and optional house-rule notes. Remember useful setup defaults without requiring a long setup form.
- Large score controls, named/color-distinguished sides, active rack, clear undo, pause/resume, explicit finish/abandon, and an optional keep-screen-awake toggle while scoring.
- Quick mode: award a rack, record a foul against a side and optionally a player, choose an optional foul category, and correct mistakes.
- Detailed mode: record shooter, potted ball(s), miss, safety, foul, and manual turn change. Offer a small set of optional categories such as scratch, wrong first contact, no rail, and other. A shot can carry a foul without counting the same foul twice.
- Record breaker/starting side manually. In doubles, allow manual shooter selection; do not assume one universal rotation rule.
- Rack and match outcomes remain explicit. A foul does not automatically subtract a point, change a turn, or decide a rack. A loss-of-rack decision can be recorded explicitly.
- Detailed inputs need not form a legally complete reconstruction. Mark incomplete tracking and never present missing shots as zeros in accuracy/foul-rate statistics.

### Format and history semantics

- Distinguish a rack from a match: rack wins accumulate toward the match result. A casual session can contain an open-ended match; do not build a separate session-management subsystem initially.
- Race-to-N ends at N rack wins; best-of-N uses a positive odd N and ends at `floor(N / 2) + 1` wins. Prevent accidental extra racks unless an explicit correction/reopen is performed.
- Open-ended matches finish when the scorer chooses and may finish tied. Ties are not losses. A void/re-rack awards no win. Abandoned matches stay in history but do not count as completed wins/losses.
- History includes final score, participants/lineup, game/format, time, rack breakdown, fouls, optional shot log, and local/shared status.
- Personal records show matches and racks separately, plus head-to-head and foul counts. Separate game types, singles/team records, and private versus confirmed records. Do not invent individual wins from a doubles team result without a clear label.
- Provide correction/undo before submission. After submission, edits create a new revision instead of silently changing an approved result.

### Connections and agreement

- Profile QR/link initiates a connection request; the other person explicitly accepts. Scanning does not silently add a friend or join a match.
- Match QR/link invites a player to a specific side/slot. The invitee sees the match and explicitly joins. A guest placeholder becomes a registered participant only through an explicit claim accepted by the relevant users; never merge identities by name.
- Use expiring, revocable invitations and server-side membership checks. QR contents contain no account tokens or private email addresses. A manual code is an alternative, not a bypass of acceptance.
- A match can begin with placeholders and be linked while still a draft. Submitted roster/result changes create a fresh revision. Historical guest results never become confirmed or ranked merely because a name was linked.
- A representative on each side approves the final score, roster, and rack breakdown once. Approval is by distinct accounts from opposing sides; a person cannot confirm for both sides. Guests can play, but a side with no registered representative cannot produce a mutually confirmed result yet.
- Display private/local, upload pending, awaiting opponent, confirmed, disputed, and voided states clearly. Keep match lifecycle, sync status, and agreement status as separate fields, not one overloaded enum.
- Dispute preserves the submitted record. The scorer can submit a correction for fresh approval; no automatic winner adjudication or timeout-as-consent.

## 5. Offline and trust contract

| Operation | Offline behavior |
| --- | --- |
| First launch, new local match, scoring, finish | Works without account/server access. Persist before showing success. |
| History and known players | Works for data actually stored on this device; disclose missing/not-downloaded history. |
| Existing account unavailable/expired | Continue local play; account-backed sharing waits for successful reauthentication. Never clear local scores on network failure. |
| New account or initial sign-in | Requires internet; never a prerequisite for local play. |
| Scan QR | Can capture/store a pending link/code locally; identity, expiration, connection acceptance, and match membership are not trusted until server validation. Guest scoring remains available meanwhile. |
| Submit/approve result | Can record a durable pending action against a known exact revision; not confirmed until the server accepts both sides' actions. |
| Rankings, new venue search, tournament enrollment | Online-dependent later features; cached views must be labeled stale. |

- No peer-to-peer, Bluetooth, nearby discovery, or simultaneous offline editing in this release. PowerSync syncs through the backend/service after reconnection; it does not connect two offline phones directly.
- Bind draft scoring to one recorder/device. Another device, even for the same account, cannot silently become a second offline scorer. Changing recorder is an explicit online handoff while no conflicting pending work remains; handoff can be deferred from v1.
- Use stable client-generated IDs, transactional writes, deterministic per-match event ordering, idempotent uploads, and tombstones/void markers where needed. Never use device clock order alone to resolve outcomes.
- Stale edits/approvals must be rejected visibly, not applied with last-write-wins. Submitted revisions are frozen; corrections invalidate earlier approvals.
- Server validates recorder ownership, participant membership, roster, format bounds, allowed state transitions, and revision on writes. Clients cannot author confirmed status, public totals, or ratings.
- Retry transient failures with backoff. Persist actionable permanent rejections without losing local history or indefinitely blocking unrelated uploads; design and test the SDK queue acknowledgement strategy in the sync milestone.
- Guest storage and each account's cached/shared data must be isolated. Explicitly offer guest-history import when signing in; preserve IDs and make repeated imports safe. Signing out or changing accounts must not leak another account's history or upload its pending data under a new identity.
- Local-only data is not a cloud backup and can be lost on uninstall/device loss; disclose this. Do not promise continuous mobile background sync. Sync on foreground/resume and opportunistically where the OS permits.

## 6. Architecture and provisional data model

Keep the current modular monolith approach. Domain models/use cases stay free of Compose, Ktor, serialization, and PowerSync APIs. Features consume domain contracts; repositories own local persistence and remote integration. Koin declarations remain module-owned, assembled by `shared`.

Introduce modules incrementally rather than creating the whole roadmap upfront:

- `domain/match`, `data/match`, `feature/match`: setup, local players/sides, scoring, event reduction, history, and match details initially.
- `core/database`: shared PowerSync schema/database lifecycle and platform driver composition, with no UI dependency.
- Later `domain/social`, `data/social`, `feature/social`: connections, invitations, and approval inbox. Keep result confirmation semantics in the match domain.
- Split history/player modules only if real complexity justifies it. Add venues/rankings/tournaments only in their own milestones.

Provisional entities: local player profiles and explicit account links; matches; two match sides; participant slots with roster snapshots; racks; ordered scoring events/corrections; submitted result revisions; per-account confirmations/disputes; connections; invitations. Keep team membership as a match lineup, not a permanent club/team system.

Use an event log plus derived current score to make undo and recovery reliable; this is not a request for microservices or a generalized event-sourcing framework. Choose one authoritative representation for scoring inputs and update any local projection in the same transaction. Do not independently upload both mutable totals and conflicting event histories as equal authorities.

PowerSync plan:

1. Use its SQLite-backed database for local reads/writes from the start; do not add a second offline database without a demonstrated need.
2. Store guest records in stable local-only tables so a long-lived guest does not accumulate an unbounded sync queue. Keep local-only and synced tables separate. Never flip a populated local-only table into a synced table; the documented schema behavior can delete its data.
3. On explicit account import, copy guest records into account-scoped sync inputs with stable IDs and a resumable import ledger. Transactions are atomic only within each database; cross-database import needs explicit recovery steps. Verify replay, server acceptance, and interrupted-import recovery before deleting guest recovery copies.
4. Send uploads to Laravel, not directly to the PowerSync service. Start with narrow, validated match/event write contracts and transactional batch handling; submission/confirmation are explicit revision-checked domain commands, not unrestricted row updates.
5. Separate client-editable draft/event inputs from server-owned agreement/aggregate fields. Define exact tables, SDK transaction ordering, and rejection handling in the integration spike before production migrations.
6. Stream only records the authenticated account may see: its own imported history, accepted connections' limited profiles, and matches it participates in. Public profile projections must omit private account data. Access must be enforced in both API writes and sync reads; a client-supplied user/match ID is not authorization.
7. Retain Sanctum for the app API; add a standard short-lived PowerSync credential endpoint using established libraries. Do not replace the existing account system just to add sync.

Target Laravel + PostgreSQL + PowerSync, consistent with the reference approach, but verify the backend's actual database/deployment configuration before infrastructure work. PowerSync Cloud versus self-hosting, region, cost, and production hosting remain explicit deployment decisions, not approved changes.

## 7. Implementation milestones and exit checks

### M0 — integration spike and thin vertical slice

Confirm current repository instructions/baselines, prepare a dedicated app task worktree when implementation is authorized, and an API worktree only when API changes are needed. Preserve all unrelated work; no automatic commit/push/deployment authority is implied.

- Validate a pinned PowerSync Kotlin SDK against Kotlin 2.3.21, Compose 1.10.3, Ktor 3.1.3, JVM test targets, Android, and iOS. Resolve only demonstrated compatibility needs.
- Open a local-only database through existing DI, write/read a tiny record, observe changes, close/reopen, and recover it after a real app restart on Android and iOS.
- Establish match/rack/event contracts and pure scoring tests. Agree the local-only/import table strategy and narrow API write boundary before building on them.
- Sketch the small setup → scoreboard → result → history flow; no venue/map/social redesign yet.

**Exit:** native local persistence works on both targets and dependency/runtime blockers are explicit. This is a bounded spike, not a production sync deployment.

### M1 — private offline quick-scoring alpha

- Make local play accessible independently of signed-in state, retaining account-only authorization elsewhere.
- Add guest players, singles, the four game labels/presets, quick rack/foul entry, undo, pause/resume, finish/abandon, and local history.
- Implement open-ended and race-to-N first; add best-of-N before calling scoring feature-complete. Persist every accepted action atomically, not only when leaving a screen.

**Exit:** from a fresh installation in airplane mode, two people can start, record racks/fouls, correct a mistake, kill/reopen the app mid-match, finish, and find the exact history. Test on Android and iOS. This is the first useful private build, not the full promised public scope.

### M2 — feature-complete scoring beta

- Add best-of-N if not already present, fixed 2v2 with roster snapshots and representatives, and optional individual attribution.
- Add detailed tracking without slowing quick mode. Include shot correction and explicit tracking-completeness indicators.
- Add match/rack distinction, ties/voids/abandonment, history filters, head-to-head, and clearly labeled personal statistics.
- Preserve English/Spanish strings, large touch targets, accessible non-color labels, and dark/light themes.

**Exit:** real-table tests cover singles and 2v2, all formats, manual house rules, and both modes; quick scoring does not require entering every shot. Undo and process-death recovery preserve scores, fouls, and shot logs.

### M3 — account backup and resilient synchronization

- Add backend pool schema, participant/recorder policies, UUID-preserving validated writes, sync credentials, and user/match-scoped streams.
- Add explicit guest-history import and account-isolated database lifecycle. UI continues reading local data during sync outages.
- Show pending/synced/rejected state and understandable retry/re-auth actions. Add reconnect reconciliation and safe replay.

**Exit:** a match created/finished offline uploads exactly once after reconnection; interrupted/replayed uploads do not duplicate events or results. A second authorized device receives it. Unrelated accounts cannot read or write it through API or streams. Import interruption, expired credentials, account switching, and permanent validation rejection cause no silent loss/leakage.

### M4 — QR social and mutually confirmed results

- Add profile connections, per-match invitations, accept/decline, QR generation/scanning, and link/code fallback with native permission-denied handling.
- Add submitted result revisions, one representative per side, approval/dispute inbox, correction/reconfirmation, and distinct personal versus confirmed statistics.
- Support delayed approval after reconnect. Bind each action to the exact roster/result revision; server alone finalizes shared status.

**Exit:** two actual accounts on two devices can connect, join, finish an offline-recorded match, reconnect, and approve the same result. Singles, doubles with guest teammates, stale approval, duplicate submission, rejected/expired invite, dispute, and post-submission edit scenarios behave as specified. No guest or one-sided result is labeled mutually confirmed.

### M5 — first public release qualification

- Test the full foreground/offline/reconnect lifecycle against the actual deployed API and PowerSync service, not only mocks or a local database.
- Verify signed release builds on physical Android/iOS devices, native QR cameras, deep links/verified link associations, schema upgrade/import, and account lifecycle regressions.
- Set final app identity/branding, production HTTPS endpoints, signing/store accounts, privacy policy/support contact, camera explanations, account deletion/retention behavior, and store privacy/data-safety disclosures.
- Provide connection removal, invitation revocation, blocking/reporting appropriate to the social features, and a minimal moderation/support process. Do not allow a blocked user to create new unwanted invitations.
- Add privacy-conscious crash/error reporting without tokens or unnecessary scorecard/account payloads; backups and recovery for server data; a minimal operational check for failed uploads and approval errors.
- Select/approve hosting, PowerSync deployment, budget and region before deployment. Verify database publication/replication readiness and scoped streams.
- Run an actual pool-night beta, including weak connectivity, accidental taps, camera denial, app restart, and a disputed result. Fix data-loss/authorization/result-agreement failures before store release.

**Exit:** no known critical scoring, persistence, privacy, access-control, or confirmation defects; full public scope from section 2 works on both platforms. Store submission, approval, and production deployment are separate actions requiring authorization.

### M6 — pool locations

- Select a venue for a match; search/add a venue with name, address and optional coordinates; favorites/recent venues; cached offline selections.
- Queue offline venue suggestions, but do not publish an unreviewed duplicate as a verified location. Add duplicate detection/merge, report/edit workflow, and moderation.
- Begin with list search; maps, nearby discovery, verified ownership, table counts, opening hours, photos, and reviews are separate enhancements. Do not require location permission to score.

**Exit:** choose a cached venue offline and suggest a new one without blocking play; sync and moderation preserve match references when duplicates merge.

### M7 — leaderboards and competitive eligibility

- Start with confirmed head-to-head/connection standings; then opt-in global and venue boards. Separate game types and singles/team formats.
- Decide rating method, match weighting, minimum activity, ties, seasons, correction/void reversal, and anti-abuse rules before publishing a competitive global board. Do not silently rank by raw win count or treat mutual confirmation as anti-cheat.
- Keep casual/local/guest results out of competitive totals. Clearly distinguish an informational W/L board from a skill rating. Make server-side aggregates reproducible from eligible revisions.

**Exit:** approved results affect each aggregate once; correction/void deterministically reverses or recomputes effects. Privacy opt-out and blocked/deleted identities have defined behavior.

### M8 — tournaments

- First tournament release: organizer-created singles, single elimination, entrants/seeding, venue, race length, bracket/byes, match assignment, confirmed results, and advancement.
- Snapshot tournament rules/roster at start. Add organizer permissions, audited override/dispute policy, withdrawal/no-show handling, and correction rules before automatic advancement.
- Permit local offline scoring for an assigned match, but require authoritative online acceptance before advancing the shared bracket. Never allow disconnected organizers to create contradictory bracket advancement.
- Later: doubles tournaments, round robin, double elimination, table scheduling, public spectator views, recurring leagues and venue-run events.

**Exit:** a small real tournament completes with byes, one offline match, one disputed result, and one withdrawal; retries never advance a bracket twice.

## 8. Test strategy and implementation discipline

- **Pure domain:** every format/target boundary, team roster constraints, manual outcomes, event reduction/undo, foul accounting, incomplete detailed logs, ties, voids, corrections, and confirmation transitions.
- **Persistence/native:** transaction rollback, process death, repeated open/close, guest/account isolation, import replay, schema evolution, active-match recovery. Include Android and iOS runtime evidence.
- **Backend:** policies on every resource, idempotent writes, transactional parent/child handling, recorder binding, stale revisions, distinct opposing approvals, invite lifecycle, no client-authored confirmed/aggregate state.
- **Real sync:** PostgreSQL → PowerSync → both devices; offline writes → Laravel → source DB → both devices. Exercise flaky connections, partial batches, token expiry, permanent rejection, and reconnect after a submitted revision changed.
- **UI/manual:** large controls, double taps, undo, background/foreground, both locales/themes, camera permission denial, link launch while signed out, and offline cold start.
- Retain existing tests. Run the narrow relevant suite after each slice and broader regression gates before beta/public release. Derive actual commands from the current modules; do not claim proposed tasks already exist.
- Record revision/local patch, command, environment, outcome, and exclusions for verification. Framework compilation is not iOS camera/link/runtime qualification; mocked repositories are not end-to-end sync evidence.

## 9. Risks and deliberately deferred scope

Main risks: native SDK/dependency compatibility, iOS runtime qualification, guest-to-account data preservation, stale offline edits, PowerSync read authorization, and scope growth from detailed/doubles workflows. Address them in that order through the milestones rather than postponing persistence until after UI work.

Do not include automatic refereeing, AI/video analysis, live peer-to-peer scoring, chat/feed, payments, permanent clubs, advanced tournament formats, or a rating research project in v1. Exact branding, foul taxonomy, optional detailed metrics, deployment choice/budget, and ranking/tournament policy remain scoped design decisions for their milestone, not reasons to block the quick-scoring alpha.

## 10. Documentation and next action

Canonical roadmap: `docs/pool-scoreboard-launch-roadmap.md` in `/Users/carlosalvarado/Projects/pool-scoreboard`, on `main` with uncommitted changes. At the user's request, the M0 patch was transferred here from `pool-scoreboard-m0`; that worktree is now clean, with its historical build/test outputs retained. The active session has moved back to the main checkout. Do not create a competing implementation plan in the API repository.

**Current authorized action:** implement **M0 only**. Demonstrate native local persistence and report blockers before expanding scope. Production sync/deployment, commits, and publication are not implied approvals. Live progress and rerunnable verification are maintained in task state `pool-scoreboard-m0`.

### PowerSync references consulted

- Kotlin Multiplatform SDK: https://docs.powersync.com/client-sdks/reference/kotlin
- Local-only usage and guest-to-synced migration warning: https://docs.powersync.com/client-sdks/advanced/local-only-usage
- Local reference: `../dobify-api/powersync/sync-config.yaml` and `app/Http/Controllers/CartSyncController.php` at the inspected revision.

The docs support Android/iOS KMP and local-only usage; exact SDK version compatibility with this app is deliberately an M0 test, not an established fact.

## 11. M0 implementation contract

### Foundation slice

- `domain/match` defines game/scoring labels, validated race/best-of formats, fixed singles/2v2 lineup snapshots, and contiguous recorder-sequenced events. The initial reducer covers manual rack wins, fouls, void/re-rack, and append-only undo. It computes draft scores, not persisted match lifecycle, detailed shot statistics, or shared agreement.
- Undo removes the latest still-active scoring action when replaying the log; repeated undo moves further back. Undo markers remain in history. If the target was reached, undo is allowed before a corrected score is entered; extra scoring actions otherwise fail.
- `core/database` owns native drivers and `LocalDatabaseFactory`, registered through module-owned Koin definitions in the existing Android/iOS entry points. It accepts only local-only schemas and safe database filenames. Each returned handle owns a supervised coroutine scope, closed with the database. Callers must own one open handle per file.
- M0 uses a probe schema only in test sources. No temporary probe table is added to the real application's data schema, and no database is opened or account data mutated simply by launching the existing app.
- Tested pin: PowerSync 1.12.0, Kotlin 2.3.21/Compose 1.10.3 unchanged, Ktor aligned to 3.4.0 as required by the SDK. Latest PowerSync 1.16.3 would require Kotlin 2.4.21. Existing account/network mocked regression checks pass; connected backend behavior remains excluded.

### Planned M1 storage and M3 upload boundary

Use stable local-only guest match-definition, participant, and ordered-event tables in one guest database; exact columns/codecs accompany the M1 repository implementation. Match IDs and event IDs must survive restart and account import. The scorer writes a definition/roster or appends an event in a local transaction before reporting success. The event reducer is authoritative for draft totals; do not store independent editable totals. Keep display-name snapshots separate from future registered-account claims.

M3 adds distinct account-scoped synced tables/database rather than changing guest tables from local-only to synced. An import ledger records source match ID, destination account ID, stable imported IDs, and progress. Replaying the same import must not create new IDs or upload another account's history. Do not remove the guest recovery copy until server acceptance/reconciliation is observable. Cross-database copies need resumable ledger steps; they cannot be described as one atomic transaction. Account imports must be explicit and cannot mutate local identity by matching names.

Uploads go through narrow Laravel write operations for match creation/roster and recorder events, preserving transaction grouping and client IDs. Event IDs are idempotency keys, and each match has one recorder/device plus a monotonic event sequence. For retry, an existing identical operation succeeds; the same ID with different content is rejected. Stale sequence/state errors preserve the local record for recovery rather than silently overwriting server state.

Result submission creates a server-validated immutable revision referencing the exact accepted event log and roster; confirmation/dispute references that revision and the authenticated side representative. Agreement status and future statistics are server-owned read projections, never client-writable fields. Permanent rejection handling, queue acknowledgements, read streams, and guest import recovery require real end-to-end tests in M3/M4, not assumptions based on the local M0 probe.

### First scoring flow sketch (M1/M2, not built in M0)

1. **Home:** New match; Resume current match; recent local history. Account access is secondary and cannot block local play.
2. **Setup:** enter/select names → game → format/target → quick/detailed; defaults keep quick singles short. M2 adds a visible singles/2v2 choice with four fixed slots.
3. **Scoreboard:** two large labeled side panels, rack score, foul entry, Undo, pause/resume, and finish. Detailed mode adds a shot-entry panel rather than extra mandatory quick-mode taps.
4. **Result:** final rack breakdown and fouls, optional shot log, local-only/pending status, and explicit correction. No confirmation badge before M4's server agreement.
5. **History:** resume drafts or inspect completed/abandoned results; local versus shared/confirmed records remain distinguishable.

### Rerunnable M0 verification

Run from the implementation worktree with the Android SDK configured:

```sh
./gradlew :domain:match:jvmTest :core:database:jvmTest :core:database:connectedAndroidDeviceTest :core:database:linkDebugTestIosSimulatorArm64 :domain:match:linkDebugTestIosSimulatorArm64 -Dorg.gradle.vfs.watch=false
```

The common database tests execute against the real SDK/driver on JVM and Android, with matching iOS test sources. They cover observation, queue absence, rollback, reopening, additive schema preservation, and local schema/filename guards. iOS test linking is not runtime execution. `RestartPersistenceTest` is skipped without explicit phase arguments, because restart evidence requires two separate instrumentation invocations rather than relying on test ordering.

Install the library test APK and use its isolated test package (not the user's installed app) for process-restart verification:

```sh
adb -s emulator-5554 install -r core/database/build/outputs/apk/androidTest/database-androidTest.apk
adb -s emulator-5554 shell am instrument -w -e class com.example.apptemplate.database.RestartPersistenceTest -e m0Phase write com.example.apptemplate.core.database.test/androidx.test.runner.AndroidJUnitRunner
adb -s emulator-5554 shell am force-stop com.example.apptemplate.core.database.test
adb -s emulator-5554 shell am instrument -w -e class com.example.apptemplate.database.RestartPersistenceTest -e m0Phase read com.example.apptemplate.core.database.test/androidx.test.runner.AndroidJUnitRunner
```

Both invocations must report a passing test; the read checks the persisted record and a different process ID before deleting only its own fixture. Verify the generated instrumentation component if AGP configuration changes. This qualifies the persistence factory through the same DI modules, not a playable scoring app or cross-device sync.

Regression gate for the Ktor alignment and shared DI/packaging changes:

```sh
./gradlew :data:account:jvmTest :data:home:jvmTest :data:settings:jvmTest :shared:testAndroidHostTest :feature:home:testAndroidHostTest :composeApp:verifyDebugComposeResources :shared:linkDebugFrameworkIosSimulatorArm64 -Dorg.gradle.vfs.watch=false
```

Account/Home tests without configured live fixture environment variables do not qualify connected backend behavior. This milestone does not start a backend or touch user records.

### Verification snapshot — 2026-12-24

For the uncommitted M0 patch based on `6c7faf151e8079c2e909623a814242936cf85cdd`, macOS arm64/JDK 21 and Android emulator `emulator-5554` (API 34):

- 47 JVM/Android-host tests passed, including 8 scoring-domain tests and 5 real PowerSync JVM tests. Two live-backend tests were skipped because no live fixture was configured.
- 5 real-driver Android database tests passed. The phase-controlled restart test is intentionally skipped in the ordinary suite; both separate-process write/read invocations then passed, with a force-stop between them and a different reader PID asserted.
- Android debug APK/resource-packaging verification passed. Database/domain iOS simulator test executables and shared app framework linked successfully. Existing native-cache and UIKitView deprecation warnings remain.
- `dependencyInsight` confirmed PowerSync 1.12.0 in the Android runtime graph and Ktor 3.4.0 in Android/shared and account JVM runtime graphs.
- `xcrun simctl list devices booted` failed with CoreSimulator connection refused (exit 72). iOS tests, app-host behavior, and same-file process restart have **not** run; M0's iOS runtime exit gate is still blocked.
- No connected backend, cloud sync, physical device, or playable pool UI is qualified. The installed persistence-test APK is isolated from the user's existing app/account data. During this initial worktree verification, original app/API checkouts were unchanged; nothing committed, pushed, or deployed.

Transfer verification: all 23 changed/new files matched a SHA-256 manifest byte-for-byte when moved into the main checkout. Only documentation location/evidence notes changed afterward. Fresh `:domain:match:jvmTest :core:database:jvmTest --offline` passed all 13 tests in the main checkout; `git diff --check` passed. The API checkout remains clean. **Backend PowerSync credentials, upload endpoints, sync streams, and service deployment are not implemented**; the current factory intentionally opens local-only stores without connecting to a service.

Rerunnable commands are above. Environment-specific DNS workaround and live task coordination are recorded in `~/.local/share/opencode/task-state/pool-scoreboard-m0.md`. Verification on another revision or environment must be rerun rather than inferred from this snapshot.
