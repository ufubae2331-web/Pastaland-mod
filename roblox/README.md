# ¡Pasta Sobre Ruedas! 🍝🚐

Juego incremental cooperativo de Roblox: viaja en una autocaravana-restaurante, monta el puesto
en cada pueblo, cocina pasta y véndela. Diseño completo en [DISENO.md](DISENO.md).

Proyecto escrito en **Luau** y sincronizado con Roblox Studio mediante **Rojo**.
Está separado del mod de Minecraft: todo vive dentro de esta carpeta `roblox/`.

## Estructura

```
roblox/
├── default.project.json   # Cómo se mapean las carpetas al árbol de Roblox
├── rokit.toml             # Versiones de rojo, selene y stylua
├── selene.toml            # Linter
├── stylua.toml            # Formateador
└── src/
    ├── first/   → ReplicatedFirst.Carga (pantalla de carga)
    ├── server/  → ServerScriptService.Server
    │   ├── main.server.luau   arranque
    │   ├── Datos.luau         guardado (DataStore)
    │   ├── Economia.luau      precios, compras, renacer
    │   ├── Salas.luau         salas del lobby
    │   ├── Partida.luau       viaje → montaje → servicio → resumen
    │   ├── Clientes.luau      clientes con pedidos (VIP y crítico)
    │   ├── Recompensas.luau   diario, regalos por tiempo, ganancias sin conexión
    │   ├── Misiones.luau      misiones diarias y ajustes guardados
    │   ├── Insignias.luau     logros
    │   ├── Personaje.luau     gorros y mascotas equipadas
    │   ├── Clasificacion.luau ranking global del lobby
    │   ├── Monetizacion.luau  pases y productos (Robux)
    │   ├── Analitica.luau     estadísticas (AnalyticsService)
    │   └── Mundo/             lobby, autocaravana, carretera y pueblos (hechos con Parts)
    ├── client/  → StarterPlayerScripts.Client
    │   ├── main.client.luau   arranque
    │   ├── Estado.luau        datos recibidos del servidor
    │   ├── Conduccion.luau    volante (teclado, mando, móvil)
    │   ├── Movimiento.luau    autocaravana y coches suaves
    │   ├── Guia.luau          tutorial con flechas
    │   ├── Sonidos.luau       efectos y música (pon aquí los IDs de música)
    │   ├── Ambiente.luau      hora del día por fase y nieve/tinte de temporada
    │   ├── Ajustes.luau       volumen, gráficos bajos, temblor
    │   ├── Invitar.luau       invitar amigos
    │   ├── MascotasVisual.luau
    │   └── UI/                Kit, Lobby, HUD, Tienda, Recompensas, PanelAjustes, Efectos
    └── shared/  → ReplicatedStorage.Shared
        Config, Tema, Recetas, Mejoras, Pueblos, Dificultades, Formato, Remotos,
        Cosmeticos, Mascotas, Logros, Recompensas, Misiones, Temporadas
```

**Para equilibrar el juego** basta con tocar `src/shared/Config.luau`, `Mejoras.luau`,
`Recetas.luau`, `Pueblos.luau` y `Dificultades.luau`.

Convención de nombres: `*.server.luau` = Script, `*.client.luau` = LocalScript,
`*.luau` = ModuleScript.

## Cómo empezar (en tu PC)

1. Instalá [Rokit](https://github.com/rojo-rbx/rokit) y, dentro de `roblox/`, corré `rokit install`.
2. En Roblox Studio instalá el plugin de Rojo (`rojo plugin install`).
3. Dentro de `roblox/`, corré `rojo serve`.
4. En Studio abrí un lugar, pulsá **Connect** en el plugin de Rojo y listo: los cambios del
   código aparecen en Studio al guardar.

Para generar un archivo de lugar sin Studio: `rojo build -o juego.rbxl`.

> **Guardado:** para que el progreso se guarde al probar en Studio, publica el lugar y activa
> *Game Settings → Security → Enable Studio Access to API Services*. Sin eso se juega con datos
> nuevos y no se guarda nada.

## Herramientas

- `selene src` — revisa errores comunes.
- `stylua src` — formatea el código.
