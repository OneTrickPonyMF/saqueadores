# Saqueadores — Etapa 1: saqueador base — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A saqueador spawned by command patrols, notices players through three awareness states (TRANQUILO, SOSPECHA, ALERTA) and shoots them with a real TACZ gun.

**Architecture:** Awareness math (suspicion per player, vision scoring, state transitions) lives in plain Java classes with no Minecraft imports, unit-tested with JUnit 5. A thin Minecraft layer (`Perception`) samples the world every 5 ticks and feeds those classes; AI goals read the resulting state. Shooting goes only through TACZ's public API (`IGunOperator`, `IGun`, `GunItemBuilder`); the mod never reimplements guns.

**Tech Stack:** Forge 1.20.1 (47.4.0 to compile, ForgeGradle 6, official mappings), Java 17, TACZ 1.1.7-hotfix2 from Modrinth Maven (`maven.modrinth:SzzJttH8:3NpuJ7TJ`), JUnit 5, Forge GameTest, GitHub Actions (copied from RetroTech).

**Spec:** `docs/superpowers/specs/2026-12-21-saqueadores-design.md` (working copy of https://claude.ai/artifact/GC15SMniVMRa526XqrDGFr).

## Global Constraints

- mod_id `saqueadores`, package `com.saqueadores`, display name "Saqueadores", authors "Mauro", license MIT.
- Minecraft 1.20.1, Forge `[47,)`, Java 17.
- TACZ is a mandatory dependency in `mods.toml` (`modId="tacz"`, `versionRange="[1.1.7,)"`, side BOTH); compiled against `fg.deobf("maven.modrinth:SzzJttH8:3NpuJ7TJ")` as `compileOnly`, and `runtimeOnly` for dev/CI runs only. TACZ is never shaded into the jar.
- All gun behaviour goes through TACZ API types: `com.tacz.guns.api.entity.IGunOperator`, `com.tacz.guns.api.item.IGun`, `com.tacz.guns.api.item.builder.GunItemBuilder`, `com.tacz.guns.api.TimelessAPI`, `com.tacz.guns.api.event.common.GunShootEvent`.
- Every number from the spec lives in `SaqueadoresConfig` (COMMON config file `saqueadores-common.toml`) with the spec value as default.
- Player-facing text in Spanish (`es_es`) with `en_us` fallback.
- Perception runs every 5 ticks and only against players within 64 blocks.
- No audio files, voice code or indicators in this stage (that is etapa 2).

## Review Focus

1. Players in creative or spectator mode, or invisible: ignored by perception (no suspicion gain, never targeted). Test in Task 6.
2. A tracked player logs out, dies or changes dimension: their suspicion entry is dropped and the saqueador returns toward TRANQUILO instead of staying stuck in ALERTA. Test in Task 2 (`forget`) and Task 6.
3. A configured gun id that does not exist in the installed TACZ packs (`ShootResult.ID_NOT_EXIST` / `TimelessAPI.getCommonGunIndex` empty): loadout skips it and tries the next id; if none work the saqueador spawns with a knife-only fallback (iron sword) and still behaves. Test in Task 5.
4. Chunk unload / server restart: saqueador saves gun, magazines and home position; awareness is not saved and starts TRANQUILO on reload. Test in Task 4 (NBT round trip).
5. `IGunOperator.shoot` returning anything but SUCCESS (COOL_DOWN, NOT_DRAW, IS_RELOADING, NO_AMMO…) must not spin or spam: the attack goal waits for the next fire window, re-draws on NOT_DRAW, and starts its own reload on NO_AMMO. Test in Task 5.

---

## File Structure

```
build.gradle, settings.gradle, gradle.properties, .gitignore, README.md
.github/workflows/build.yml
src/main/resources/META-INF/mods.toml
src/main/resources/pack.mcmeta
src/main/resources/assets/saqueadores/lang/{es_es,en_us}.json
src/main/resources/assets/saqueadores/textures/entity/saqueador_{1..4}.png
src/main/resources/assets/saqueadores/models/item/saqueador_spawn_egg.json
src/main/resources/data/saqueadores/structures/gametest/plataforma.nbt
src/main/java/com/saqueadores/
  SaqueadoresMod.java                  // @Mod entry, registers everything
  SaqueadoresConfig.java               // ForgeConfigSpec COMMON, all spec numbers
  registry/ModEntities.java            // EntityType<SaqueadorEntity>, attributes
  registry/ModItems.java               // spawn egg
  awareness/AwarenessState.java        // enum TRANQUILO, SOSPECHA, ALERTA (pure)
  awareness/AwarenessSettings.java     // record of thresholds/timers (pure)
  awareness/SuspicionTracker.java      // per-player suspicion + state machine (pure)
  awareness/VisionSettings.java        // record (pure)
  awareness/VisionMath.java            // gain per second from geometry/light (pure)
  awareness/Perception.java            // MC glue: LOS, light, hearing → tracker
  awareness/NoiseEvents.java           // GunShootEvent / block-break listeners → nearby saqueadores
  entity/SaqueadorEntity.java          // the mob
  entity/ai/PatrolGoal.java
  entity/ai/InvestigateGoal.java
  entity/ai/GunAttackGoal.java
  entity/ai/SearchGoal.java
  tacz/WeaponLoadout.java              // builds gun ItemStack from config lists
  tacz/GunHandler.java                 // draw / aim / shoot / own reload / magazines
  command/SaqueadorCommand.java        // /saqueador spawn [cantidad], /saqueador estado
  client/ClientSetup.java              // renderer registration
  client/SaqueadorRenderer.java        // HumanoidMobRenderer with PlayerModel, texture by variant
  gametest/SaqueadorGameTests.java     // @GameTestHolder(saqueadores)
src/test/java/com/saqueadores/awareness/{SuspicionTrackerTest,VisionMathTest}.java
tools/gen_textures.py, tools/gen_gametest_structure.py
```

---

### Task 1: Project skeleton that boots with TACZ in CI

**Files:**
- Create: `build.gradle`, `settings.gradle`, `gradle.properties`, `.gitignore`, `README.md`, `.github/workflows/build.yml`, `src/main/resources/META-INF/mods.toml`, `src/main/resources/pack.mcmeta`, `src/main/java/com/saqueadores/SaqueadoresMod.java`, `src/test/java/com/saqueadores/SmokeTest.java`

**Interfaces:**
- Produces: `SaqueadoresMod.MOD_ID = "saqueadores"`; `SaqueadoresMod(FMLJavaModLoadingContext ctx)` constructor where later tasks hook registries via `ctx.getModEventBus()`.

- [ ] **Step 1:** Copy RetroTech's `build.gradle`, `settings.gradle`, `.gitignore`, workflow; change ids per Global Constraints; drop JEI; add repository `maven { url "https://api.modrinth.com/maven"; content { includeGroup "maven.modrinth" } }`; dependencies `compileOnly fg.deobf("maven.modrinth:SzzJttH8:3NpuJ7TJ")`, `runtimeOnly fg.deobf("maven.modrinth:SzzJttH8:3NpuJ7TJ")`, `testImplementation 'org.junit.jupiter:junit-jupiter:5.10.2'`, `test { useJUnitPlatform() }`. Add `gametestServer` run (`property 'forge.enabledGameTestNamespaces', mod_id`). Workflow: `gradle test`, `gradle build`, then `gradle runGameTestServer` (fails the job on any failed test), keep the runServer boot check with "saqueadores" in place of "retrotech", publish `dev` prerelease.
- [ ] **Step 2: Write the failing test** `SmokeTest.modIdIsSaqueadores()` asserting `SaqueadoresMod.MOD_ID.equals("saqueadores")`.
- [ ] **Step 3:** Push; CI: Expected FAIL at compile (class missing).
- [ ] **Step 4:** Implement `SaqueadoresMod` (`@Mod(MOD_ID)`, logger line "Saqueadores cargado"). mods.toml with TACZ dependency block.
- [ ] **Step 5:** CI green: unit test passes, server log contains "Saqueadores cargado" and TACZ loads (`grep -q "tacz" run/logs/latest.log`).
- [ ] **Step 6: Commit** `git commit -m "Proyecto base: Forge 1.20.1 + TACZ, CI"`

### Task 2: Suspicion tracker and state machine (pure Java)

**Files:**
- Create: `awareness/AwarenessState.java`, `awareness/AwarenessSettings.java`, `awareness/SuspicionTracker.java`
- Test: `src/test/java/com/saqueadores/awareness/SuspicionTrackerTest.java`

**Interfaces:**
- Produces:
  - `enum AwarenessState { TRANQUILO, SOSPECHA, ALERTA }`
  - `record AwarenessSettings(double suspicionThreshold /*30*/, double alertThreshold /*100*/, double decayPerSecond /*8*/, double suspicionTimeoutSeconds /*25*/, double searchSeconds /*45*/)` with `static AwarenessSettings defaults()`.
  - `final class SuspicionTracker` (one per saqueador), keys are `UUID`, positions are `record Vec(double x, double y, double z)` nested in the tracker:
    - `void see(UUID player, double gainPerSecond, double seconds, Vec where)`
    - `void hear(Vec where)` — non-player noise; forces SOSPECHA toward `where` if TRANQUILO
    - `void hit(UUID player, Vec where)` — instant ALERTA on that player
    - `void alertFromAlly(UUID player, Vec where)` — instant ALERTA (used etapa 3)
    - `void tick(double seconds)` — decay, timers, transitions
    - `void forget(UUID player)`
    - `AwarenessState state()` — overall: max over players and the noise memory
    - `double suspicion(UUID player)` 0..100
    - `Optional<UUID> target()` — player in ALERTA with highest suspicion
    - `Optional<Vec> pointOfInterest()` — last seen / heard position driving InvestigateGoal and SearchGoal
    - `boolean seenThisTick(UUID player)` — true if `see` was called with gain > 0 since the last `tick`

- [ ] **Step 1: Write the failing tests** (defaults settings):
  - `startsTranquilo()`: new tracker → `state()==TRANQUILO`, `target()` empty.
  - `crossingThirtyGoesSospecha()`: `see(p, 40, 1.0, v)` then `tick(0.0)` → SOSPECHA, `suspicion(p)==40`.
  - `reachingHundredGoesAlerta()`: `see(p, 60, 2.0, v)`; `tick(0)` → ALERTA, `target()==Optional.of(p)`, suspicion clamped to 100.
  - `sospechaTimesOutAfter25s()`: reach 40; then 26 × `tick(1.0)` with no `see` → TRANQUILO.
  - `decayDoesNotDropBelowZero()`.
  - `alertaWithoutSightSearchesThenFalls()`: reach ALERTA; `tick(1.0)` × 44 without see → still ALERTA; one more → SOSPECHA; 25 more → TRANQUILO.
  - `seeingResetsSearchTimer()`: in ALERTA, a `see` with gain > 0 at second 40 keeps ALERTA until second 85.
  - `hitIsInstantAlerta()`; `noiseGivesSospechaNotAlerta()`: `hear(v)` from TRANQUILO → SOSPECHA, `pointOfInterest()==v`, `target()` empty.
  - `forgetDropsPlayer()`: ALERTA on p, `forget(p)` → `target()` empty and state not ALERTA.
- [ ] **Step 2:** `gradle test` — Expected FAIL (classes missing).
- [ ] **Step 3:** Implement. Rule: ALERTA is sticky while `seenThisTick` or within `searchSeconds` of last sight; suspicion only decays while not seen and only in states below ALERTA; leaving ALERTA sets suspicion to `suspicionThreshold + 1` so it lands in SOSPECHA.
- [ ] **Step 4:** `gradle test` — Expected PASS.
- [ ] **Step 5: Commit** `"Sospecha por jugador y estados"`

### Task 3: Vision scoring (pure Java)

**Files:**
- Create: `awareness/VisionSettings.java`, `awareness/VisionMath.java`
- Test: `src/test/java/com/saqueadores/awareness/VisionMathTest.java`

**Interfaces:**
- Produces:
  - `record VisionSettings(double coneDegrees /*110*/, double dayRange /*48*/, double darkRange /*12*/, double crouchFactor /*0.5*/, double sprintFactor /*2.0*/, double baseGainPerSecond /*60*/, double partialCoverFactor /*0.5*/)` + `defaults()`.
  - `static double VisionMath.effectiveRange(VisionSettings s, int lightLevel /*0..15*/)` = linear from `darkRange` at 0 to `dayRange` at 15.
  - `static double VisionMath.gainPerSecond(VisionSettings s, double angleFromForwardDeg, double distance, int lightLevel, boolean crouching, boolean sprinting, boolean partialCover)`; returns 0 outside the half-cone (`angle > coneDegrees/2`) or beyond effective range; otherwise `baseGainPerSecond × closeness × centrality × stance × cover`, where `closeness = 1 - distance/range`, `centrality = 1 - angle/(coneDegrees/2) × 0.5`.

- [ ] **Step 1: Write the failing tests:**
  - `behindIsZero()`: angle 90 (> 55) → 0.
  - `rangeAtLight15Is48AndAt0Is12()`; `beyondRangeIsZero()`: distance 50, light 15 → 0.
  - `closerIsFaster()`: d=5 > d=30, same other inputs.
  - `centredIsFaster()`: angle 0 > angle 50.
  - `crouchHalves()` / `sprintDoubles()` (exact ratio 0.5 and 2.0).
  - `coverHalves()`.
  - `tenBlocksDaylightCentredReachesAlertaQuickly()`: gain(0°, 10, 15, false, false, false) ≥ 40 (≈2.5 s to 100) — pins the "te ve claro" feel.
- [ ] **Step 2:** `gradle test` — FAIL. **Step 3:** implement. **Step 4:** PASS. **Step 5: Commit** `"Cálculo de visión"`

### Task 4: Config, entity, renderer, spawn egg, command

**Files:**
- Create: `SaqueadoresConfig.java`, `registry/ModEntities.java`, `registry/ModItems.java`, `entity/SaqueadorEntity.java`, `client/ClientSetup.java`, `client/SaqueadorRenderer.java`, `command/SaqueadorCommand.java`, lang files, `tools/gen_textures.py` → 4 original 64×64 player-layout skins (`saqueador_1..4.png`: worn jacket/hood/bandana variants in muted colours), `tools/gen_gametest_structure.py` → `plataforma.nbt` (16×4×16 stone floor, air above, one 1×3×5 stone wall at z=8 used by later tests).
- Modify: `SaqueadoresMod.java`
- Test: `gametest/SaqueadorGameTests.java`

**Interfaces:**
- Consumes: `AwarenessSettings`, `VisionSettings`, `SuspicionTracker` (Tasks 2–3).
- Produces:
  - `SaqueadoresConfig.COMMON` with getters `awareness()` → `AwarenessSettings`, `vision()` → `VisionSettings`, plus `maxHealth` (24.0), `hearingGunshot` (96), `hearingSuppressed` (16), `hearingSteps` (8), `perceptionRange` (64), `perceptionInterval` (5), `reactionMinTicks` (10), `reactionMaxTicks` (20), `magazines` (3), `dropGunChance` (0.25, Claude's call — the spec leaves the number open; dropped gun keeps at most a third of a magazine), `pistolas`, `subfusiles`, `escopetas`, `rifles` (`List<String>` of TACZ gun ids; defaults `tacz:glock_17`, `tacz:m1911` / `tacz:ump45`, `tacz:uzi` / `tacz:m870`, `tacz:db_short` / `tacz:ak47`, `tacz:m4a1`).
  - `ModEntities.SAQUEADOR : RegistryObject<EntityType<SaqueadorEntity>>` (MobCategory.MONSTER, 0.6×1.8, tracking 64).
  - `SaqueadorEntity extends PathfinderMob implements Enemy`:
    - `SuspicionTracker awareness()`, `AwarenessState state()` (synced to clients via `EntityDataAccessor<Integer>` `DATA_STATE` for Jade/etapa 2),
    - `int variant()` 0..3 (synced, saved), `BlockPos home()` (saved), `GunHandler gun()` (Task 5).
    - NBT keys: `Variant`, `Home`, `Magazines`; awareness not saved.
    - attributes: MAX_HEALTH from config, MOVEMENT_SPEED 0.28, FOLLOW_RANGE 64, ARMOR 2.
    - `GroundPathNavigation` with `setCanOpenDoors(true)`; never breaks blocks; `removeWhenFarAway` false in this stage.
  - `/saqueador spawn [cantidad 1..10]` at the caller (permission 2); `/saqueador estado` prints, for each saqueador within 32 blocks, its state and the caller's suspicion (debug for testing).
- [ ] **Step 1: Write the failing GameTests** (template `saqueadores:gametest/plataforma`):
  - `spawnsTranquiloWith24Hp`: spawn at (4,1,4) → `getMaxHealth()==24`, `state()==TRANQUILO`, `home()` == spawn pos.
  - `nbtRoundTrip`: save to tag, load into a new entity → same variant, home, magazines; state TRANQUILO.
  - `commandSpawnsThree`: run `saqueador spawn 3` as a mock player op → 3 entities near.
- [ ] **Step 2:** CI `runGameTestServer` — FAIL. **Step 3:** implement (renderer: `HumanoidMobRenderer<SaqueadorEntity, PlayerModel<…>>` with `ModelLayers.PLAYER`, `HumanoidArmorLayer`, texture by `variant()`). **Step 4:** PASS. **Step 5: Commit** `"Saqueador: entidad, apariencias, comando"`

### Task 5: TACZ loadout and gun handling

**Files:**
- Create: `tacz/WeaponLoadout.java`, `tacz/GunHandler.java`
- Modify: `entity/SaqueadorEntity.java` (`finalizeSpawn` equips loadout; `tick` calls `gun().tick()`; drop on death)
- Test: add to `SaqueadorGameTests.java`

**Interfaces:**
- Consumes: `SaqueadoresConfig` lists and `magazines`.
- Produces:
  - `enum WeaponClass { PISTOLA, SUBFUSIL, ESCOPETA, RIFLE }` with preferred engage range (blocks): PISTOLA 4–20, SUBFUSIL 4–24, ESCOPETA 2–10, RIFLE 8–40.
  - `static ItemStack WeaponLoadout.create(RandomSource r, WeaponClass c)` — first id in the class list (shuffled) that `TimelessAPI.getCommonGunIndex(id).isPresent()`; built with `GunItemBuilder.create().setId(id).setAmmoCount(magSize).setAmmoInBarrel(true).setFireMode(firstFireMode).build()`; returns `new ItemStack(Items.IRON_SWORD)` if no id resolves (Review Focus 3).
  - `WeaponClass WeaponLoadout.randomClass(RandomSource r)` weights 35/25/20/20.
  - `final class GunHandler(SaqueadorEntity owner)`:
    - `ShootResult tryShoot(LivingEntity target, float inaccuracyDegrees)` — aims owner at target eye, calls `IGunOperator.fromLivingEntity(owner).shoot(() -> pitch, () -> yaw)` with the jittered angles; on `NOT_DRAW` calls `draw(owner::getMainHandItem)` once; on `NO_AMMO` calls `startReload()`.
    - `void startReload()` — own reload (TACZ's reload looks for player inventory ammo): if `magazines > 0`, wait `reloadTicks` (from gun data reload time, fallback 50 ticks), then `IGun.setCurrentAmmoCount(stack, magSize)`, `magazines--`; if 0 magazines → `isOutOfAmmo()` true.
    - `boolean isReloading()`, `boolean isOutOfAmmo()`, `boolean hasGun()`, `WeaponClass weaponClass()`, `int magazines()`, `void tick()`.
- [ ] **Step 1: Write the failing GameTests:**
  - `spawnedHoldsLoadedTaczGun`: after `finalizeSpawn`, `IGun.getIGunOrNull(mainHand) != null` and `getCurrentAmmoCount > 0`, `magazines()==3`.
  - `unknownIdsFallBackToSword`: with config lists temporarily set to `["tacz:no_existe"]` → main hand is iron sword, `hasGun()` false.
  - `shootsAtMockPlayer`: mock player 8 blocks in front; call `tryShoot` every 2 ticks for 40 ticks → at least one `SUCCESS` and ammo decreased.
  - `dropsGunOnDeathWhenChanceIsOne`: `dropGunChance` set to 1.0, kill the saqueador → an item entity with a TACZ gun whose ammo ≤ magSize/3; with 0.0 → no gun dropped.
  - `reloadsAfterEmpty`: set ammo 0 → `tryShoot` returns NO_AMMO, `isReloading()`; after reload ticks ammo == mag size and `magazines()==2`.
- [ ] **Step 2–4:** FAIL → implement → PASS. **Step 5: Commit** `"Armas TACZ: equipo, disparo y recarga"`

### Task 6: Perception and the four goals

**Files:**
- Create: `awareness/Perception.java`, `awareness/NoiseEvents.java`, `entity/ai/PatrolGoal.java`, `entity/ai/InvestigateGoal.java`, `entity/ai/GunAttackGoal.java`, `entity/ai/SearchGoal.java`
- Modify: `entity/SaqueadorEntity.java` (`registerGoals`, `customServerAiStep` runs perception every `perceptionInterval` ticks, `hurt` → `awareness().hit`)
- Test: add to `SaqueadorGameTests.java`

**Interfaces:**
- Consumes: Tasks 2–5.
- Produces:
  - `Perception.sample(SaqueadorEntity e, double seconds)` — for each player within `perceptionRange` that is not creative/spectator/invisible (Review Focus 1): angle from `e.getViewVector`, distance to eye, light = `level.getMaxLocalRawBrightness(player.blockPosition())`, LOS via `ClipContext(Block.COLLIDER)`; a ray that only passed glass/leaves (`ClipContext(Block.VISUAL)` hits but COLLIDER does not, or block tag `minecraft:leaves`/`forge:glass`) counts as partial cover; feeds `awareness().see`. Calls `awareness().forget` for tracked UUIDs no longer present, alive, or in this level (Review Focus 2).
  - `NoiseEvents`: `@SubscribeEvent onGunShoot(GunShootEvent)` (server side only) → every saqueador within radius gets `hear(pos)`; radius = `hearingSuppressed` when the gun's MUZZLE attachment id path contains "silencer" or "suppressor", else `hearingGunshot`; shooter that is a saqueador is ignored. `BlockEvent.BreakEvent` on glass → radius 16. Sprinting player within `hearingSteps` (checked inside `Perception`) → `hear`.
  - Goal priorities: 1 `FloatGoal`, 2 `GunAttackGoal` (ALERTA with target in LOS: keep weapon range, strafe ±1 block every 20–40 ticks, first shot only after `reactionMinTicks..reactionMaxTicks` from first sight, inaccuracy = 2° + 0.1°/block + 3° if moving + 3° if target light < 7; out of ammo → melee with sword if present, else flee 16 blocks), 3 `SearchGoal` (ALERTA without LOS: go to `pointOfInterest`, then random points within 8 blocks of it), 4 `InvestigateGoal` (SOSPECHA: walk at 0.7× speed to `pointOfInterest`, look around 3 s on arrival), 5 `PatrolGoal` (TRANQUILO: random reachable point 6–16 blocks from `home()`, pause 3–8 s), 6 `RandomLookAroundGoal`. Target goals: `HurtByTargetGoal`; `NearestAttackableTargetGoal<Zombie>` within 12 blocks.
- [ ] **Step 1: Write the failing GameTests:**
  - `seesPlayerInFront`: mock survival player 10 blocks in front, daylight → within 100 ticks `state()==ALERTA`, `awareness().target()` is the player.
  - `wallBlocksSight`: player behind the stone wall → after 100 ticks `TRANQUILO`.
  - `behindIsUnseen`: player 6 blocks directly behind → after 60 ticks `TRANQUILO`.
  - `creativeIgnored`: same as first test with creative player → TRANQUILO (Review Focus 1).
  - `removedPlayerForgotten`: reach ALERTA, discard the mock player → within `searchSeconds + suspicionTimeoutSeconds` seconds state TRANQUILO (Review Focus 2).
  - `gunshotNoiseMakesSospecha`: post a `GunShootEvent` from a mock shooter 40 blocks away → SOSPECHA, `pointOfInterest` near the shooter.
  - `alertaShootsTarget`: from ALERTA with LOS, the mock player's health drops within 200 ticks.
- [ ] **Step 2–4:** FAIL → implement → PASS.
- [ ] **Step 5: Commit** `"Percepción y comportamiento"`

### Task 7: In-game verification on the test server

- [ ] **Step 1:** Download the `dev` jar from the release; copy into `Server Ultimo Vectorga - copia/mods` and the CurseForge instance `mods`.
- [ ] **Step 2:** In game: `/saqueador spawn 1`, walk into view in daylight → `/saqueador estado` shows SOSPECHA then ALERTA; he shoots with a TACZ gun; crouch-approach from behind at night stays TRANQUILO; shooting 40 blocks away makes him walk toward the sound.
- [ ] **Step 3:** `/saqueador spawn 10`, `/spark tps` for 2 minutes: MSPT increase vs. no saqueadores < 2 ms.
- [ ] **Step 4:** Report findings; tune defaults in config if needed; commit `"Ajustes de etapa 1"`.
