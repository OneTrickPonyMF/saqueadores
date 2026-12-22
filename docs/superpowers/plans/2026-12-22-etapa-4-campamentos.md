# Etapa 4 — Campamentos y reaparición

> Ejecutado en línea (superpowers:executing-plans). Spec: docs/superpowers/specs/2026-12-21-saqueadores-design.md

**Objetivo:** campamentos que aparecen al generar terreno nuevo (3 diseños), con 3–6 saqueadores que no
desaparecen (guardias que recorren el perímetro y otros sentados en la fogata; de noche todos a la fogata),
cofres por jugador (Lootr) y reaparición a los 14 días de juego si el campamento quedó vacío.

## Decisiones de construcción
- Cada campamento tiene un bloque "núcleo" (con aspecto de adoquín, irrompible) bajo la fogata. Su block entity
  hace aparecer a la gente la primera vez que la zona se activa y revisa la reaparición cada 5 s.
- Registro de campamentos guardado en el mundo (vivos, vacío desde el día X, posiciones de cofres).
- Reaparición: vacío + 14 días (por la hora del día, cuenta noches salteadas al dormir) + ningún jugador a < 64
  bloques + sin camas en el campamento + no reclamado con FTB Chunks (por reflexión, opcional).
- Recarga de cofres: en cada lugar donde había un cofre o barril y sigue habiéndolo, se pone uno nuevo con la
  tabla de botín (con Lootr, su cofre: botín nuevo para todos). Lo que los jugadores rompieron no se repone.
- Botín: tabla propia con funciones del mod (arma al azar de la config, munición, ítem opcional de otro mod).
- Generación: estructura jigsaw de una pieza, 3 plantillas .nbt generadas por script, separación 50 chunks
  (≈800 bloques) con excepción 1 en Sparse Structures; biomas de llanura, bosque, taiga, sabana, desierto y nieve.
- Sentados: pose de piernas sentadas en el render (sin montar nada).
- Comandos: /saqueador campamento <tipo> (pone uno donde estás) y /saqueador campamentos (estado).

## Tareas
1. Lógica pura (CampRules, CampRegistry) con pruebas.
2. Bloque núcleo + block entity + datos del mundo.
3. Saqueador: campamento, rol, sentado, metas de guardia y fogata, muerte descuenta.
4. Botín: funciones y tabla.
5. Plantillas y archivos de generación.
6. Comandos, textos, configuración.
7. GameTests: aparece la gente, reaparece al vencer, no reaparece con cama, botín no vacío, estructura registrada.
