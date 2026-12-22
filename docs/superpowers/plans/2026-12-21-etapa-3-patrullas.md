# Etapa 3 — Grupos y patrullas que aparecen solas

> Ejecutado en línea (superpowers:executing-plans). Spec: docs/superpowers/specs/2026-12-21-saqueadores-design.md

**Objetivo:** patrullas de 2–4 saqueadores con líder que aparecen solas lejos de los jugadores, recorren el mapa
y desaparecen cuando nadie las ve hace rato; los saqueadores en ALERTA avisan a sus compañeros.

## Valores (del diseño; todo configurable en la sección `patrullas`)
- Aparecen a más de 48 bloques de todo jugador (máx. 96) y fuera de su vista; Overworld, superficie, sin agua.
- 1 patrulla cada 3 jugadores, tope 6. Un intento cada 60 s.
- 2–4 integrantes; el líder camina hasta un punto a 100–200 bloques, para un rato y elige otro.
- Desaparecen tras 10 min sin contacto (ningún jugador a < 64 bloques y todos TRANQUILO) y lejos (> 64).
- Aviso de grupo: al pasar a ALERTA por lo que vio u oyó, avisa a los saqueadores a ≤ 32 bloques (sin cadena).

## Tareas
1. Lógica pura: `PatrolMath` (cuántas patrullas, punto en anillo, tamaño) y `PatrolRegistry` (registro con último
   contacto y vivos). Pruebas JUnit.
2. `PatrolData` (SavedData del Overworld que guarda el registro) y configuración `patrullas`.
3. Entidad: grupo (id, líder, patrulla) en NBT; líder nuevo si muere el anterior (el de UUID menor);
   chequeo de patrulla cada 100 ticks (contacto / vencida / borrada); al morir descuenta del registro.
4. Metas: `PatrolRouteGoal` (líder) y `FollowLeaderGoal` (resto); `PatrolGoal` solo para los sueltos.
5. Aviso de grupo en `updateState`.
6. `PatrolSpawner`: tick del servidor, lugar válido, `ForgeEventFactory.onFinalizeSpawn` (InControl puede cancelar).
7. Comandos `/saqueador patrulla [tamaño]` y `/saqueador patrullas`.
8. GameTests: aviso de grupo, compañero caído, estructura de grupo, seguir al líder, líder nuevo, patrulla vencida.
