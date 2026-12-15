# Juego de Roblox

Proyecto de Roblox escrito en **Luau** y sincronizado con Roblox Studio mediante **Rojo**.
Está separado del mod de Minecraft: todo vive dentro de esta carpeta `roblox/`.

## Estructura

```
roblox/
├── default.project.json   # Cómo se mapean las carpetas al árbol de Roblox
├── rokit.toml             # Versiones de rojo, selene y stylua
├── selene.toml            # Linter
├── stylua.toml            # Formateador
└── src/
    ├── server/  → ServerScriptService.Server       (lógica del servidor)
    ├── client/  → StarterPlayerScripts.Client      (lógica del jugador, UI, input)
    └── shared/  → ReplicatedStorage.Shared         (módulos usados por ambos)
```

Convención de nombres: `*.server.luau` = Script, `*.client.luau` = LocalScript,
`*.luau` = ModuleScript.

## Cómo empezar (en tu PC)

1. Instalá [Rokit](https://github.com/rojo-rbx/rokit) y, dentro de `roblox/`, corré `rokit install`.
2. En Roblox Studio instalá el plugin de Rojo (`rojo plugin install`).
3. Dentro de `roblox/`, corré `rojo serve`.
4. En Studio abrí un lugar, pulsá **Connect** en el plugin de Rojo y listo: los cambios del
   código aparecen en Studio al guardar.

Para generar un archivo de lugar sin Studio: `rojo build -o juego.rbxl`.

## Herramientas

- `selene src` — revisa errores comunes.
- `stylua src` — formatea el código.
