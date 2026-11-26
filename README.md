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
- **Gorros de Navidad** en todos los mobs y **Creepers vestidos de Krampus** (ver abajo).
- **Los caballos son renos** con nariz roja de Rudolph y astas (ver abajo).
- **Papá Noel** (ver abajo): el comerciante ambulante se convierte en Papá Noel y cambia
  **1 cubo de leche por 10 galletas**.

Cuando el evento termina:

- Los Papá Noel que queden se despiden con su animación y se quita el paquete de recursos.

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
| `/pastaland navidad papanoel` | Hace llegar a Papá Noel junto a ti. |
| `/pastaland navidad papanoel <jugador>` | Hace llegar a Papá Noel junto a ese jugador. |
| `/pastaland navidad papanoel despedir` | Todos los Papá Noel se despiden ya. |

El modo elegido se guarda y se mantiene aunque el servidor se reinicie.

> **Jugadores que ya estaban conectados:** la nieve en el suelo y los copos se ven al instante.
> Para ver la nevada del cielo en biomas cálidos (en vez de lluvia), hay que **salir y volver a entrar**.
> El mod se lo avisa a todos en el chat al empezar el evento.

## Gorros de Navidad y Krampus 🎄😈

![Mobs con gorro de Navidad y Creepers-Krampus](docs/gorros.jpg)

| Krampus | Bruja navideña |
|---|---|
| ![El Creeper vestido de Krampus](docs/krampus.jpg) | ![La bruja con su sombrero navideño](docs/bruja.jpg) |

Mientras dura el evento:

- **Todos los mobs llevan un gorro de Navidad 3D**: animales, aldeanos, gólems, monstruos, del
  Nether… El gorro sigue la cabeza del mob al andar y al girarse. En las crías es más pequeño.
- **El Creeper va vestido de Krampus**: pelaje oscuro, ojos rojos, colmillos, lengua larga, una
  cadena alrededor del cuerpo y cuernos curvados. Explota igual que siempre.
- **La bruja no lleva gorro encima**: su propio sombrero de punta se vuelve navideño (rojo, con
  ala de piel blanca, ramita de acebo y pompón) y su túnica lleva ribete blanco y fajín verde.
- Sin gorro: el Ender Dragon, el Wither, los Ghasts, el Gigante y Papá Noel (que ya lleva el suyo).
- El gorro se oculta si el mob se vuelve invisible o se tumba a dormir.

Cómo funciona y por qué es seguro para el servidor:

- Cada gorro es un objeto decorativo de Minecraft (un "item display") que el servidor mueve con
  la cabeza del mob. **No va montado encima del mob**, así que se puede seguir montando caballos,
  cerdos y camellos, y meter aldeanos en barcas y vagonetas como siempre.
- Los gorros **nunca se guardan en el mundo**: se crean al vuelo cerca de los jugadores (radio de
  48 bloques) y desaparecen al terminar el evento.
- Hay un **máximo de 400 gorros** a la vez en todo el servidor, para que las granjas grandes no
  afecten al rendimiento.
- **Necesitan el paquete de recursos**, igual que el traje de Papá Noel. A quien no lo tiene,
  el servidor no le envía los gorros (vería cubos de "modelo que falta") y ve los Creepers normales.

## Renos 🦌

![Renos de todos los colores, con montura y armadura](docs/renos.jpg)

| Rudolph | Montando un reno |
|---|---|
| ![Nariz roja](docs/reno-rudolph.jpg) | ![Montura](docs/reno-montura.jpg) |

Mientras dura el evento, **los caballos se ven como renos**. Solo cambia la apariencia: siguen
siendo caballos, así que se domestican, se crían, saltan y corren igual, y **las monturas y las
armaduras funcionan y se ven** como siempre.

- **Un reno por cada color de caballo**, con su tono: blanco, crema, castaño, marrón, negro, gris y
  marrón oscuro. Las manchas de cada caballo (calcetines, lunares…) se siguen viendo encima.
- **Nariz roja de Rudolph**, gola de pelo claro en el cuello, collar rojo con cascabel dorado,
  vientre y grupa más claros, pezuñas oscuras y cola corta blanca.
- **Astas 3D** con varias puntas, que siguen la cabeza como los gorros (los caballos llevan astas en
  lugar de gorro). Burros, mulas y caballos esqueleto o zombi siguen llevando gorro.
- Como el resto de adornos, necesita el paquete de recursos y desaparece al terminar el evento.

## Papá Noel 🎅

![Papá Noel en la aldea](docs/papanoel.jpg)

| Llega bajando del cielo | El trato | Se despide subiendo |
|---|---|---|
| ![Llegada](docs/papanoel-llegada.jpg) | ![Trato](docs/papanoel-trato.jpg) | ![Despedida](docs/papanoel-despedida.jpg) |

Mientras dura el evento:

- **Cada comerciante ambulante es Papá Noel**: lleva el nombre "Papá Noel" en rojo y tiene un
  único trato, **1 cubo de leche → 10 galletas** (hasta 32 veces por cada Papá Noel).
- **Llegada:** baja del cielo despacio, dejando una estela de nieve. Al tocar el suelo hay un
  estallido de copos y partículas, suena "Jingle Bells" con campanas y los jugadores cercanos ven
  el mensaje "¡Jo, jo, jo!". Si un comerciante aparece de forma natural, se transforma con el
  mismo estallido.
- **Despedida:** pasados **20 minutos** (1 minuto antes avisa a los jugadores cercanos) deja de
  comerciar, sube al cielo entre copos y campanas, y desaparece con un último estallido. Si venía
  con llamas, se van con él.
- Además de los comerciantes naturales, **Papá Noel llega solo cada 60 minutos** junto a algún
  jugador conectado (se va turnando entre jugadores). En el chat se avisa a todos.
- No se bebe pociones de invisibilidad por la noche y no se le puede hacer daño.
- Su tiempo se guarda en el propio personaje, así que se respeta aunque el servidor se reinicie.

### El paquete de recursos (traje, gorros y Krampus)

Para que Papá Noel se vea **vestido**, los mobs lleven **gorro**, los Creepers sean **Krampus** y los
caballos sean **renos**,
el servidor manda a los jugadores un pequeño paquete de recursos **solo durante el evento**. Al
entrar les aparece un aviso de PastaLand y lo aceptan. Al terminar el evento se les quita solo. Si
alguien lo rechaza, puede jugar igual, pero verá al comerciante con su ropa normal.

El paquete va dentro del mod. Hay que subirlo una vez a una web porque Minecraft lo descarga
desde un enlace:

1. Arranca el servidor con el mod. Se crea `config/pastaland-eventos/PastaLand-Navidad.zip`
   (también está en `dist/` de este repositorio).
2. Súbelo a una web gratuita que dé un **enlace de descarga directa**. Por ejemplo
   [mc-packs.net](https://mc-packs.net), que está hecha justo para esto, o Dropbox cambiando
   `?dl=0` por `?dl=1` al final del enlace. Google Drive no sirve.
3. Pega el enlace en `paqueteUrl` dentro de `config/pastaland-eventos.json` y usa
   `/pastaland navidad recargar`.
4. Comprueba con `/pastaland navidad estado` que pone "Traje (paquete): enviándose".

Si no subes el paquete, Papá Noel funciona igual (nombre, trato y animaciones), pero con la ropa
del comerciante, y no hay gorros ni Krampus.

> **Si actualizas el mod**, vuelve a subir el `.zip` nuevo: el paquete cambia cuando se añaden
> cosas (como los gorros) y Minecraft no lo usará si no coincide con el del mod.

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
| `papaNoelActivo` | `true` | Activa Papá Noel durante el evento. |
| `papaNoelMinutos` | `20` | Minutos que se queda cada Papá Noel antes de despedirse. |
| `papaNoelVisitaCadaMinutos` | `60` | Cada cuánto llega Papá Noel solo junto a un jugador (`0` = solo comerciantes naturales y el comando). |
| `papaNoelUsos` | `32` | Veces que se puede hacer el trato con cada Papá Noel. |
| `gorrosActivos` | `true` | Gorros de Navidad en los mobs y cuernos de Krampus en los Creepers. |
| `radioGorros` | `48` | Radio en bloques alrededor de cada jugador en el que los mobs llevan gorro. |
| `maxGorros` | `400` | Máximo de gorros a la vez en todo el servidor. |
| `paqueteUrl` | `""` | Enlace directo al paquete del traje (ver "El traje"). |
| `paqueteSha1` | `""` | Déjalo vacío: el mod ya conoce el SHA-1 de su paquete. Solo hace falta si subes un paquete modificado. |
| `paqueteObligatorio` | `false` | Si es `true`, quien rechace el paquete no puede entrar durante el evento. |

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
- La textura de Papá Noel es un dibujo original generado con `tools/generar_textura_papanoel.py`;
  el gorro, los cuernos, el Krampus, la bruja, los renos y sus astas se generan con
  `tools/generar_gorros_krampus.py`.
  El paquete se empaqueta de forma reproducible: el mismo contenido siempre da el mismo SHA-1.

## Compilar

Hace falta Java 21.

```bash
./gradlew build
```

El `.jar` queda en `build/libs/pastaland-eventos-1.0.0.jar`.

## Licencia

MIT
