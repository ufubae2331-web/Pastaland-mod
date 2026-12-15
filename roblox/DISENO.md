# ¡Pasta Sobre Ruedas! — Documento de diseño

Juego **incremental cooperativo** de Roblox (1 a 4 jugadores): un grupo de chefs viaja en una
autocaravana-restaurante de pueblo en pueblo, monta su puesto, cocina pasta y la vende.
Público: niños. Estilo: colores saturados, formas redondas, emojis grandes, todo rebota.

## Referentes de Roblox en los que se basa

| Juego | Qué tomamos |
|---|---|
| **Work at a Pizza Place** | Cocina por estaciones (coger → cocer → salsa → servir), roles cooperativos |
| **Restaurant Tycoon 2** | Clientes con pedidos y paciencia, propinas por rapidez |
| **Pet Simulator / Bee Swarm** | Números grandes que salen volando, colección (recetas), zonas que multiplican (pueblos) |
| **Tycoons clásicos y simuladores** | Mejoras con coste exponencial y **renacer** (prestigio) con bono permanente |
| **Doors / Piggy** | Lobby con salas (públicas y privadas con código) y elección de dificultad antes de jugar |

## Bucle de juego

```
LOBBY ─► VIAJE ─► MONTAJE ─► SERVICIO ─► RESUMEN ─┐
  ▲        ▲                                       │
  │        └──────── (el anfitrión elige pueblo) ◄─┤
  └──────────────── (volver al lobby) ◄────────────┘
```

1. **Lobby**: eliges dificultad y juegas solo, creas sala pública, sala privada (código de 4
   cifras para amigos) o te unes a una sala del servidor. El anfitrión empieza cuando todos
   están listos.
2. **Viaje**: todos van sentados en la autocaravana.
   - **1 jugador**: conduce el 🤖 piloto automático (esquiva conos y busca monedas). Si quiere,
     puede tomar el volante.
   - **2 o más**: **alguien tiene que conducir**; sin conductor la autocaravana se para.
     El conductor esquiva conos/cajas y recoge monedas 🪙.
   - Los pasajeros tocan **AMASAR** 🥖: cada masa fresca da ×1.5 a un plato en el servicio.
3. **Montaje**: 5 tareas repartibles (ventanilla, toldo, mesas, fogones, cartel de ABIERTO).
4. **Servicio** (100 s): llegan clientes con pedido (pasta + salsa) y barra de paciencia.
   Coger pasta → olla → salsa → servir en la ventanilla. Combo por servir seguido sin que
   nadie se enfade (hasta ×2). El 🤖 Ayudante Ñoqui sirve solo si se ha comprado.
5. **Resumen**: estrellas del día (⭐⭐⭐ = +20 % bono), y el anfitrión elige el siguiente pueblo.

## Progresión (incremental)

- **Monedas** 🪙 por plato = precio pasta × salsa × pueblo × mejoras × propina × dificultad ×
  combo × masa fresca × estrellas. Cada jugador del grupo cobra cada plato con *sus* mejoras.
- **Mejoras** (coste `base × crecimiento^nivel`): Receta de la Abuela, Olla Turbo, Cartel
  Brillante, Música Alegre, Propinas Doradas, Motor Cohete, Rodillo Mágico, Olla Gigante,
  Ayudante Ñoqui. Las del vehículo/puesto usan el mejor nivel del grupo.
- **Recetario**: 5 pastas y 5 salsas que se desbloquean (colección).
- **Pueblos**: 6 destinos con multiplicador creciente (×1 → ×110).
- **Renacer Estelar** ⭐: a partir de 25K ganadas; reinicia todo salvo estrellas;
  cada estrella da +10 % monedas para siempre.

## Dificultades

| | Paciencia | Monedas | Clientes | Extra |
|---|---|---|---|---|
| 🐣 Fácil | ×1.7 | ×0.8 | ×0.8 | — |
| 🍝 Normal | ×1 | ×1 | ×1 | — |
| 🔥 Difícil | ×0.7 | ×1.5 | ×1.2 | Chocar hace perder masa |
| 🤪 Chef Loco | ×0.5 | ×2.2 | ×1.45 | La pasta olvidada en la olla se pasa |

## Arquitectura técnica

- Todo el mundo se construye por código con Parts (no depende de modelos de la Toolbox).
- Una sola *place*: el lobby está en el origen y cada partida se construye en su propia franja
  lejana (`Config.ORIGEN_PARTIDAS`). Más adelante se puede pasar a lugares separados con
  `TeleportService` + servidores reservados.
- El servidor es la autoridad: el cliente solo envía volante/acelerador, toques de amasar y
  acciones de menú; todo se valida en el servidor.
- Guardado con `DataStoreService` (autoguardado cada 2 min y al salir). Si no se pudo leer el
  progreso, no se guarda para no pisarlo.

## Pendiente / ideas siguientes

- Sonidos y música (necesitan IDs de audio de la biblioteca de Roblox).
- Animaciones de los clientes y del personaje al cocinar.
- Recompensa diaria, logros, insignias (Badges) y pases de juego (Game Passes).
- Suavizar en el cliente el movimiento de la autocaravana (ahora la mueve el servidor).
- Equilibrado fino con datos de partidas reales.
