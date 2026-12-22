# Saqueadores — diseño (copia de trabajo)

Documento original y aprobado: https://claude.ai/artifact/GC15SMniVMRa526XqrDGFr
Esta copia resume los valores que usa el código. Si hay diferencias, manda el documento original.

## Qué es
Mod Forge 1.20.1 que agrega bandidos humanos hostiles ("saqueadores") que disparan con armas de TACZ,
con sigilo en tres estados, indicadores "?"/"!" que no atraviesan paredes y voces grabadas por el grupo.
Convive con Hostile Humans (se ignoran entre sí). Para el modpack y server "El Último Vectorga".

## NPC
- Modelo de jugador, 4–6 apariencias originales, armadura de cuero/hierro opcional.
- Vida 24 (configurable). Abre puertas, no rompe bloques.
- Arma elegida por pesos: cuerpo a cuerpo 40, escopeta 25, pistola 20, subfusil 10, rifle 5 (pedido del usuario: la mayoría de corta distancia o cuerpo a cuerpo). Cuerpo a cuerpo: LR Tactical (cuchillo, karambit, bate), cuchillos de Farmer's Delight, hachas. Daño cuerpo a cuerpo ×0,75.
- Munición limitada: cargadores contados; sin munición saca cuchillo o se aleja.
- Al morir puede soltar el arma con poca munición (probabilidad configurable).
- Dispara solo con línea de visión; distancia según tipo de arma; precisión peor de lejos, en movimiento, de noche.
- Reacción 0,5–1 s desde que te ve hasta el primer disparo. Daño de TACZ sin cambios.
- Pelea contra zombis que se acercan; prioridad jugadores.

## Estados (sospecha 0–100 por jugador)
| Estado | Entra | Sale |
|---|---|---|
| TRANQUILO | Al aparecer; falsa alarma; al perderte | sospecha > 30 → SOSPECHA |
| SOSPECHA | Visto de lejos/instante, ruido, compañero muerto | 100 → ALERTA; 20–30 s sin estímulo → TRANQUILO |
| ALERTA | Visto claro, golpe recibido, aviso de compañero | Sin verte: busca 30–60 s → SOSPECHA → TRANQUILO |

Vista: cono 110°, 48 bloques de día, 12 en oscuridad total (escala con luz), agachado ×0,5, corriendo ×2,
requiere línea de visión (vidrio y hojas tapan en parte). Más rápido cuanto más cerca y más centrado.
Oído: disparos 96 bloques, con silenciador 16; vidrio roto, puertas, pasos corriendo a 8 bloques (agachado no).
Un ruido lleva a SOSPECHA hacia el lugar, no directo a ALERTA.
Grupo: al entrar en ALERTA avisa a compañeros a 32 bloques. Compañero muerto encontrado → SOSPECHA.
Todo configurable.

## Indicadores
"?" amarillo en SOSPECHA que se llena con la sospecha; "!" rojo 3 s al pasar a ALERTA; nada en TRANQUILO ni en combate.
Con prueba de profundidad (no atraviesa paredes), hasta 32 bloques, cada jugador ve solo su propio nivel.
Se puede apagar en la configuración del cliente.
Si sospecha de otra cosa (un ruido u otro jugador) y no de vos: "?" gris vacío. (Decisión al implementar.)

## Voces
Situaciones: charla, sospecha, falsa alarma, contacto, combate, recarga, granada, herido, compañero caído, muerte, te mató.
.ogg mono (3D), elección al azar sin repetir dos veces seguidas, esperas por voz, un solo hablante por grupo,
subtítulos. Situación sin audio = silencio.
Audios aceptados: Contacto 1–6 (contacto), Alerta 1, 4, 6 (combate), Muerte 1–2 (muerte), Granada (granada).
Excluidos: Alerta 2, 3, 5, 7 (descargados).

## Sonidos del jugador herido (pedido 21/12)
Por qué: que las heridas se sientan y den tensión, al estilo The Last of Us.
- Parte rota: cuando un brazo, pierna o pie (First Aid) llega a 0, grita una vez.
- Poca vida: con la vida total bajo 30 %, cada 10–15 s respira agitado o se queja (el primero a los 2 s).
- Curado (alivio): cuando deja de tener poca vida, al pasar el 30 % o al tomar morfina; corta el quejido.
  Con venda o curita el quejido sigue hasta pasar el 30 % (cambios pedidos el 22/12).
- Lo oyen el herido y los jugadores cercanos (16 bloques). Los saqueadores no, salvo que se active en la
  configuración (entonces a 8 bloques → SOSPECHA).
- Audios propios del grupo en carpetas nuevas del paquete de voces ("12 - jugador parte rota",
  "13 - jugador poca vida", "14 - jugador curado"); carpeta vacía = silencio. Volumen: barra "Jugadores".
- Enfoques considerados: KubeJS (frágil para leer First Aid) o mod aparte (otro jar y otro paquete);
  elegido: dentro de Saqueadores, reusando el paquete de voces y el .bat.

## Dónde aparecen
Patrullas de 2–4 con líder; a más de 48 bloques de jugadores y fuera de vista; Overworld, superficie;
1 cada 3 jugadores, tope 6; recorren 100–200 bloques; desaparecen tras ~10 min sin contacto y lejos.
Campamentos (estructuras nuevas, cada 600–1000 bloques): 3–6 saqueadores, cofres por jugador (Lootr),
no desaparecen. Vacío → 14 días de juego → se repuebla y recarga cofres si no hay jugador a < 64 bloques,
ni cama ni reclamo FTB Chunks. No se reconstruye, solo vuelve la gente.

## Técnico
Forge 1.20.1 (47.4.x), TACZ 1.1.7 obligatorio. Percepción cada 5 ticks y solo contra jugadores a < 64 bloques.
Integración: InControl, Lootr, FTB Chunks, Jade. Repo GitHub + CI como RetroTech.

## Etapas
1. Saqueador por comando: patrulla, tres estados, dispara con TACZ.
2. Voces e indicadores.
3. Grupos y patrullas que aparecen solas.
4. Campamentos y reaparición.
5. Prueba de carga y ajuste.
