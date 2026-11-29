# NeoForge Migration

## Scope And Contract

Source: commit 2bf37fb729d7ae4ff39f81cd80e20be49455b97c, Minecraft 1.20.1 Forge.
Target: Minecraft 1.21.1 NeoForge, Java 21, new worlds only.
User approved: same repository, separate branch/worktree; preserve existing domain/package ownership,
gameplay, values, presentation and cuisinejournal identity. No multi-loader abstraction or redesign.
No commit/push/release, existing instance deployment, or old-world opening.

Design Gate: pass-with-notes (2026-10-23). Existing game design is inherited, not redesigned.
Feasibility: target platform and Skills release exist. API/data/render/network changes are evidence tasks;
runtime fidelity is unverified. Missing behavior or a required gameplay deviation returns to the user.
Latest user decision (2026-10-23): complete the full port, including third-party food integrations
for the actual installed 1.21.1 test instance, Lychee and the independent food-interaction-recipes
runnable artifact. This supersedes earlier deferrals. The isolated source trees are unfinished work,
not out-of-scope components. No empty artifacts or blanket re-registration as proof of compatibility.
The original read-only 1.21.1 inventory contained 95 JARs. The 2026-11-27 scan contains 100 top-level JARs. The maintainer's local workspace records host versions and per-mod support in `docs/compatibility/模组兼容内容速查.md` and `docs/compatibility/installed.json`. The reproducible Neo host checks use the selected artifacts in `gradle/neo-hosts.sha256` and the `neoHostMods` Gradle property. See [building](BUILDING.md). The full ABI audit reports missing or incompatible targets separately from gameplay evidence.
User replaced the old noncombat Youkai3.0.8 host with the explicitly approved unofficial
Youkai's Homecoming4.2.16 NeoForge port; its file and digest are authoritative in DECISIONS.md.
Old-host findings do not certify or reject this replacement. Noncombat-host adaptation is deferred.
Uninstalled/absent hosts and alternate ports are not silently added. Auxiliary integrations are
inventoried separately, never silently counted as ported. Preserve original no-deployment boundary.
Latest user approval: remove the 30 isolated hooks whose actual hosts are absent, with their
12 dedicated workstation files. Inventory entries retain baseline hashes, absent targets and Git
restore references; removal is not completed compatibility. Shared installed-host behavior remains.
Workflow is now batch implementation, concentrated compile/static contracts, then unified runtime
acceptance and fixes. Registration/compilation alone must not be reported as finished compatibility.

## Migration Matrix

| Capability | Invariant / Acceptance | Implementation | Automated Evidence | Runtime Evidence |
| --- | --- | --- | --- | --- |
| Build and identity | Official MDK, Java21, same mod IDs and licenses; two runnable artifacts | Both artifacts build; full acceptance still outstanding | Structure/architecture/contract/isolation checks run; latest full test status and artifact hashes are authoritative in CURRENT_STATUS, not compilation alone | Core/host dev server, standalone/dual-install dev servers and real integrated client launched |
| Platform lifecycle | Registration, events, config, commands, sides | NeoForge lifecycle/events/config/commands compile | Full build after authorized host repairs passed with23 platform tests; later targeted fixes/results distinguished in CURRENT_STATUS | Core+Skills and selected dev-host server startup/save/stop passed within earlier scopes; latest runtime acceptance belongs to user |
| Item data | Quality/author/batch/portions survive copies, crafting, save/load with Data Components | Component identity/inheritance and registry codecs ported; exact Blazier slots, native copper-cup data map, Cookery processing and portable ingredient ownership restored | Latest platform/architecture/type-flow results in CURRENT_STATUS; broad identity audit still needed | Actual host BE codecs pass within named scopes. Native steamer split preserves ready components; unfinished portable basket actually placed by BlockItem.place then cooked/claimed retains original supplier and sources. Whole-server restart and wider pipes pending |
| Player/world persistence | Progress, skills, food slots, flavors, delivery, calendar | ProfileStorage retains per-player compressed NBT/atomic replacement; registry-aware SavedData factories and food-state v4 ItemStack codecs implemented | TemporaryFood tests check current/old/future schema guards; Skills/profile and daily challenge definitions have save/load assertions. These are not whole-process restart tests | Named host BE/SavedData codec evidence retained; new-world full stop/start remains user pending |
| Vanilla food mode | Existing hunger/saturation, overflow, skills and perfect rules | Component-eat quality and Twilight shared-cap/HUD hooks restored; broader parity pending | PlacedFood38, CakeTea233 and NutritionOverflow241 passed | Actual perfect cake bites and real survival overflow HUD passed; Twilight original body suppressed for60 frames while fallback remains callable |
| Valheim food mode | Slots, health, regen/combat, effects and expiry | Core API/component/food scopes ported; broader gameplay pending | Platform regressions passed; broad gameplay acceptance incomplete | Native cocktail admission/consumption passed; integrated server mode switch, food-slot snapshot,960/1600 HUD and regen indicator inspected; combat/long-run/external multiplayer pending |
| Production | Actual inputs/results/claim ownership, vanilla crafting/furnace/smoker/campfire | Registry-aware production/extraction ported; Cookery steamer actual cooking-delta speed and tray matched environmental duration comparison ported, alongside previous host paths | Latest production/architecture/workstation/type-flow results in CURRENT_STATUS; live capability checks retained; ModifyExpressionValue invocation selectors checked | Steamer open lid/cold/stack sealing, four exact suppliers, portable continuation pass; tray roof/drying/rain-wetting/native nineteen-tick steps/partial claims/capability simulation/extraction/drop calculation pass. Earlier named host scopes retained. Client/network/restart and wider automation pending |
| Progression/quality | Preserve core growth; explicit user-approved Brewery target-version mapping | Core growth ported, broad acceptance pending. Brewery native0/1/2/3/4 maps to0/1/2/3/5 stars; today/perfect promotion only native1..3, capped3 | B005334 policy checks passed; latest full suite result in CURRENT_STATUS | Actual Brewery five grades preserve native effects, poor/aged exclusive grades and selected mapping in host-repair smoke; wider progression acceptance pending |
| Catalogue/recipes | Discovery, ingredients, portions, recipe/data reload | RecipeHolder/registry-aware catalogue ported; native copper map and Cookery output/type identities restored. User-approved Youkai10 tea item recipes corrected from fluid kettle type to native FD cooking before decoding; all other fields retained | Recipe-path39 tests include exact10 actual host JSON corrections, equality except type, idempotence and custom/fixed recipe guards; other scoped catalogue tests retained | Latest runtime tea loading/crafting awaits user, no game launch this round. User cancelled KitchenKarrot legacy-format patch before implementation; host recipes remain unchanged with possible loading failures as a known limitation, not a pending decision. Existing hooks/final-bottle repair retained |
| Flavors/categories | Empty defaults, schemes/editor/import/export and rollback | FlavorPresets/GlobalCategoryStore, SchemeStore and native payload handlers retained; shared CatalogueEditCoordinator covers edits/export/reload with rollback and stale-session guards | FlavorSystem76, FlavorRepair77, FlavorEditorInteraction32, SchemeStore67 and BundledSchemes105 passed in previous full suite; coordinator tests cover lease exclusion/coalescing and failed-rebuild rollback. Latest full result in CURRENT_STATUS | Actual editor/import/export/reload/rollback and multiplayer UI flows remain user pending |
| Skills | Two trees, synced points, rewards, shields, mode switching | 0.19.2 integration compiles; payload projection ported | Parser/tree/prerequisite/effect/shield regressions passed | Dedicated categories and actual integrated client Skills projection/mode transition passed; purchases and detailed tree UI pending |
| Challenges/honors | Calendar, goals, durable rewards, badges | DailyChallengeHistory uses registry-aware SavedData; ChallengeManager/ChallengeRewards retain objectives, reward dispatch and durable profile honors; advancement reward lookup uses current holder API | DailyChallenge/Calendar platform regressions and Honors66 passed in previous full suite; scoped assertions include frozen daily definitions/save-load, attempt/period transitions and owned-badge selection. Latest full result in CURRENT_STATUS | Real completion/reward delivery/UI and whole-process persistence remain user pending |
| Network | Payload codecs, permissions, chunking, deltas, edits, failures | Native NeoForge payload transport, registry-aware item codec and fragmentation ported, protocol 1.21.1-48 | Direction/limit/reassembly tests passed | Actual integrated new-world handshake, rules/Skills/catalogue/directory/food snapshots passed with transport enabled; external multiplayer pending |
| Client UI | Journal/settings/editor/tooltips/toasts/HUD, same design | Rendering/narrow sidebar text fit ported; notification subject now resolves milestone/challenge definition translations rather than treating achievement IDs as items | Targeted client presentation platform test91 assertions passes including real en/zh keys, daily and unknown fallback; previous integrated harness12 checks/5 screenshots retained | Previous journal/HUD render evidence remains limited; updated home_cook label render, settings/editor/viewer flows await user acceptance, no client launched this round |
| Generic unification | Explicit groups, priorities, reload/coordinator and vanilla outputs | Current id-based stack outputs supported without touching component/condition IDs | Expansion46 and installed-content13253 passed in full command | Broad in-world unification/reload acceptance pending |
| Independent interaction display | Separate functional artifact, no shared runtime class identities | Relocated standalone source generator/build active; separate runtime tests exclude journal-only dependencies | Both source sets compile; artifact class-isolation and no-test-code checks passed | Standalone8/dual10 checks passed: actual mod set, no Skills dependency in standalone, generator ownership,5 real Lychee recipes, no accumulation after reload; client viewer pending |
| Third-party food hooks | Actual installed host ABI, production/eating/quality/speed/portions/unification behavior |141 original hooks registered;5 replacements with prior evidence,1 platform replacement awaiting behavior;30 absent-host hooks removed with user approval.218 current registrations include three authorized host repairs; full installed-host batch acceptance pending | BrazilianDinner retained as required absent-host/retired-resource check, not disabled or compatibility-certified. Latest compile/full suite results in CURRENT_STATUS. Original identities remain accounted for | Host-repair dev server114 checks passed: final Herbal/Karrot bottles apply original effects, disabled switch still respected, silo actual output delivered/overflow dropped without duplication, Brewery mapped grades keep native effects. Full batch/client/network/restart acceptance remains |
| Lychee-specific display | Real display recipes and interactions, no gameplay reward duplication | Lychee6.7.1 API and recipe CODEC restored; real drop_item id format corrected | Structure checks account for both artifacts; wider viewer tests pending | FD+Lychee server generated5 ghost recipes and regenerated5 after reload, no accumulation; client viewer pending |
| Dedicated-server safety | No client class loading, strict required mixins | Actual core/selected host launches pass, additional host loading still needed | Layer check passed; wider host behavior checks remain incomplete | Dedicated server launches/save/stop passed for current selected hosts |
| Release artifacts | No test/dev/private files, correct metadata/mixins/resources, two disjoint JARs | Main and standalone JAR tasks retain cuisinejournal/food_interaction_recipes IDs, All Rights Reserved and applicable license/notice files; standalone classes relocated | verifyInteractionArtifacts checks class separation/required standalone resources; ZIP inspection found no test/smoke/Mockito/log/private-status leakage, both native metadata/dependencies and license files present. Authoritative hashes and latest full build in CURRENT_STATUS | Not deployed or published; user validates selected artifact |

## Roadmap

1. P0 environment/platform: official toolchain, source inventory, deferred boundary and baseline compile.
2. P0 data/network: item components, registry-aware codecs, authoritative payloads and persistence.
3. P0 core loop: vanilla production -> quality/progression -> eating -> skills/flavors -> synced views.
4. P1 full surface: catalogue/editing/challenges/unification/UI and independent display parity.
5. P1 installed host integrations: version inventory, host-specific ABI and behavioral adaptation, Lychee and both artifacts.
6. P0 verification: full port regression suite, artifact inspection, separate dedicated/client runs and fixes.

Tests must keep their behavioral assertions; old-version ABI/absent-host tests are inventoried and
explicitly replaced or scoped to installed hosts rather than silently removed. The former deferred-host/
deferred-lychee test statuses must be reevaluated before acceptance. Compiler success is not feature acceptance.

## User Runtime Handoff

Registration-time food property queries must not read unloaded common config values.
The food-mode predicate now stays inactive until SPEC is loaded; native effect policy returns
the host properties untouched before entering client/server rules at that stage. After load,
the original mode and independent effect toggles apply; unload returns to the early guard.
Actual platform config lifecycle tests and transformed Item/ItemStack pufferfish queries pass.
The reported eidolon_edoni registration callback itself was not run. The same report also has
unbound Northeast China Delight/Create items and a later ScreenshotViewer config exception;
fixing Cuisine Journal does not certify the whole pack can start.

The reported 1.20.1 Youkai pot crash has the same vulnerable fixed ModifyArg indices in
this branch. Pot placement and item output now select the unique argument type, retaining
production callbacks and strict matching. The optional-conflict policy only permits exact
signature-preserving redirects for this typed shape; overwrites and ambiguous/captured args
remain conservative. Platform argument-selector bytecode reproduces the old failure and
accepts the corrected redirected descriptor. Taken2 1.11.0 NeoForge healing callbacks and
its actual water/illness predicate pass environment-adapted regressions, not a real combined
modpack launch. The player's observation that removing Taken2 allows startup remains valid;
its causal difference is still unverified. No host JAR or instance was modified.

Recipe type identity now uses the shared RecipeTypeIds resolver instead of the Cookery-only
serializer fallback. Registry keys remain authoritative; only the platform RecipeType.simple
implementation can supply its explicit ID when unregistered, and conflicting registered IDs
or arbitrary host toString values are rejected. Catalogue, production matching, workstation
audit and timed/Youkai method readers share it. Native-type/classifier regressions and the
actual published Cookery declarations pass; this is not real workstation gameplay acceptance.
User verification in the affected pack must cover catalogue entries and new production
ownership/quality. No host JAR, global registry, configuration or protocol is changed.

Fresh mode defaults are applied before the first server TOML write, including when client startup
creates it before integrated-server startup reads it again. Healthy existing TOML/JSON choices
and same-mode manual overrides remain intact. ConfigInitializationRuntimeTest runs actual config
IO with only the effective-mode lookup substituted; Vanilla/Valheim, repeated initialization,
mode transitions and malformed TOML recovery pass. This is not an actual game startup. Previously
affected configs must use the settings restore controls explicitly; no automatic override.

Thirst compatibility now scopes FoodData tick and marks the saturated branch, then applies the
skill multiplier once at the actual LivingEntity heal entry. No typed argument index is applied
to a redirected call. Published Thirst3.0.5 method bodies retain dehydration gates, delayed healing
and exhaustion refunds in environment-remapped executable regressions. Native transformed FoodData
tick markers are separately tested. This is not a combined modpack launch; user startup and both-mode
healing acceptance remain pending. No instance deployment or game launch this round.

Nutrition tooltip follow-up: custom bitmap icons and spacing now precede referenced fonts, so
resource-pack private-use glyphs cannot win native glyph lookup. A conflicting-provider regression
fails before and passes after the resource reorder; this does not identify the reported font pack
or prove its rendered tooltip is fixed. AppleSkin3.0.9 HUD hooks now target the four actual overlay
classes with instance shouldRenderOverlay; real published JAR contracts and shared toggle behavior
are tested. The existing nutrition master-switch policy is unchanged, including tooltip deduplication.
Verify icons and HUD on/off in the affected pack; no game was launched or instance modified.

Reversible crate crafting is checked before stamping in the workbench and Blockheads paths using
consumed slots and the full yield of a single craft. Ingredient-set-only credits retain portion reassembly
checks. Host recipes and native component transfer are preserved. Four added platform regressions pass, including transformed Slot whole/partial extraction,
whole-stack quick move and a test-only pot-layout accumulation/transfer fixture. Later screenshots
identified the affected counter as daily cooking: accepting eight portions advanced three to four.
ProgressionService now passes the accepted batch amount to StreakState daily statistics; distinct
dishes and streak days remain independent of portion count. Added daily-counter extraction assertions
fail before the fix and pass after it, with persistence/day-rollover coverage. Historical undercounts
are not automatically backfilled. The fixed artifact awaits user gameplay acceptance.
Latest targeted checks pass; the earlier unified attempt still has two audit failures. See CURRENT_STATUS.

The user owns further client/server gameplay acceptance; do not auto-launch game tasks.
Use the current artifact fingerprint in CURRENT_STATUS. Do not open a 1.20.1 world for this port.
Build/unit/static checks are evidence only for their stated scopes, not checked boxes below.

| Runtime Check | What Must Remain True | State |
| --- | --- | --- |
| Fresh-world login and both modes | Vanilla is default; switching mode synchronizes journal/HUD/food rules; no disconnect or client-class server crash | User pending |
| Vanilla production and food | Crafting, furnace/smoker/campfire and eating preserve actual count, author, stars/perfect, hunger/saturation; no duplicate credit | User pending |
| Valheim loop | Ordinary/drink/temporary slots, rejection/refresh, combat pause/regen, expiry and native effects follow existing rules | User pending |
| Progression and Skills | Discovery, mastery, cooking XP, purchases/refunds/mode trees and points agree between client/server and after restart | User pending |
| Categories/flavors/editor | Empty defaults, editing, scheme import/export and reload keep committed state; rejected/failed changes do not partly apply | User pending |
| Challenges and honors | Completion and actual rewards occur once; titles/badges/localized home_cook notification display and persist | User pending |
| Installed food hosts | Native input/manual steps/wait/output/serving/storage/portable food and fluid handling preserve components/count/owners; earlier smoke evidence is not blanket coverage | User pending |
| Inventory pressure and automation | Simulation is non-mutating; real extraction/pickup credits accepted count only; full inventory and break drops do not lose/duplicate items | User pending |
| Save and full process restart | Stop/start a new test world; progress, Skills, food slots, flavors, pending products and placed-food state survive without granting rewards again | User pending |
| External multiplayer | Separate client connects to dedicated server; journal, edits, food/Skills deltas and permissions match authoritative server | User pending |
| Viewer and display artifacts | Journal recipe navigation, JEI/Lychee interactions, standalone-only and optional dual install render the expected recipes without duplicates | User pending |
| Authorized repairs | Herbal/Karrot final bottle retains native effects and switch behavior; silo delivers actual removed stack/full-inventory remainder; Youkai10 teas craft in native FD pot | User pending |

For a failure, record game mode, station/item/recipe ID, exact action, inventory state and whether
it happened before or after restart. Include latest.log (and crash report if present), screenshot,
artifact fingerprint and installed host versions. No feedback means not yet accepted, not a pass.

## Local Windows Test Launch

This machine's Java launcher uses GBK native argument-file encoding. A UTF-8 Gradle daemon can
write Chinese project paths into worker argument files that the launcher cannot read, failing before
JUnit with ClassNotFoundException for GradleWorkerMain. The worker JAR itself is intact.
For this environment only, match both processes using JAVA_TOOL_OPTIONS=-Dfile.encoding=GBK
and Gradle argument `-Dorg.gradle.jvmargs=-Xmx2G -Dfile.encoding=GBK` (quote the whole argument).
Keep JavaCompile.options.encoding=UTF-8; do not change the system environment or source encoding.
The focused portTestClasses property is diagnostic only; full verification must omit it.
