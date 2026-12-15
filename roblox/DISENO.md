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

## Retención y extras (versión 0.3)

- **Tutorial con flechas** 🧭: durante los 2 primeros días una línea y un resaltado amarillo
  llevan al siguiente sitio (caja de pasta del pedido más urgente → olla → salsa → ventanilla).
  Se activa/desactiva con el botón «Guía».
- **Recompensa diaria** 📅 con racha de 7 días y **regalos por tiempo jugado** 🎁 (3, 10, 20 y 35 min).
  Los premios crecen con el mejor pueblo desbloqueado.
- **Ganancias sin conexión** 🤖: si tienes el Ayudante Ñoqui, sigue vendiendo (al 25 %, máx. 8 h).
- **Mascotas** 🥚: huevos sorpresa (8 mascotas, 5 rarezas); se llevan hasta 3 y suman % de monedas.
  Flotan detrás del jugador.
- **Estilo** 🎨: pinturas de la autocaravana (la del anfitrión) y gorros de chef.
- **Logros** 🏆 con premio en monedas (y opcionalmente insignias de Roblox).
- **Clasificación global** en el lobby (se activa al publicar el juego).
- **Eventos del servicio**: cliente 👑 VIP (paga ×5, tiene prisa) y ⚡ hora punta (15 s, ×2 clientes y monedas).
- **Carretera con más vida**: coches lentos que adelantar y zonas ⚡ turbo.
- **Sonidos** (incluidos en Roblox) y hueco para música; **hora del día** según la fase.
- **Movimiento suave**: cada cliente anima la autocaravana y los coches; el servidor solo publica
  posición y velocidad.
- **Guardado seguro**: bloqueo de sesión para no perder progreso si se entra en dos servidores.
- **Tienda VIP** 💎 preparada (pases y productos): aparece al poner los IDs en `Config.luau`.

## Versión 0.4

- **Pantalla de carga** animada (ReplicatedFirst) que espera al mundo y a tus datos, con consejos.
- **Ajustes** ⚙️ guardados en el perfil: volumen de música y efectos, gráficos bajos (sin brillo,
  atmósfera ni sombras; menos confeti) y temblor al chocar.
- **Invitar amigos** 💌 con la ventana de invitación de Roblox (lobby, sala y partida).
- **Bono de amigos** 🤝: +10 % de monedas por cada amigo de Roblox en el grupo (máx. +30 %).
- **Misiones diarias** 📋: 3 al día entre 8 tipos (servir, salsa concreta, monedas de carretera,
  días completados, combo, amasar, VIP, jugar acompañado). Premio según el mejor pueblo.

## Versión 0.5

- **Protección contra trampas**: el servidor comprueba la distancia a cada estación de la cocina
  y del montaje, limita el ritmo de acciones (cocina y compras) y valida los tipos de lo que llega.
- **Estadísticas** (`Analitica.luau`, AnalyticsService): embudo de jugadores nuevos (entra →
  primera partida → llega → primer plato → primer día → primera mejora), economía (monedas que
  entran por día y que salen por compra) y eventos de dificultad y pueblo. Se ven en el
  Creator Dashboard → Analytics.
- **Extras** 🧆🍄🍤 (albóndigas, champiñones, gambas): se ponen después de la salsa. Un 35 % de los
  clientes pide uno si lo tenéis; el plato paga ×1,4 / ×1,6 / ×2. Se compran en Recetas.
- **Crítico gastronómico** 🧐: desde el 3.er día, una vez por servicio; tiene menos paciencia y
  siempre pide extra si existe. Si queda contento: +50 % de lo ganado ese día. El ayudante no le sirve.
- **La Gran Gira** 🗺️: un sello 🏅 por cada pueblo con un día de 3 estrellas; con los 6, logro de 5M.
- **Eventos de temporada** (`Temporadas.luau`, por fecha UTC): Navidad (1 dic – 6 ene, nieve y
  gorros navideños) y Halloween (20 oct – 2 nov). Durante el evento todo paga +25 %.

## Pendiente / ideas siguientes

- **Probarlo en Studio** con varios jugadores y ajustar lo que se vea raro.
- **Música**: elegir pistas en la Toolbox (Audio) y pegar sus IDs en `src/client/Sonidos.luau`.
- **Modelos 3D** hechos a mano (autocaravana, clientes, mascotas) en Studio o Blender.
- Animaciones de caminar para los clientes y de cocinar para el personaje.
- Curvas y puentes en la carretera.
- Dividir lobby y partidas en lugares separados si el juego crece mucho.
