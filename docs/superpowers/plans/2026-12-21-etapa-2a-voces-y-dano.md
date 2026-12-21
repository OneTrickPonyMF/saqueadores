# Saqueadores — Etapa 2a: voces y daño — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:executing-plans. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Saqueadores speak with the group's recordings by situation, and their gunshots hurt less (feedback from the first in-game test: "senti que tenian mucho daño").

**Architecture:** Situation choice and anti-repeat/cooldown rules are pure Java (`voice/VoiceRules`), unit-tested. One `SoundEvent` per audio file (`saqueadores:voz.<situacion>.<n>`) so the mod, not vanilla, picks the file and never repeats the last one. A generated `VoiceCatalog` lists how many files each situation has; situations with 0 stay silent. Damage goes through TACZ's `EntityHurtByGunEvent.Pre` only when the attacker is a saqueador.

**Spec:** `docs/superpowers/specs/2026-12-21-saqueadores-design.md` (Voces). Change agreed with the user on 2026-12-21: saqueador damage reduced (spec said "daño de TACZ sin cambios").

## Global Constraints
- Audio: only the 12 accepted recordings (Contacto 1–6 → contacto, Alerta 1/4/6 → combate, Muerte 1–2 → muerte, Granada → granada). `.ogg` mono, 44.1 kHz, loudness-normalised, leading/trailing silence trimmed.
- Situations: charla, sospecha, falsa_alarma, contacto, combate, recarga, granada, herido, companero_caido, muerte, te_mato.
- Damage: `dañoSaqueadores` default 0.5 (multiplies TACZ base damage of saqueador shots), `multiplicadorCabezaMax` default 1.5 (caps headshot multiplier). Player guns unchanged.
- Aim: inaccuracy = 3° + 0.15°/block + 4° if moving + 3° if target light < 7.
- Voice volume 1.6 (≈25 blocks), contacto/combate/granada 2.0 (≈32 blocks); one speaker per group (no other saqueador within 16 blocks spoke in the last 3 s).

## Review Focus
1. A situation with no audio must be silent and log nothing per play.
2. A saqueador hit by many pellets (shotgun) says "herido" at most once per 3 s.
3. Death plays "muerte" once and never "herido" on the killing hit.
4. `te_mato` only when the victim is a player and the killer a saqueador.
5. Charla only when a player is within 32 blocks (no sounds in empty areas).

### Task 1: Voice rules (pure Java) — `voice/Situation.java`, `voice/VoiceRules.java`, test `VoiceRulesTest`
- `Optional<Situation> VoiceRules.onStateChange(AwarenessState before, AwarenessState after)`: TRANQUILO→SOSPECHA = SOSPECHA_; any→ALERTA = CONTACTO; SOSPECHA→TRANQUILO = FALSA_ALARMA; ALERTA→SOSPECHA none.
- `int VoiceRules.pickIndex(int count, int last, IntUnaryOperator rnd)`: in [0,count); never `last` when count > 1.
- `boolean VoiceRules.ready(long now, long lastTime, long cooldownTicks)`.
- Tests: each transition; pickIndex never repeats over 1000 draws with count 3; count 1 → 0; count 0 → -1.

### Task 2: Audio + catalog — `tools/gen_voces.py`, `assets/saqueadores/sounds/voz/...`, `sounds.json`, `voice/VoiceCatalog.java` (generated), lang subtitles
- Script reads `Voces Saqueadores/<n - situacion>/*`, converts with ffmpeg, writes sounds.json and VoiceCatalog counts. Verify: `python3 tools/gen_voces.py <dir>` → 12 ogg mono files; sounds.json valid JSON with 12 events.

### Task 3: Sound registration and speaking — `registry/ModSounds.java`, `voice/VoiceController.java`, hooks in `SaqueadorEntity`, `GunHandler`, `NoiseEvents`/new `CombatEvents`
- GameTests: `alertaSaysContacto` (state change to ALERTA → `voice().lastSituation()==CONTACTO`), `silentSituationDoesNothing` (SOSPECHA with 0 files → lastSituation stays empty), `hurtVoiceCooldown` (two hits 1 tick apart → one HERIDO).

### Task 4: Damage and aim — `combat/DamageEvents.java`, config keys, `GunAttackGoal` inaccuracy
- GameTest `saqueadorShotDamageHalved`: post `EntityHurtByGunEvent.Pre` with a saqueador attacker, base 10, headshot multiplier 2.5 → base 5, multiplier 1.5; with a zombie attacker → unchanged.

### Task 5: CI green, install jar in the test server copy and CurseForge instance.
