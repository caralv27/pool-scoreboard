# Pool Scoreboard — launch plan and feature roadmap

Updated: 2026-12-25
Status: awaiting-review — M0 merged; M1 implemented locally and Android-verified. User confirms improved iPhone appearance; full iOS acceptance and repeat incremental-build verification remain.

## Session handoff — 2026-12-25

**Resume here before reading the historical investigation below.** This update records progress and remaining work; no builds/tests were rerun for this documentation-only handoff.

### Work location and publication

- Repository/worktree: `/Users/carlosalvarado/Projects/pool-scoreboard`.
- Branch: `feat/scoreboard`; HEAD `0edc9157cfe92c1ddaa1c2cc62a4ddcc54cb38c0`, rechecked for this handoff. **M1, navigation, and iOS build changes remain uncommitted**, including new/untracked modules/scripts. Preserve all tracked and untracked work.
- M0 was merged by the user in https://github.com/caralv27/pool-scoreboard/pull/1 . M0's historical iOS runtime qualification gap was not retroactively closed by that merge.
- Canonical continuation note: `~/.local/share/opencode/task-state/pool-scoreboard-m1.md`. Resume this existing checkout/branch; do not start another implementation worktree or refresh it from main/develop.
- No M1 commit, push, PR, cloud deployment, or backend implementation was performed. The old M0 worktree is externally removed/prunable; do not recreate or prune it implicitly.

### Completed implementation

- **Offline M1 scoring:** guest-first singles setup; 8-ball/9-ball/10-ball/house labels; open-ended/race-to/best-of; transactional local persistence; rack/foul/void actions and append-only undo; pause/resume; finish/abandon; immutable closed results; scoring log and history; English/Spanish resources. One active/paused match at a time. Guest history survives account transitions and is not synced/imported automatically.
- **Shared navigation:** one Matches / Account / Settings shell for guests and signed-in users; Account contains auth/profile/verification/recovery/deep links. Match selection, scores, and setup state survive tab/auth transitions. Removed the nested template Home shell/API destination.
- **Shared layout:** one common inset policy in `shared/.../App.kt`: outer `safeDrawingPadding` owns safe areas; inner Scaffold/NavigationBar/NavigationRail add no extra insets. No per-OS layout/config files, compact-nav redesign, typography change, or FormLayout padding change remains. User approved Android's existing appearance; preserve it.
- **iOS build integration:** both IDE paths assemble the framework and package/verify Compose resources, including after cleaning. Debug signing uses the user's team, automatic signing, `com.caralv27.poolscoreboard.dev`, and no Debug Associated Domains. Release distribution configuration remains unqualified.
- **Repeated stale iOS linkage:** latest evidence showed the archive on Ld's command line but absent from its tracked inputs. Folder/archive declarations alone did not fix incremental builds. `scripts/build-ios-framework.sh` now generates `$(DERIVED_FILE_DIR)/KotlinFrameworkBuild.swift` from the archive content fingerprint; spec/project compile it as a normal Swift input. `iosApp/iosApp/iOSApp.swift` prints `Pool scoreboard Kotlin framework: <fingerprint>` at startup. See section 12's final investigation for evidence and verifier coverage.
- **User confirmation:** after that build correction, the user said **"okay now it looks better"** on the real iPhone. Keep the improved layout; this is user-reported visual evidence, not a full device acceptance suite.

### Verification established in the previous session

- Initial M1: 59 JVM/host passes, 2 live-backend skips; 7 Android real-repository passes. Those are historical results for their recorded patch, not a fresh full-suite run after every later change.
- Navigation patch: 10 shared/feature host tests passed; actual Android UI regression against an isolated in-memory API passed guest/login/logout/unverified/unavailable/deep-link paths and setup/score retention.
- Android airplane-mode UI regression passed scoring/fouls/undo/pause, force-stop/restart/resume, finish/history/log, account round-trip, open-ended tie, and abandonment. Separate process PIDs were asserted. Tests used isolated packages, not the user's normal app.
- Shared inset policy: Android title/tab bounds matched the pre-change installed baseline exactly on `emulator-5556` (API 34). This is tested geometry preservation, not all-screen/pixel qualification.
- Final iOS build patch: `env ANDROID_HOME=/Users/carlosalvarado/Library/Android/sdk python3 scripts/verify-ios-compose-resources.py --with-framework --platform iphoneos` passed framework assembly, changed/unchanged generated fingerprint tests, real Swift compile/link with generated source, current fingerprint/LAN origin inclusion, and all 260 English/Spanish resource byte slices. Project lint, shell syntax, and diff checks passed.
- Harness limitations: full `xcodebuild` aborted 134 with cache/FSEvents errors; CoreSimulator refused connections. Standalone linking/resource checks do not prove IDE incremental deployment or iOS runtime correctness. Detailed commands and exclusions remain in sections 11–12.

### Remaining and next session

1. **Verify repeated IDE incremental updates:** build/run iOS, record the startup fingerprint; make an agreed Kotlin-only change, build/run again, and confirm changed fingerprint plus expected UI behavior without cleaning/uninstalling. Record evidence; do not present the current workaround as fully qualified until this boundary is tested.
2. **Complete iOS M1 acceptance:** offline creation/scoring/undo/pause; force-close/reopen/resume; finish/history/log; login/logout/tab state retention; safe-area and keyboard behavior. Preserve existing history; use controlled fixtures rather than normal-account destructive tests.
3. Review the complete local diff and milestone exit checks. M1 is **not yet declared complete**. Commit/push/PR/publication still require explicit user authorization.
4. Detailed scoring/fixed doubles (M2), backend PowerSync/account import/sync (M3), QR/social/mutual confirmation (M4), and production distribution remain future work—not implicitly authorized by this handoff.

**Preserve:** user's `API_BASE_URL=http://192.168.1.4`, `APP_LINK_HOST=192.168.1.4`, Xcode team/scheme edits, shared UI approach, all local history, and unrelated work. Never solve build problems by uninstalling/clearing the normal app. The planning snapshot in section 3 and earlier unsuccessful build fixes are historical, not current checkout state.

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

Historical planning baseline — read-only inspection on 2026-12-24 (superseded for current checkout/implementation state by the session handoff above):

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

Canonical roadmap: `docs/pool-scoreboard-launch-roadmap.md` in `/Users/carlosalvarado/Projects/pool-scoreboard`. The user committed M0 and merged [PR #1](https://github.com/caralv27/pool-scoreboard/pull/1) as `0edc9157cfe92c1ddaa1c2cc62a4ddcc54cb38c0`. M1 is now an uncommitted patch on the user's dedicated `feat/scoreboard` branch in this checkout. The old `pool-scoreboard-m0` worktree retains historical M0 build/test outputs. Do not create a competing implementation plan in the API repository.

**Current authorized action:** implement **M1** locally. Backend sync/social, deployments, and publication of M1 are not implied approvals. Live coordination is in task state `pool-scoreboard-m1`; prior M0 evidence remains historical.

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

M1 implements stable local-only match/roster snapshots and ordered-event tables in one guest database (see section 12 for columns/codecs). Match IDs and event IDs survive restart and must be preserved during future account import. The scorer writes a definition/roster or appends an event in a local transaction before reporting success. The event reducer is authoritative for draft totals; do not store independent editable totals. Keep display-name snapshots separate from future registered-account claims.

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

## 12. M1 local quick-scoring implementation

### iOS local-device signing

Debug uses bundle ID `com.caralv27.poolscoreboard.dev` (UI tests: `.uitests`), automatic signing, and no Associated Domains entitlement. Select your development team for the **AppTemplate** target in Xcode → Signing & Capabilities, choose **Debug**, then run again. Apple must still confirm this candidate ID is available; if it is already registered elsewhere, choose another unique ID and keep `iosApp/project.yml` and the checked-in Xcode project aligned. Changing the app ID installs a separate app; it does not migrate another app ID's stored data.

The Debug profile no longer needs Associated Domains, so local scoring can be tested with a profile that lacks that capability. HTTPS Universal Links are unavailable in this configuration; the existing custom URL scheme remains. Release still uses the original entitlement file and template bundle ID: before distribution, choose/register the production ID, configure the actual associated domain/AASA, and use a development/distribution profile supporting Associated Domains. Debug signing success does not qualify production links or Release signing. Local Xcode-selected team settings are preserved; regenerating with XcodeGen may require selecting the team again.

### iOS resources when launching from Android Studio

The user reports the real-device app works when launched from Xcode, but Android Studio's launch failed with `MissingResourceException` for `values/match_strings.commonMain.cvr`. A local regression reproduced the build-phase gap: under `OVERRIDE_KOTLIN_BUILD_IDE_SUPPORTED=YES`, the old script exited successfully without copying resources into a fresh app bundle. Compose 1.10.3 attaches resource synchronization to `embedAndSignAppleFrameworkForXcode`; skipping that whole task also skipped packaging.

Both the XcodeGen spec and checked-in build phase call `scripts/build-ios-framework.sh`. **Both IDE paths now run `embedAndSignAppleFrameworkForXcode` and `verifyIosComposeResources`, even when the IDE override is `YES`.** The earlier resource-only override fix was insufficient after Clean Project: Swift could not resolve `AppTemplate` because no framework existed in either search directory. The override is not proof that the IDE has already assembled a framework. Gradle's incremental checks, rather than the override, now determine whether compilation/linking is necessary.

The resource-verification task depends on the SDK's `syncComposeResourcesForIos`. This copies resources into the app's Xcode-provided bundle path **before signing** and verifies all four existing/match English/Spanish string bundles. It does not manually copy files onto an installed device or suppress resource exceptions.

Rerun the Android Studio iOS configuration after Gradle sync to install a newly packaged app; there is no need to uninstall or clear local match history. The real-device Android Studio relaunch remains pending user confirmation. The Xcode launch report is user evidence, not a completed iOS scoring/process-death acceptance test.

Rerunnable packaging regression (no device, signing, or native linking required):

```sh
python3 scripts/verify-ios-compose-resources.py
```

With `ANDROID_HOME` set, the current default check passed resource synchronization for `iphoneos/arm64` and `iphonesimulator/arm64` using fresh temporary app directories. It also checks spec/project phase consistency, both dispatch paths (both must include framework assembly), quoted checkout/property arguments, and nonzero Gradle exit propagation. This resource-only check is not a framework build or Swift import test.

The stronger regression checks framework/module/header artifacts, then compiles and links the actual `iOSApp.swift` using the matching SDK, architecture, and Xcode framework search path. It checks that the linked executable includes the generated API origin:

```sh
python3 scripts/verify-ios-compose-resources.py --with-framework --platform iphoneos
# Optional simulator equivalent:
python3 scripts/verify-ios-compose-resources.py --with-framework --platform iphonesimulator
```

The device command **passed** after the user's clean had removed all native framework outputs: the real build phase ran with the IDE override `YES`, created `shared/build/xcode-frameworks/Debug/iphoneos27.3/AppTemplate.framework`, Swift typechecking succeeded for `arm64-apple-ios16.0`, and all four string bundles were packaged. This does not sign, install, launch, or execute the app on a device. Existing FSEvents/cache-directory warnings remained nonfatal. The earlier shared-host/Android packaging checks passed for the previous resource-only build patch; no Android source changed in the clean-rebuild fix. User's LAN API settings in `gradle.properties` were preserved. Full IDE deployment/device behavior remains pending; source and regression checks are local/uncommitted.

### API origin changes and static-framework relinking

The effective origin is generated from `API_BASE_URL` in `gradle.properties`, unless the Xcode build environment supplies an explicit `API_BASE_URL` (forwarded as `-PAPI_BASE_URL`). Scheme runtime environment variables alone do not change Kotlin's compiled constant. `APP_LINK_HOST` is a separate universal-link setting, not the network API origin.

After the user changed the origin to `http://192.168.1.4`, the generated `TemplateConfig.kt` and current native framework contained that IP, but Android Studio's linked `AppTemplate.debug.dylib` did not. Its timestamp was 22:19, before the 22:34 rebuilt framework, despite a 22:36 successful Xcode build log. This supported stale app linkage, not a demonstrated override of the edited property. The source client uses the generated origin and disables redirects.

The XcodeGen spec and checked-in project now explicitly link `AppTemplate.framework` in the app's Frameworks build phase (without embedding the static framework) and declare that framework as the Kotlin script's output. This lets Xcode track framework changes and app relinking instead of relying solely on `OTHER_LDFLAGS=-framework AppTemplate`. Team/scheme/gradle LAN edits are preserved. Rebuild/run the app without uninstalling it.

Historical correction: that directory dependency, and the subsequent archive-file dependency, both proved insufficient for incremental relinking in this Xcode environment. The current generated-Swift-input correction is documented below; do not treat these earlier declarations alone as verified relink protection.

Fresh `scripts/verify-ios-compose-resources.py --with-framework --platform iphoneos` passed framework assembly, actual Swift app linking, linked-executable inclusion of `http://192.168.1.4`, and all four resource bundles. Default resource/dispatch/project-dependency checks passed on device/simulator targets. `plutil -lint` and `git diff --check` passed. Full unsigned Xcode app build was attempted in isolated approved-temp DerivedData, but the harness's `xcodebuild` aborted SIGABRT/134 before the build (FSEvents/cache-directory errors); incremental Xcode relinking and the installed-device URL therefore still require user confirmation. This check does not establish LAN reachability, HTTP/ATS policy, or backend correctness.

### Scope and invariants

- Default app entry is local scoring, independent of account loading, verification, or unavailable saved sessions. Guests and signed-in users share Matches / Account / Settings navigation; authentication and supported deep links appear under Account. Guest settings hide account sign-out actions. Guest history is device-local even for signed-in users; it is neither backed up nor mutually confirmed.
- Setup supports singles, all four game labels, and open-ended, race-to-1–99, and best-of-1–99 (odd) formats. Guest display names are trimmed, nonempty, and at most 80 characters. Detailed scoring and doubles remain M2.
- One active/paused match at a time. Home offers its recovery entry and closed-match history. Active matches accept manual rack wins, foul increments, void/re-rack, and append-only undo. No automatic rulebook adjudication.
- Target-reaching rack wins stop further scoring but allow undo before finishing. Open-ended matches can finish tied. Targeted matches must reach the target to finish; early closure is abandonment. Finish/abandon require confirmation, keep the event log, and make the result read-only. Post-completion correction/reopening is not implemented in M1.
- `domain/match` owns the repository interface, saved-match lifecycle, and replay-based projections. `data/match` owns SQL/codecs/DI. `feature/match` owns setup, side-by-side scoreboard, result/log/history, and its ViewModel. New UI strings are available in English/Spanish and use the existing theme.

### Persistence boundary

`guest-matches.db` is opened once per app process by module-owned DI using the existing platform factory. It is never connected to PowerSync or cleared on logout. Its local-only tables are:

- `guest_matches`: stable UUID, versioned immutable definition JSON (including lineup/name snapshots), lifecycle status, monotonic revision, creation instant.
- `guest_events`: stable UUID, match ID, contiguous sequence, explicit action encoding. Undo appends a marker; it does not erase the original action.
- `guest_device`: persistent guest recorder UUID created transactionally with the first match.

Every mutation runs in a write transaction, checks the caller's expected revision, validates lifecycle/replayed score, then appends an event and advances the match revision atomically. Competing commands from the same revision cannot both succeed. Watch queries read match metadata and ordered event JSON in a single SQL snapshot. UI totals only reflect committed state; failed writes show an error and never optimistically award a point. Unknown codec versions/actions fail visibly rather than resetting data.

### Rerunnable M1 verification

Use JDK 21 and set `ANDROID_HOME` to the local SDK. Offline flags assume dependencies are cached. The isolated application ID/scheme prevent touching the user's normal app/account data:

```sh
./gradlew :domain:match:jvmTest :core:database:jvmTest :data:match:jvmTest :feature:match:testAndroidHostTest :data:account:jvmTest :data:home:jvmTest :data:settings:jvmTest :shared:testAndroidHostTest :feature:home:testAndroidHostTest :composeApp:verifyDebugComposeResources :data:match:connectedAndroidDeviceTest :data:match:linkDebugTestIosSimulatorArm64 :feature:match:linkDebugTestIosSimulatorArm64 :shared:linkDebugFrameworkIosSimulatorArm64 --offline --quiet -PAPPLICATION_ID=com.example.apptemplate.m1test -PAPP_NAME='Pool M1 Test' -PAPP_URL_SCHEME=poolm1test -Dorg.gradle.vfs.watch=false
adb install -r composeApp/build/outputs/apk/debug/composeApp-debug.apk
python3 scripts/verify-m1-android.py --reset-fixture
```

The Python verifier requires an English-language, unlocked emulator, UIAutomator, and a single selected ADB device. It explicitly clears **only** `com.example.apptemplate.m1test`, enables airplane mode, drives the real installed app, force-stops/reopens mid-match, asserts different PIDs and exact recovered totals/fouls, and checks final history/log. It restores the prior airplane setting in `finally`. Fixture history is left for inspection. Do not point it at the normal app or use it as physical-device release qualification.

### Verification snapshot — 2026-12-24, uncommitted M1 on `0edc915`

- macOS arm64/JDK 21; Android emulator `emulator-5554`, API 34: **59 JVM/host passes, 2 live-backend skips, 0 failures/errors**. Includes 7 new real-repository tests and 5 ViewModel tests. Reports under each module's `build/test-results/`.
- **7 Android real-repository tests passed**, no skips/failures; report under `data/match/build/outputs/androidTest-results/connected/`.
- Android APK packaging check passed, including both existing and new match resource bundles in English/Spanish.
- Repository and feature iOS simulator test executables and shared app framework linked successfully after the user freed disk space. Existing native-cache member warnings remain. Initial iOS framework linking failed with ENOSPC; a fresh successful run supersedes that failed build, not the runtime limitation.
- Expanded real app UI verifier passed in airplane mode on the final Android source: create race-to-2, rack/foul entry, erroneous rack/undo, pause, force-stop/reopen (PIDs `15880` → `16349`), resume, target win, finish, and inspect exact history/log; optional account-screen round-trip preserved history; open-ended house-rules tie and best-of-5 9-ball abandonment passed. Earlier narrower smoke also passed (PIDs `13827` → `14358`).
- `xcrun simctl list devices booted` still fails with CoreSimulator connection refused (exit 72), including after disk recovery. **iOS runtime/process-death and physical-device checks remain unqualified.** This is not yet a passed two-platform M1 exit gate.
- No backend code changes, live sync, account import, commits, pushes, deployments, or social features in this patch. Existing account regression tests are mocked; they are not live backend qualification.

### Consistent guest and signed-in navigation

User confirmed the iOS build/API-origin fix works, then reported inconsistent navigation after login. The former guest match/account/settings switch opened a second template Home/Profile/Settings shell for verified users. It is replaced by one auth-independent Matches / Account / Settings shell, using a bottom bar on phones and a rail from 600dp. Account contains login/register/recovery, email verification, profile, unavailable-session handling, and supported account links. The unrelated template Home screen/API is no longer a destination. Settings remain available to guests and show sign-out only when signed in.

The match ViewModel belongs to the outer app owner rather than an auth or tab destination, retaining selected scorecards and pending writes across login/logout. Navigation saves/restores destination state, including partially entered setup names. There is no implicit guest-history import and no database/account-storage change. English and Spanish labels are provided. Redundant in-content account/settings shortcuts and the extra account-to-matches Back link are removed; scorecard/setup Back actions remain.

Actual Android navigation regression uses an isolated app and a temporary in-memory HTTP fixture, not Laravel or real accounts:

```sh
./gradlew :composeApp:assembleDebug --offline --quiet -PAPPLICATION_ID=com.example.apptemplate.navtest -PAPP_NAME='Pool Navigation Test' -PAPP_URL_SCHEME=poolnavtest -PAPI_BASE_URL=http://127.0.0.1:18764 -Dorg.gradle.vfs.watch=false
adb install -r composeApp/build/outputs/apk/debug/composeApp-debug.apk
python3 scripts/verify-navigation-android.py --reset-fixture
```

Use one unlocked English emulator with airplane mode off. The verifier clears only `com.example.apptemplate.navtest`, creates its own ADB reverse on port 18764 (refuses an existing mapping), removes that mapping on exit, and never logs into a real service. It checks the stable shell through guest/settings, setup-tab recovery, login/logout with a live scorecard, account links, unverified users, and unavailable-session recovery after process restart. This is UI/client qualification against a fixture, not live API or iOS runtime qualification.

Fresh navigation-patch checks on macOS arm64/JDK 21: `:shared:testAndroidHostTest :feature:match:testAndroidHostTest :composeApp:verifyDebugComposeResources` passed (10 tests, zero failures/skips). `scripts/verify-navigation-android.py --reset-fixture` **passed** on API 34 emulator `emulator-5556`: guest/login/logout/unverified/unavailable/deep-link navigation, setup and score preservation, no template Home API requests. `scripts/verify-ios-compose-resources.py --with-framework --platform iphoneos` passed framework assembly, actual Swift entry linking, inclusion of the preserved LAN API origin, and English/Spanish packaging; default device/simulator packaging checks also passed. Existing FSEvents and UIKitView deprecation warnings remain nonfatal. Real-device navigation and wide-screen rail runtime checks remain unverified.

The updated `scripts/verify-m1-android.py --reset-fixture` also **passed** against the navigation patch on the same emulator: airplane-mode scoring/fouls/undo/pause, force-stop/restart (PIDs `11647` → `12068`), resume/finish/history/log, Account-to-Matches round-trip, open-ended tie, and best-of abandonment. Only its isolated M1 package was cleared; prior airplane-mode setting was restored. `git diff --check` passed. All changes remain local/uncommitted.

### iOS composition Base64 error after navigation update

User reported `IllegalArgumentException: Symbol ... at index 15 is prohibited after the pad character` during iOS composition. Full stack/device binary was not captured. Local evidence again shows stale app linkage: Android Studio build log `98C53878-9351-416D-BE6E-ADEE77131F33` reports success at 23:05 but contains no app link step; `AppTemplate.debug.dylib` remains from 22:41, while the native framework is from 22:58 and bundled CVRs contain the added navigation strings. No extra framework resource directory was found in that local bundle.

Compose 1.10.3 `StringResourcesUtils.kt` reads each string at offsets/sizes compiled into accessors, then Base64-decodes the record payload. Replaying the pre-navigation `pool_scoreboard` offsets against the new CVRs reproduces invalid Base64 (the English slice includes `pause_match` followed by a newline/partial next record; Spanish also fails). Current generated offsets correctly decode the local bundled strings. This supports mismatched executable/resources rather than corrupt account data; without the full stack and installed binary it is not independent proof of the device's exact throwing call.

The earlier explicit dependency/output on the **framework directory** was insufficient. Spec/project now link the actual static archive `AppTemplate.framework/AppTemplate` and declare that same file as the build-script output. This makes the generated binary a direct linker input rather than relying on a wrapper folder's timestamp. Swift module imports still use the existing framework search path; nothing is embedded, no decoder is relaxed, and no user data is cleared.

Fresh strong device verifier passed framework assembly and actual Swift linking **via the archive path**, with the LAN API origin preserved. The verifier now reads/decode-checks all **260 English/Spanish string slices** at generated offsets and compares them with source XML; device and simulator packaging checks passed. These checks do not execute Compose on iOS or prove Xcode's incremental relink. A fresh full unsigned Xcode build in approved-temp `pool-scoreboard-ios-archive-check` again aborted 134 before building (FSEvents/cache-directory errors). Project lint and diff checks passed. User should rebuild/run; if needed use IDE Clean Build Folder/clean project then rebuild, without uninstalling or clearing app data. Confirm a new app link step and device launch before closing this issue.

### Shared safe-area ownership (reported on iOS)

User explicitly approved the Android emulator layout and rejected changing shared component sizes. Shared compact-navigation/title-padding experiments were reversed, including their temporary geometry assertion. The supplied iPhone screenshot (`Downloads/Screenshot 2026-12-24 at 11.22.12 p.m..png`) shows a large top gap, extra space below bottom-bar labels, and another reserved region below the bar. With the outer `safeDrawingPadding` plus Material Scaffold/navigation defaults, this strongly supports duplicate iOS safe-area reservation; device model/iOS version and live inset measurements are unavailable. It is not evidence of an intentional top app bar, and does not justify shrinking fonts/buttons globally.

An initial `AppWindowInsets` expect/actual workaround used different Material inset configurations on each platform. The user correctly challenged that unnecessary split. It has been removed, including all three new expect/actual files. The current implementation uses **one common policy in `App.kt`**: outer `safeDrawingPadding` owns system insets, and inner Scaffold/NavigationBar/NavigationRail use zero additional window insets on both platforms. Platform-reported safe-area values still differ by device, but layout policy, components, and sizes are shared. FormLayout's 24dp padding, navigation/control sizes, typography, and SwiftUI host remain unchanged.

Fresh local patch checks (same `feat/scoreboard` / `0edc915`, macOS arm64):

- `env ANDROID_HOME=/Users/carlosalvarado/Library/Android/sdk ./gradlew :shared:testAndroidHostTest :composeApp:verifyDebugComposeResources --offline --quiet -PAPPLICATION_ID=com.example.apptemplate.m1test -PAPP_NAME='Pool M1 Test' -PAPP_URL_SCHEME=poolm1test -Dorg.gradle.vfs.watch=false` freshly passed shared tests and Android packaging for the shared inset policy.
- Strong device verifier `scripts/verify-ios-compose-resources.py --with-framework --platform iphoneos` freshly passed archive/Swift linking, LAN origin, and all 260 packaged string slices after removing the platform split. This does not execute the iOS layout.
- Android before/after geometry comparison on API 34 `emulator-5556`, using only the isolated M1 package and no data clear, freshly passed for the shared inset policy. Recorded old installed app geometry, built/installed current shared policy with the documented M1 test ID/name/scheme, force-stopped/reopened, and compared UIAutomator bounds. Title remains `[63,195][599,290]`; Matches `[107,2253][238,2295]`; Account `[477,2253][603,2295]`; Settings `[843,2253][970,2295]`. Snapshot working file is approved-temp `pool-android-insets-baseline.json`; recover evidence from these recorded values if temp is lost. This establishes unchanged tested Android title/tab geometry, not pixel equality or all-screen qualification.

Rerun geometry capture with `adb exec-out uiautomator dump /dev/tty` after launching `com.example.apptemplate.m1test/com.example.apptemplate.MainActivity`, comparing `text`/`bounds` for those four labels at the same emulator configuration. User must rebuild/run iOS and compare its spacing with the supplied screenshot; native runtime, landscape/keyboard, and notch/home-indicator acceptance are still pending. No normal app uninstall/data reset or backend changes were performed.

### Incremental iOS builds still omitted changed Kotlin archive

After the user again reported unchanged spacing, fresh local evidence showed Android Studio's `AppTemplate.debug.dylib` remained from **23:11:25**, while the Kotlin archive containing the shared inset policy was from **23:34:22**. Successful build log `B8E3175C-BD7D-4D6D-96BA-CDF6C2FFCB34` at 23:36:43 contains no app link step. The preceding log `D368D01F-0247-4176-BA3C-2804A6924F2D` contains a transient `maxWidth` compilation failure; current source uses it correctly inside BoxWithConstraints and fresh framework compilation passes. Do not infer a current source error from that old log.

The newest XCBuild manifest `7c6209c34f5aab38c5b94fe62bca116f.xcbuilddata/manifest.json` explains why the earlier dependency fixes failed: the Kotlin archive appears in the Ld **arguments**, but not in Ld's declared **inputs**. Merely declaring it as a script output and link-phase file did not invalidate the app link. This establishes stale local app output, not independent inspection of the installed phone binary.

The Kotlin build script now generates `$(DERIVED_FILE_DIR)/KotlinFrameworkBuild.swift` containing the actual archive's SHA-256 content fingerprint. It rewrites that source atomically only when content changes. Spec/project declare it as a script output and a compiled Swift source, so a changed Kotlin binary also changes a normal Swift compiler/object/link input. Nothing touches checked-in Swift source at build time. `iOSApp.swift` prints `Pool scoreboard Kotlin framework: <fingerprint>` on startup, allowing the loaded app to be identified instead of guessing from a successful build badge. This is native build integration only; UI components and inset policy remain shared.

Fresh `scripts/verify-ios-compose-resources.py --with-framework --platform iphoneos` passed fake-IDE tests for changed/unchanged archive fingerprint generation, quoting/failure propagation, project/source-output declarations, actual device Swift compilation/linking **including the generated source**, presence of the current fingerprint and LAN origin in the linked executable, and 260 resource byte-slice checks. `plutil -lint`, shell syntax and diff checks passed. Full Xcode incremental execution/device install/appearance remain unverified in the harness; the new native startup marker and a fresh link step must be confirmed on the user's next run. No further padding/size changes, Android changes, app data clearing, or deployment by the agent.

Subsequent user report: **"okay now it looks better"** on the iPhone. This confirms user-observed visual improvement after the latest build correction. It does not independently verify the startup fingerprint, two consecutive Kotlin-only incremental builds, measured safe-area values, or full iOS scoring/process-restart acceptance. No additional layout changes requested.
