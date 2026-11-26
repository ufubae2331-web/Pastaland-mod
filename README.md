# PastaLand Eventos ❄🎆

Evento de **Navidad y Año Nuevo** para el servidor PastaLand (Fabric **1.21.11**).

**Es un mod solo de servidor.** Va en la carpeta `mods/` del servidor y los jugadores entran con
su Minecraft normal, sin instalar nada.

![Aldea de llanura nevada durante el evento](docs/aldea-nevada.jpg)

## Qué hace

Mientras el evento está activo:

- **Nieva en todo el Overworld**: desiertos, junglas, sabanas, océanos… todos los biomas se
  vuelven fríos y la lluvia pasa a ser nieve.
- **El mapa se llena de nieve**: se acumulan capas de nieve en el suelo alrededor de los jugadores,
  bastante más rápido que en vanilla.
- **No para de nevar**: el clima se mantiene nevando hasta que termina el evento.
- **Copos de nieve** visibles al aire libre, para todos los jugadores.
- **Año Nuevo**: cuenta atrás en los últimos 10 segundos del 31 de diciembre y, a medianoche,
  un título de "¡Feliz Año Nuevo!" y fuegos artificiales alrededor de cada jugador que esté al aire libre.
- Mensaje de bienvenida a quien se conecta durante el evento.

Cuando el evento termina:

- Cada bioma vuelve a su clima normal y deja de nevar.
- **La nieve de los biomas cálidos se derrite sola** en unos minutos. En los biomas fríos de
  verdad (taigas nevadas, picos…) la nieve se queda, como siempre.

Ojo:

- **El agua no se congela** en biomas cálidos (para no romper granjas, ríos ni canales). Si
  quieres que se congele, activa `congelarAgua`.
- El mod **no cambia nada en los archivos del mundo**. El cambio de clima solo existe en memoria
  y se deshace al desactivar el evento o al apagar el servidor.

| Plaza de la aldea | Año Nuevo |
|---|---|
| ![Plaza nevada](docs/plaza-nevada.jpg) | ![Fuegos artificiales de Año Nuevo](docs/ano-nuevo.jpg) |

*Capturas reales de un cliente vanilla 1.21.11 en una aldea de llanura, un bioma donde normalmente nunca nieva.*

## Comandos (solo OP)

Para usar cualquier comando hace falta ser **OP** (nivel 2 o más). A quien no es OP ni siquiera
le salen en el autocompletado.

| Comando | Qué hace |
|---|---|
| `/pastaland navidad activar` | Activa el evento ya, sin importar la fecha. |
| `/pastaland navidad desactivar` | Lo apaga y evita que se active solo. |
| `/pastaland navidad auto` | Modo automático: se activa solo entre las fechas configuradas. |
| `/pastaland navidad estado` | Muestra si está activo, el modo, las fechas y la hora del servidor. |
| `/pastaland navidad recargar` | Vuelve a leer `config/pastaland-eventos.json`. |
| `/pastaland navidad probar-ano-nuevo` | Lanza ahora la celebración de Año Nuevo, para probarla. |

El modo elegido se guarda y se mantiene aunque el servidor se reinicie.

> **Jugadores que ya estaban conectados:** la nieve en el suelo y los copos se ven al instante.
> Para ver la nevada del cielo en biomas cálidos (en vez de lluvia), hay que **salir y volver a entrar**.
> El mod se lo avisa a todos en el chat al empezar el evento.

## Instalación

1. Instala en el servidor **Fabric Loader** para 1.21.11 y **Fabric API**.
2. Copia `pastaland-eventos-1.0.0.jar` en la carpeta `mods/` del servidor.
3. Reinicia el servidor. Se crea `config/pastaland-eventos.json`.
4. Revisa `zonaHoraria` (más abajo) y listo.

## Configuración — `config/pastaland-eventos.json`

| Clave | Por defecto | Descripción |
|---|---|---|
| `modo` | `AUTO` | `AUTO`, `ACTIVADO` o `DESACTIVADO`. Se cambia con los comandos. |
| `fechaInicio` | `12-20` | Primer día del evento en modo AUTO (`MM-dd`). |
| `fechaFin` | `01-06` | Último día del evento en modo AUTO (`MM-dd`). Puede caer en el año siguiente. |
| `zonaHoraria` | `""` | Zona horaria para las fechas y la medianoche de Año Nuevo, por ejemplo `Europe/Madrid`, `America/Mexico_City`, `America/Argentina/Buenos_Aires`. Si la dejas vacía se usa la del servidor, que en un hosting suele ser UTC. |
| `nevadaContinua` | `true` | Mantiene el cielo nevando durante todo el evento. |
| `aceleradorNieve` | `6` | Velocidad extra de acumulación de nieve (0 = como en vanilla, máximo 64). |
| `radioAcelerador` | `64` | Radio en bloques alrededor de cada jugador donde se acumula la nieve extra. |
| `particulasCopos` | `true` | Copos de nieve visibles al aire libre. |
| `congelarAgua` | `false` | Permite que el agua de los biomas cálidos se congele. |
| `derretirAlTerminar` | `true` | Derrite la nieve de los biomas cálidos al acabar el evento. |
| `celebrarAnoNuevo` | `true` | Cuenta atrás y fuegos artificiales a medianoche del 1 de enero. |
| `cohetesPorJugador` | `12` | Cohetes por jugador en la celebración (máximo 64). |
| `ultimoAnoCelebrado` | `0` | Lo usa el mod para no celebrar dos veces el mismo año. No hace falta tocarlo. |

Después de editar el archivo, usa `/pastaland navidad recargar`.

**¿Quieres más nieve?** Por defecto Minecraft acumula como mucho 1 capa. Para que se acumule más
alta, usa la gamerule vanilla: `/gamerule max_snow_accumulation_height 3` (de 0 a 8).

**Aviso:** con `derretirAlTerminar` activado, las capas de nieve que haya puesto un jugador en un
bioma cálido también se derriten al terminar el evento. Los bloques de nieve completos no se tocan.

## Cómo funciona (para administradores)

- Durante el evento se cambia en memoria el clima de los biomas cálidos del Overworld (temperatura
  0.0 y con precipitación). Así la nieve, la acumulación y el llenado de calderos los hace la propia
  lógica de Minecraft. Durante el evento la hierba y las hojas pueden verse un poco más frías de color.
- Normalmente el servidor no envía al cliente los datos de los biomas vanilla. Mientras dura el
  evento sí los envía, con el clima invernal, para que un cliente sin mods vea nevar.
- La acumulación extra usa la misma rutina de Minecraft (`tickPrecipitation`), así que respeta la
  luz, la gamerule de altura de nieve y dónde puede ir la nieve.
- El Nether y el End no se modifican.

## Compilar

Hace falta Java 21.

```bash
./gradlew build
```

El `.jar` queda en `build/libs/pastaland-eventos-1.0.0.jar`.

## Licencia

MIT
