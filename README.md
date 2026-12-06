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
  **1 cubo de leche por galletas de Papá Noel**.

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


## Actividades nuevas

- **🧭 Tesoros escondidos:** cada día se esconden 5 cofres cerca del spawn (`/navidad tesoros` da
  pistas por distancia y bioma; cerca de uno, la barra de acción avisa). Quien más encuentra en cada
  **semana de 7 días desde el inicio del evento** gana la Brújula del Cazatesoros, 2 diamantes y 2
  manzanas doradas; la última semana se paga al terminar el evento.
- **📜 Misiones diarias:** 3 misiones al día (iguales para todos). Cada una da 2 puntos buenos y un
  regalo; completar las 3 da un regalo extra. `/navidad misiones`.
- **🎁 Amigo invisible:** el OP sortea; cada uno regala en secreto con `/navidad amigo regalar`. Se abre
  en la ceremonia del árbol. Si alguien no regala, Papá Noel lo cubre (y el olvidadizo gana un punto malo).
- **🏆 Concurso:** mejor muñeco de nieve, casa mejor decorada o el tema que quieras. Los jugadores se
  inscriben junto a su obra y se vota desde una ventana que permite visitar cada obra.
- **🔨 Duelo de construcción contrarreloj:** parcelas de 11×11 en creativo con tema sorpresa. El inventario
  de cada jugador se guarda y se devuelve intacto al terminar (también si se desconecta o se cae el
  servidor). Al acabar se vota la mejor obra.
- **🧝 Duendes de Papá Noel:** aparecen en las aldeas con un encargo distinto cada día. Llevarles lo que
  piden da 3 puntos buenos y un regalo (hasta 3 encargos por día). Con el paquete de recursos se ven como duendes de verdad: traje
  verde con cuello rojo, cinturón dorado, piernas a rayas, orejas puntiagudas y gorro verde 3D con
  cascabel. Sin el paquete se ven como un aldeano pequeño con el nombre "Duende".

  ![Duende](docs/duende.jpg)
- **🎶 Coro de aldeanos:** por la noche, los aldeanos junto a la campana cantan villancicos con notas
  musicales. No necesita paquete de recursos.
- **🏆 Premios PastaLand:** al terminar el evento (o cuando el OP quiera), ceremonia con 11 títulos
  anunciados uno a uno, trofeo con la cabeza de cada ganador, un **libro personal** para cada jugador
  (sus números y su puesto en cada categoría, sus títulos, lo que se logró entre todos y una carta de
  Papá Noel según cómo se portó) y un **salón de la fama** junto al árbol hasta el próximo evento.

Todos los comandos están en [`dist/COMANDOS.md`](dist/COMANDOS.md).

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
| `/pastaland navidad paquete <enlace>` | Pone el enlace del paquete de recursos, lo comprueba y lo envía. |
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

- **Todos los mobs llevan un gorro de Navidad 3D** (con borde de piel, la punta caída y pompón): animales, aldeanos, gólems, monstruos, del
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

## Panel del OP ⚙

![Panel de Navidad](docs/panel.jpg)

Con **`/pastaland panel`** se abre una ventana de cofre con todo el evento. Con el paquete de
recursos se ve con un **fondo navideño** propio (borde de bastón de caramelo, nieve y acebo; la fila
de estado en madera y la de acciones en rojo). Sin el paquete, se ve el cofre normal.

- **Arriba:** el estado del evento (clic para cambiar entre AUTO → ACTIVADO → DESACTIVADO), un
  resumen y el botón de cerrar.
- **En medio:** un interruptor por cada función. Brilla si está activada y se apaga o enciende con
  un clic. Los cambios se guardan al momento en la configuración.
- **Abajo:** botones de acción: empezar o terminar una guerra de bolas, la Noche del Krampus,
  lanzar el trineo, empezar una carrera, traer a Papá Noel, probar el Año Nuevo, poner el árbol,
  repartir el árbol y ver la lista de buenos y malos.

Arriba a la derecha hay un botón para **recargar la configuración** si editaste el archivo a mano.
Cada vez que un OP cambia algo desde el panel queda apuntado en el registro del servidor.

## Funciones del evento

| | |
|---|---|
| ![Calendario](docs/calendario.jpg) | ![Regalo](docs/regalo.jpg) |
| ![Trineo de Papá Noel](docs/trineo.jpg) | ![Árbol comunitario de noche](docs/arbol.jpg) |
| ![Noche del Krampus](docs/noche-krampus.jpg) | ![Guerra de bolas](docs/guerra-bolas.jpg) |
| ![Luces en las vallas](docs/luces.jpg) | ![Rudolph Dorado](docs/rudolph-dorado.jpg) |

![Cuenta atrás de Año Nuevo en el cielo](docs/ano-nuevo-cielo.jpg)

### 🎄 Calendario de Adviento
- **Del 1 al 24 de diciembre**, aunque el evento de nieve aún no haya empezado.
- Cada jugador abre un regalo al día con **`/calendario`**. Al pasar el ratón por un día ya abierto
  se ve lo que te tocó.
- **Días perdidos:** si alguien no pudo conectarse, puede abrir más tarde los **3 últimos días** que
  se perdió (salen como cofres de ender). Se puede desactivar en el panel. Así una cuenta nueva el 24
  no se lleva el calendario entero de golpe.
- El **lingote de netherita del día 24** es para quien abrió al menos 12 días; si no, toca un
  escombro ancestral.
- Al conectarse, avisa de cuántos regalos tiene sin abrir.

Los premios están pensados para un **survival avanzado**: útiles y valiosos, pero nada que rompa el
juego (ni élitros, ni manzanas encantadas, ni armaduras hechas).

| Día | Premio | Día | Premio |
|---|---|---|---|
| 1 | 32 zanahorias doradas | 13 | Libro: Caída de pluma IV |
| 2 | Libro: Irrompibilidad III | 14 | 6 manzanas doradas |
| 3 | 16 perlas de ender | 15 | Plantilla de mejora de netherita |
| 4 | 2 caparazones de shulker | 16 | Libro: Fortuna III |
| 5 | 16 frascos de experiencia | 17 | 2 caparazones de shulker |
| 6 | Disco *Jingle Bells* + 16 galletas | 18 | Disco *Deck the Halls* + 3 etiquetas |
| 7 | Libro: Eficiencia V | 19 | Libro: Reparación |
| 8 | 4 diamantes | 20 | Tótem de inmortalidad |
| 9 | 12 varas de blaze | 21 | 32 frascos de experiencia |
| 10 | Libro: Protección IV | 22 | Libro: Saqueo III |
| 11 | 2 escombros ancestrales | 23 | Disco *Noche de Paz* + 2 escombros ancestrales |
| 12 | Disco *We Wish You…* + tarta | **24** | **Gorro Edición PastaLand + lingote de netherita + tarta + 16 cohetes** |

### 🎁 Regalos escondidos
- Cada 10 minutos aparece un regalo (caja de colores con lazo) en algún sitio a 18–40 bloques de
  cada jugador, con un aviso en pantalla y un destello para encontrarlo.
- Solo para jugadores activos: quien lleva 5 minutos sin moverse (AFK) no recibe regalos.
- Se abre con clic. Da 1 o 2 cosas al azar (galletas, cohetes, esmeraldas, manzana dorada, algún
  diamante y, con suerte, un disco de villancico).
- Desaparece a los 15 minutos si nadie lo encuentra. **`/navidad ranking`** muestra quién ha
  encontrado más.
- Los regalos están hechos con bloques normales de Minecraft: **los ve todo el mundo**, sin paquete.

Con el paquete de recursos los regalos son **cajas 3D con cinta y moño** (5 colores).

### ❄ Guerra de bolas de nieve
- Durante el evento, las bolas de nieve empujan un poco a los jugadores (sin hacer daño).
- Un OP empieza una **batalla de 5 minutos** con marcador en pantalla. Gana quien más veces
  acierte a otros jugadores, con podio en el chat. Premios: **2 regalos al 1.º, 1 al 2.º y al 3.º, y
  1 a cada uno que acertó 5 o más**. Darle una y otra vez al mismo jugador solo cuenta una vez cada
  3 segundos (no vale farmear con una cuenta quieta).

### ⛄ Muñeco de nieve de la suerte
Quien construye un gólem de nieve recibe velocidad, salto y suerte un rato, con una lluvia de copos.
Como mucho una vez cada 5 minutos, para que no se abuse con granjas.

### 😈 Noche del Krampus
- Algunas noches del evento (20 % de probabilidad) salen grupos de Krampus, con título en
  pantalla, niebla roja y ruido de cadenas.
- **Los Krampus de esta noche no rompen bloques**: su explosión hace daño pero no destroza casas.
  Los Creepers normales explotan como siempre.
- Al amanecer desaparecen y **quien derrotó al menos 2 Krampus y sobrevivió sin morir recibe un
  regalo de Papá Noel**. Encerrarse en casa no vale, y **si alguien duerme** (o se cambia la hora) la
  noche termina **sin regalos** para nadie.

### 👹 La Pesadilla del Krampus (el jefe final)
El 31 a las 22 h (o cuando un OP la abra con `/pastaland pesadilla abrir` o desde el panel) aparece
un **portal de piedra tallada con la marca del Krampus** delante del OP: escalones, columnas de basalto
con capiteles y calaveras, arco apuntado con clave, faroles de almas y cadenas colgando, cuernos enormes
encima, velas rojas y nieve negra cayendo. Quien lo cruza entra en otra dimensión:

| El Krampus | El portal |
|---|---|
| ![El Krampus en 3D](docs/pesadilla-krampus.jpg) | ![El portal de la pesadilla](docs/pesadilla-portal.jpg) |

1. **La esfera de nieve.** La primera vez que entras, la **cámara vuela como en una película** desde lo
   alto de la bola hasta la puerta, **un rayo cae en el pararrayos de la torre** y las **ventanas se van
   encendiendo una a una**, con luz de verdad dentro de cada cuarto (funciona con el cliente vanilla). Dentro de la bola hay una casa embrujada de dos pisos y desván, con una **torre
   octogonal de 5 pisos** (escalera de mano, mirador acristalado con catalejo y aguja con pararrayos) y un
   **sótano** al que se baja por una trampilla (barriles, jaulas, cadenas, el nido del Krampus de paja y
   huesos y la **lista de niños malos** con los nombres de los jugadores conectados). La escalera es
   abierta, con baranda y un cuadro en el descanso, y el desván está lleno: cuna que se mece sola,
   muñecos, jaula, baúles y telarañas. De noche las ventanas brillan naranja desde fuera. Planta
   baja de piedra vieja y primer piso de estuco con entramado de madera, porche con columnas y
   mecedora, tejado con buhardillas y hastial sobre la entrada, ventanas con postigos y una chimenea
   de ladrillo con remate de piedra. Por dentro está amueblada (salón con chimenea, sofá, librería y
   reloj de pie; comedor y cocina; cuarto de los niños; dormitorio; desván; cobertizo con banco de
   trabajo) y decorada con los **modelos 3D del paquete**: guirnaldas de bombillas de colores que
   parpadean (y se apagan con los apagones), bolas y estrella en el árbol, regalos, la corona de la
   puerta, el gorro de Papá Noel abandonado en la mecedora, el saco en el desván, un reno helado y el
   trineo volcado en el jardín. Quien no tenga el paquete ve **versiones hechas con bloques** de
   los adornos (bolas, estrella, regalos con lazo, trineo, saco), así que la casa nunca queda vacía. Hay además un muñeco de nieve que te sigue con la mirada, huellas
   de pezuña y sustos: el Krampus **ronda por fuera** y se para a mirarte por las ventanas (de noche se
   le ven los ojos rojos, y cuando se queda mirando brillan hasta a través de las paredes; si te
   acercas, desaparece con una risa), las **puertas se cierran de golpe**, se oyen **pasos en el piso
   de arriba**, risas y susurros detrás de las paredes, y las **luces parpadean** antes de que se asome.
2. **El puzzle.** El Krampus escondió **4 campanas** (tintinean cuando estás cerca) y **cada partida
   en un sitio distinto** (cocina, sótano, comedor, cuarto de los niños, dormitorio, torre, desván,
   cobertizo, trineo…). Por la casa hay **notas de los niños** (Tomi y Lucía) con pistas de dónde mirar, y
   cada campana encontrada desvela **una página de su diario** (la última está clavada en el altar de la
   guarida). Cada escondite tiene **su propio susto**: en el sótano la trampilla se cierra de golpe y brillan
   dos ojos en el nido, en la torre cae un rayo, en el desván la cuna se mece sola y suena la cajita.
   Cada zona tiene su ambiente (goteo y cadenas abajo, viento en la torre, crujidos en el desván), y la
   cajita de música suena de vez en cuando desde la chimenea, llamando.
   **Con la cuarta campana, el Krampus entra en la casa:** hay **20 segundos para llegar al árbol** del salón
   mientras te persigue atravesando paredes; si te alcanza, te lanza a la nieve. Al colgarlas en
   el árbol, la **cajita de música** de la chimenea toca una melodía que hay que **repetir tocando las
   campanas del árbol** (3 rondas cada vez más largas). Cada campana tiene **su color** (🔴 roja,
   🟢 verde, 🔵 azul, 🟡 dorada): al sonar suelta chispas de ese color y brilla, así que se puede jugar
   sin sonido. Si alguien falla: apagón y el Krampus aparece **de golpe delante de su cara**.
3. **La chimenea** se convierte en un portal de fuego rojo que lleva a la **guarida**: una arena de
   piedra negra con jaulas colgando, árboles retorcidos, el **altar del Krampus** (escalinata, trono de
   respaldo alto con calavera, vitral rojo, columnas de basalto con faroles de almas, estandartes y el
   botín robado amontonado; al empezar la pelea aparecen sus cuernos y el saco de regalos robados, que
   estallan en fuegos artificiales cuando gana el grupo), fogatas azules y
   naranjas, calderos y grietas de lava entre las rocas, vetas de magma y brasas que suben por el aire.
   Está iluminada para que se vea bien la pelea; la oscuridad del rugido dura poco.
4. **La pelea.** Al llegar, el Krampus está **sentado en su trono**: abre los ojos, ruge y salta tan alto
   que se pierde en el cielo… del que **cae con un pisotón**, ruge y ataca: zarpazos con la vara,
   latigazos con la cadena que te arrastran, saltos que aplastan, embestidas, lluvia de carbón y
   diablillos. Antes de cada golpe hay un **aviso**: un cascabel y una marca roja en el suelo donde va
   a pegar. Echa vapor por la boca y le brillan los ojos. Tiene 3 fases y se adapta a cuántos
   pelean (ver abajo). Mecánicas para pelear con cabeza, no solo a espadazos:
   - **Esquiva la embestida:** si se estampa contra las rocas del borde se queda **aturdido 3 s**
     (estrellitas, de rodillas) y recibe un **50 % más de daño**. Si embiste al aire, resopla un momento.
   - **El saco (fase 2+):** agarra al que tiene delante y lo mete en su saco (oscuridad, daño lento).
     Los demás tienen que **pegarle para romperlo** (3-4 espadazos); quien jugaba solo se escapa a los 3 s.
   - **Las campanas del trineo:** las 4 campanas de la casa cuelgan en el borde de la arena, brillando
     en su color. Cada ~40 s suenan una melodía de 3 notas; si alguien la repite en orden (15 s de
     plazo) las cadenas **atrapan al Krampus 5 s** con daño extra. Si alguien desafina, se callan.
   - **Furia final (<15 %):** el Krampus **revienta su propio altar** (el ventanal rojo y las calaveras
     saltan en pedazos), un **anillo de fuego** cierra la arena de 24 a 11 bloques en 30 s y quema a quien
     se quede fuera, y a los 3 s **su trineo cae ardiendo del cielo** y se estrella cerca del centro: los
     restos arden y queman a quien se pare encima. Ataca sin pausa y la música se acelera. El altar se
     repone solo al terminar.
   - **Diablillos ladrones:** si un diablillo te alcanza, te **roba un objeto** del inventario (nunca lo
     que tienes en la mano, la armadura, la linterna, el plano ni las insignias; **como mucho 3 robos
     por jugador y noche**) y sale corriendo hacia el saco del Krampus con
     el objeto brillando encima de la cabeza. **Mátalo antes de que llegue** y lo recuperas en el acto.
     Si llega, queda en el saco: **al vencer al Krampus se os devuelve todo**. Lo robado se guarda en el
     disco en cuanto se roba, así que si la pesadilla se cancela o el servidor se apaga también vuelve.
     Siempre te avisa **qué** te devolvieron (p. ej. "16× Pan, 32× Piedra").
   - **Congelados (con compañeros):** si caes en plena pelea y hay alguien más en pie, quedas **congelado
     en un bloque de hielo** (no te mueves ni recibes daño, el Krampus te ignora). Un compañero que se
     quede **3 s a tu lado** te saca (barra de progreso para los dos). Si nadie llega en 15 s, o ya no
     queda nadie en pie, vuelves a la entrada como siempre. Mientras esperás ves **quién viene, a
     cuántos metros y hacia dónde** (flecha), y **agachándote** agrietás el hielo desde dentro: con el
     hielo bien agrietado el rescate tarda la mitad. Los que siguen en pie ven una **barra azul** con el
     nombre del congelado, la distancia, una flecha y los segundos que le quedan.
   - Si por lo que sea sale de la arena o se cae, **vuelve al centro** entre humo.
5. **El botín y el resumen.** Al morir (con su animación) sale en el chat una **tabla de la pelea**:
   daño (%), golpes recibidos, caídas, campanas acertadas y rescates del saco. Cada uno recibe el
   **Botín del Krampus** según el daño que hizo, y el que más pegó se lleva el **Cuerno del Krampus**.
   Quien participó de verdad (**≥3 % del daño, o haber tocado campanas o rescatado a alguien**) recibe
   la **Corona del Krampus** (cuernos 3D que se ponen en la cabeza) y el título **😈 Vencedor del
   Krampus AÑO** delante del nombre (chat, lista de jugadores y encima de la cabeza; no se pone si el
   jugador ya está en otro equipo del marcador); el que solo miró se lleva un premio pequeño. El
   **★ Mejor compañero** (más campanas y rescates) gana además un tótem y 3 diamantes. Si tienes el
   inventario lleno, el botín va a tu cofre de ender (o te espera hasta que vuelvas a entrar).
6. **El final.** La guarida **se derrumba** (temblores, polvo y rocas que caen) y todos aparecen en el
   salón de la casa, **ya en paz**: luces encendidas, la chimenea normal, **los regalos robados devueltos
   bajo el árbol**, fuegos artificiales y la cajita tocando un villancico. Luego hay una **foto de grupo**
   delante del árbol con cuenta atrás (F1 + F2), y un **portal dorado** en el camino devuelve a todos a
   donde estaban, con su modo de juego.
7. **Récords.** Se cronometra a cada grupo desde que entra en la casa hasta vencer al Krampus. El
   **cartel del spawn** muestra los cinco mejores, el **mejor por tamaño de grupo** (solo, 2, 3, 4+) y el
   **mejor de hoy** (☠ = modo pesadilla). Al terminar se avisa si es récord general, de su categoría o del día.
8. **Logros.** Cada uno se consigue una vez, se anuncia a todo el servidor y da una **insignia** brillante:
   🛡 *Intocable* (vencerlo sin caer ni congelarte), 🎵 *Oído de oro* (la melodía sin un fallo),
   ⚡ *Pesadilla relámpago* (de la casa al Krampus vencido en menos de 4 min), 👼 *Ángel de la guarda*
   (descongelar a un compañero) y 😈 *Ladrón de ladrones* (atrapar a un diablillo con botín).

**Cada noche es distinta.** Además de los escondites al azar, cambia qué color va con qué grupo de
escondites y el **acertijo final**:
- **Melodía:** la cajita de música toca y hay que repetirla con las campanas del árbol (3 rondas).
- **Código:** sobre la repisa de la chimenea aparecen **cuatro ruedas de colores**; cada nota de los
  niños lleva escrito el número de su color. Se gira cada rueda con clic hasta poner los cuatro.
- **Cuadros:** cuatro cuadritos con una **flecha** que gira al tocarla; cada nota dice hacia dónde
  mira la flecha de su color.

**En la casa también:**
- **Linterna de Tomi:** cada uno recibe una al entrar. En la mano **da luz de verdad**, pero dura
  minuto y medio encendida (barra de carga en el objeto, parpadea al final); se **recarga junto a la
  chimenea o cualquier fogata**. Se quita al salir.
- **Plano de la casa:** cada uno recibe también el plano que dibujaron los niños. Se marca solo, para
  todo el grupo, con las habitaciones que **ya revisó alguien** (2-3 s dentro) y la **campana** de
  color que apareció en cada una. Pasando el ratón por encima se ve entero; en la mano dice en qué
  habitación estás y qué falta revisar. Funciona sin el paquete de recursos.
- **Campanas enjauladas:** las del sótano y lo alto de la torre están en una jaula. Hay una **placa**
  en otro piso (la cocina para el sótano, la planta baja de la torre para la torre): mientras alguien
  la pisa, la jaula se levanta. Jugando solo, aguantar 5 s en la placa la deja abierta 25 s.
- **El muñeco de nieve del jardín** solo se mueve cuando nadie lo mira. Cada vez que le das la espalda
  está más cerca; si te alcanza, susto, y vuelve a su sitio. Nunca entra en la casa.
- **La persecución** usa caminos de verdad: el Krampus sube escaleras, rodea muebles y cruza las
  puertas (se abren solas de golpe), con pasos que retumban y una sombra de humo. Si se traba, avanza
  como un fantasma entre almas.
- **La foto final** pone a todos en dos filas delante del árbol y la saca una **cámara fija** que ven
  todos a la vez durante la cuenta atrás.

**Modo pesadilla** (`/pastaland pesadilla abrir pesadilla`): las campanas tintinean la mitad, los sustos
llegan más seguido, las melodías de la cajita son más largas, el Krampus aguanta un 35 % más y pega un
40 % más fuerte, y en la persecución corre más. A cambio, quien participa se lleva además 4 diamantes,
2 fragmentos de netherita y una manzana de oro encantada.

**Equilibrio para grupos** (probado con bots: 1 y 4 jugadores con espada de diamante tardan lo mismo):
- Vale como si tuviera **750 de vida con un jugador** y un **75 % más por cada jugador extra**
  (2 → 1310, 3 → 1875, 4 → 2440). Se recalcula cada segundo con los que están en la arena, así que si
  alguien se va o entra a mitad de pelea también se ajusta.
- La invulnerabilidad de medio segundo tras un golpe es **por jugador**: en vanilla es para todos y
  con varios jugadores la mayoría de golpes no hacían nada.
- Si su víctima se aleja y otro le pega de cerca, se da la vuelta hacia ese. Saca más diablillos
  cuantos más jugadores hay. La cadena no arrastra al que ya está pegado a él.
- Los jugadores en **creativo** no le hacen daño ni cuentan para el botín, y los espectadores no
  mantienen viva la pelea.

**Sonido propio:** rugidos, gruñidos, cadenas, cascabeles, pisotones, risa, latidos, susurros, la
cajita de música, música de pelea y el ambiente de la casa vienen en el paquete de recursos (los
genera `tools/generar_sonidos_krampus.py`). Sin el paquete se juega igual, pero en silencio.

Si todos se desconectan en plena pelea, el Krampus espera **un minuto**: si nadie vuelve, se va.
Si el servidor se apaga a mitad de pesadilla, se limpia solo (jefe, diablillos, chunks forzados y la
chimenea), y quien estaba dentro vuelve a casa al entrar.
Dentro **no se pierde nada al morir**: vuelves al principio de la zona. El Krampus es un modelo 3D
animado hecho solo con el paquete de recursos (los jugadores no necesitan mods). La primera vez
que se usa esta versión hay que **reiniciar el servidor una vez** para que se creen las dos
dimensiones nuevas.

| La casa | La chimenea | La guarida |
|---|---|---|
| ![La casa del Krampus](docs/pesadilla-casa.jpg) | ![El portal de la chimenea](docs/pesadilla-chimenea.jpg) | ![La guarida](docs/pesadilla-guarida.jpg) |

| El altar | La persecución | El trono |
|---|---|---|
| ![El altar del Krampus](docs/pesadilla-altar.jpg) | ![¡Corred al árbol!](docs/pesadilla-persecucion.jpg) | ![El Krampus en su trono](docs/pesadilla-trono.jpg) |
| ![Acertijo de los cuadros](docs/pesadilla-cuadros.jpg) | ![El muñeco que se mueve](docs/pesadilla-muneco.jpg) | ![El trineo en llamas](docs/pesadilla-trineo.jpg) |
| ![Foto de grupo con cámara fija](docs/pesadilla-foto.jpg) | | |

### 📜 Lista de buenos y malos
- Matar aldeanos, gólems, comerciantes o mascotas te apunta en la lista de **malos**. Comerciar con
  aldeanos, criar animales y donar al árbol suma puntos de **buenos** (con tope, para no hacerlo
  con granjas).
- Papá Noel cambia sus tratos según la lista: **a los malos les da carbón** por la leche; **a los
  buenos, 8 galletas** por la leche, un regalo por 20 galletas y discos por 16.
- A medianoche, **el Krampus visita a los malos**.
- Cada jugador ve su estado con **`/navidad`**.
- **Cómo se decide:** está en la lista de **buenos** con 10 puntos buenos más 5 por cada malo (un descuido
  no condena para siempre); en la de
  **malos** si sus puntos malos × 3 superan a los buenos. Los OPs pueden sumar o quitar puntos a mano
  (también a jugadores desconectados) con `/pastaland lista buena|mala <jugador> [puntos]`.

### 🛷 Trineo de Papá Noel
Una vez por noche, el trineo (Papá Noel, su saco y 4 renos, uno con la nariz roja brillante) cruza
el cielo sobre un jugador al azar, con estela de chispas y cascabeles, **soltando regalos** que caen
al suelo. Con el paquete de recursos es un **modelo 3D** (trineo con patines enroscados, Papá Noel
con barba y gorro, el saco lleno de regalos y renos galopando); sin el paquete se ve la versión
hecha con bloques. Los renos **galopan**: alternan patas estiradas y recogidas mientras suben y bajan.
El trineo llega alto, **baja a unos 11 bloques y frena** al pasar por encima del jugador, y vuelve a
subir al irse. Los que están cerca ven en la barra de acción **hacia dónde mirar** ("delante, a tu
izquierda ←", "¡justo encima de ti!") y a cuántos bloques está.

![El trineo en 3D](docs/trineo3d.jpg)

### 🦌 Carreras de renos
1. El OP marca la salida y la meta: **`/pastaland carrera salida`** y **`/pastaland carrera meta`**.
2. **`/pastaland carrera empezar`**: los jugadores tienen 30 segundos para ir a la salida montados
   en un reno.
3. Cuenta atrás y ¡ya! Gana el primero en llegar a la meta (marcada con una columna de luz). Hay
   puestos, contador de distancia y regalos para el podio (2 al ganador, 1 al 2.º y al 3.º). Hacen
   falta **al menos 2 corredores**.

### ✨ Rudolph Dorado

![Rudolph Dorado con su estela](docs/rudolph-dorado.jpg)

- Durante el evento, cada potro que nace o caballo salvaje que aparece tiene un **3 %** de ser un
  Rudolph Dorado (nunca se convierte un caballo que ya era de alguien). Los OPs pueden crear uno con
  **`/pastaland rudolph`**.
- **El mejor caballo posible, sin romper vanilla:** velocidad 0,3375 (~14,5 bloques/s), salto 1,0
  (~5,3 bloques) y 30 de vida, el máximo de un caballo vanilla. Antes los superaba y ganaba todas
  las carreras; lo especial es el aspecto.

- **Aspecto dorado** (con el paquete de recursos): pelaje dorado con destellos, nariz roja, **astas
  doradas**, aura de destellos y una **estela dorada** al moverse, también galopando a toda velocidad.

  ![Galopando con su estela](docs/rudolph-galope.jpg)
- El pelaje es una "armadura" especial que no se puede quitar en supervivencia (por eso no lleva otra
  armadura). Da la protección de una armadura de oro. Sin el paquete, el caballo se ve como un reno normal.

### 💡 Luces de Navidad
Bombillas de colores sobre las vallas de las aldeas (las que Minecraft considera aldea, es decir,
con aldeanos, camas o puestos de trabajo cerca). De noche brillan y parpadean. **No se toca ningún
bloque**: son decoración que desaparece al terminar el evento.

### 🎄 Árbol de Navidad comunitario

**Poner el árbol**
1. Elige un árbol con tronco y hojas (natural o construido). Las hojas pueden llegar hasta 6 bloques
   del tronco.
2. Ponte pegado al tronco y usa **`/pastaland arbol aqui`** (o el botón "Elegir este árbol" del
   panel). El mod busca el tronco más cercano; si no lo encuentra, te avisa.
3. La decoración aparece mientras el evento está activo y hay alguien a menos de 80 bloques. Si
   alguien pone o rompe hojas, los adornos se recolocan solos.

Funciona también **dentro de la protección del spawn**: los jugadores sin OP donan haciendo clic en
la parte baja del tronco.

**Donar**
- Objeto en la mano y **clic derecho en el tronco** (o en las hojas, fuera del spawn).
- El primer clic **pide confirmación** ("Vas a donar 64× Diamante…"); un segundo clic dona el montón.
  **Agachado + clic** dona solo 1, sin confirmar.
- Para que cuente hay que donar **al menos 8 de lo mismo o algo especial** (herramientas, armaduras,
  libros, objetos encantados, diamantes, esmeraldas, manzanas doradas…): así nadie farmea puntos
  donando tablones de uno en uno. Los puntos de buenos por donar se dan **una vez al día**, y en el
  reparto cada donante tiene como mucho 3 turnos extra.
- **Con la mano vacía** se abre una ventana con todo lo donado y quién lo donó.
- El árbol **no acepta** tierra, piedra, roca, arena, grava, carne podrida y otros objetos sin valor
  (lista `arbolNoAcepta` en la configuración).

**Decoración y metas**
- Cuantas más donaciones, más bolas de colores y **más regalos al pie del árbol** (hasta 12 cajas).
  Con el paquete de recursos las bolas, los regalos (con lazo y moño) y la **estrella de cinco puntas
  que gira** son modelos 3D; sin él se ven hechos con bloques.
- **Metas comunitarias** (se anuncian a todos con un título):
  - **10 donaciones:** fuegos artificiales sobre el árbol cada anochecer.
  - **25 donaciones:** nieve dorada alrededor del árbol y una estrella más grande.
  - **50 donaciones:** cada jugador recibe **un regalo extra** en el reparto.
- **Villancicos de fondo** cerca del árbol para quien tiene el paquete de recursos.

**La ceremonia del reparto**
- La lanza el OP **cuando quiera** con **`/pastaland arbol ceremonia`** o con el botón "Ceremonia del
  árbol ahora" del panel. Así podéis hacerla antes de Navidad, por ejemplo un día que estéis todos.
- Si nadie la lanza, se hace **sola el 24 de diciembre a las 21:00** (`arbolHoraReparto`). Se puede
  apagar con el interruptor "Reparto automático en Nochebuena". Si ya se hizo a mano, no se repite.
- Qué pasa: cuenta atrás de 10 segundos en pantalla, fuegos artificiales, **Papá Noel baja del cielo
  junto al árbol** (se queda 3 minutos) y se reparte todo.
- **Reparto justo:** se reparte entre todos los que jugaron durante el evento, pero quien más donó
  recibe más (hasta 6 veces más turnos), y se intenta que a nadie le toque lo que él mismo donó.
  Además cada uno recibe un regalo (dos si se cumplió la meta de 50). Quien no esté conectado lo
  recibe al entrar.
- Después del reparto el árbol vuelve a cero y se puede seguir donando para otra ceremonia.

### 🎵 Villancicos
Cuatro villancicos de dominio público (Jingle Bells, We Wish You a Merry Christmas, Deck the Halls y
Noche de Paz), con arreglos propios de campanas, bajo y cascabeles. Salen como discos en el
calendario, en los regalos y en los tratos de Papá Noel. Se ponen en cualquier tocadiscos.
**Para oírlos hace falta el paquete de recursos.**

### 🎆 Año Nuevo en el cielo
La cuenta atrás de los últimos 10 segundos del 31 de diciembre se ve **en grande en el cielo**, y a
medianoche aparece el **año nuevo cambiando de color**, junto con los fuegos artificiales.

## Comandos para todos los jugadores

| Comando | Qué hace |
|---|---|
| `/calendario` | Abre el Calendario de Adviento (del 1 al 24 de diciembre). |
| `/navidad` | Tu resumen: lista de Papá Noel, regalos, donaciones, victorias. |
| `/navidad ranking` | Ranking de regalos encontrados. |
| `/navidad ayuda` | Explica todo lo que hay en el evento. |
| `/navidad misiones` | Las 3 misiones de hoy y tu progreso. |
| `/navidad tesoros` | Pistas de los tesoros escondidos de hoy. |
| `/navidad renos` | Renos perdidos de Papá Noel. |
| `/navidad mercadillo` | Qué se puede comprar con galletas de Papá Noel. |
| `/navidad casas` | Concurso de casas iluminadas (inscribirse, votar). |
| `/navidad diario` | Tu diario de Navidad. |
| `/navidad amigo` | A quién le regalas en el amigo invisible. |
| `/navidad concurso` | Visitar y votar las obras del concurso (`inscribirme`, `volver`). |
| `/navidad duelo unirme` | Apuntarte al duelo de construcción. |

## Comandos de OP

| Comando | Qué hace |
|---|---|
| `/pastaland panel` | Abre el panel con todos los interruptores y acciones. |
| `/pastaland regalo` | Suelta un regalo delante de ti (para dar sorpresas). |
| `/pastaland trineo` | Hace pasar el trineo ahora. |
| `/pastaland krampus` | Empieza la Noche del Krampus (pone la noche). |
| `/pastaland pesadilla abrir [normal\|pesadilla]` / `cancelar` | Abre la Pesadilla del Krampus delante de ti (en modo normal o ☠ pesadilla) / la cierra y devuelve a todos a casa. |
| `/pastaland pesadilla estado` / `saltar` | En qué parte va (el acertijo con su solución y dónde está cada campana) / pasa a la siguiente parte (para probar o si un grupo se atasca). |
| `/pastaland pesadilla acertijo <melodia\|codigo\|cuadros\|azar>` | Elige el acertijo final de la próxima partida. |
| `/pastaland pesadilla modelo` | El Krampus 3D hace todas sus animaciones delante de ti. |
| `/pastaland bolas empezar` / `terminar` | Guerra de bolas de nieve. |
| `/pastaland carrera salida` / `meta` / `empezar` | Carreras de renos. |
| `/pastaland arbol aqui` / `quitar` | Elige o quita el árbol comunitario (las donaciones se conservan). |
| `/pastaland arbol ceremonia` | Lanza ahora la ceremonia del reparto. |
| `/pastaland arbol donaciones` | Muestra lo donado. |
| `/pastaland arbol gestionar` | Ventana para **sacar** (clic izquierdo, va a tu inventario) o **eliminar** (clic derecho) objetos donados. También en el panel. |
| `/pastaland rudolph` | Convierte en Rudolph Dorado el caballo que montas o el más cercano. |
| `/pastaland lista` | Muestra la lista de buenos y malos con los puntos de cada uno. |
| `/pastaland lista buena <jugador> [puntos]` | Suma puntos de buenas acciones (1 si no pones número). |
| `/pastaland lista mala <jugador> [puntos]` | Suma puntos de malas acciones. |
| `/pastaland lista quitar-buena` / `quitar-mala <jugador> [puntos]` | Resta puntos. |
| `/pastaland lista reiniciar <jugador>` | Pone a cero sus puntos. |

## Papá Noel 🎅

![Papá Noel en la aldea](docs/papanoel.jpg)

| Llega bajando del cielo | El trato | Se despide subiendo |
|---|---|---|
| ![Llegada](docs/papanoel-llegada.jpg) | ![Trato](docs/papanoel-trato.jpg) | ![Despedida](docs/papanoel-despedida.jpg) |

Mientras dura el evento:

- **Cada comerciante ambulante es Papá Noel**: lleva el nombre "Papá Noel" en rojo y tiene un
  único trato, **1 cubo de leche → 6 galletas de Papá Noel** (hasta 8 veces por cada Papá Noel).
  Las **galletas de Papá Noel** (doradas, con nombre) son la moneda del mercadillo: las que se
  fabrican en la mesa de crafteo no valen, para que no se puedan comprar regalos a base de trigo.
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

Con el paquete de recursos, Papá Noel lleva a la espalda un **saco 3D lleno de regalos** (con un
bastón de caramelo asomando), **barba blanca con bigote, gorro rojo con pompón** (que giran con su
cabeza) y **panza con cinturón negro y hebilla dorada**.

Al cargar el paquete, el servidor le vuelve a enviar al jugador todo lo que tiene alrededor, así ve los
modelos 3D al instante (antes veía la versión de bloques hasta alejarse y volver).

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
3. En el juego, siendo OP: **`/pastaland navidad paquete <enlace>`** (o pon el enlace a mano en
   `paqueteUrl` dentro de `config/pastaland-eventos.json` y usa `/pastaland navidad recargar`).
4. El mod descarga el enlace y comprueba que es el paquete correcto. Si el enlace es una página web o
   el `.zip` es de otra versión, te lo dice.
5. **`/pastaland navidad estado`** muestra, jugador por jugador, si tiene el paquete "cargado ✔",
   "rechazado" o si falló la descarga. A quien le falla se le explica en el chat cómo arreglarlo.

> Ponerse el paquete a mano en la carpeta `resourcepacks` sirve para ver los trajes, pero **no para
> los gorros**: el servidor solo envía los gorros a quien ha recibido el paquete desde el servidor.
> Y el paquete solo se envía mientras el evento está activo.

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
| `regalosEscondidos` / `regalosCadaMinutos` | `true` / `10` | Regalos escondidos y cada cuánto aparece uno por jugador. |
| `calendarioAdviento` | `true` | Calendario de Adviento. |
| `calendarioRecuperar` | `true` | Permite abrir más tarde los días que un jugador se perdió (como mucho los 3 últimos). |
| `guerraBolas` / `guerraBolasMinutos` | `true` / `5` | Guerra de bolas y duración de cada batalla. |
| `munecoSuerte` | `true` | Bendición al construir un gólem de nieve. |
| `nocheKrampus` / `nocheKrampusProbabilidad` | `true` / `0.2` | Noches del Krampus y probabilidad por noche (0 a 1). |
| `buenosMalos` | `true` | Lista de buenos y malos. |
| `trineo` | `true` | Trineo de Papá Noel cada noche. |
| `carreras` | `true` | Carreras de renos. |
| `rudolphDorado` / `rudolphDoradoProbabilidad` | `true` / `0.03` | Rudolph Dorado y su probabilidad. |
| `lucesNavidad` | `true` | Luces en las vallas de las aldeas. |
| `arbolComunitario` / `arbolHoraReparto` | `true` / `21` | Árbol comunitario y hora de la ceremonia en Nochebuena. |
| `arbolRepartoAutomatico` | `true` | Ceremonia automática en Nochebuena si no se hizo antes a mano. |
| `arbolMusica` | `true` | Villancicos de fondo cerca del árbol. |
| `arbolNoAcepta` | (lista) | Objetos que el árbol no acepta como donación. |
| `villancicos` | `true` | Discos de villancicos en los premios. |
| `cuentaAtrasCielo` | `true` | Cuenta atrás y año nuevo en el cielo. |
| `fechaPrueba` | `""` | **Solo para probar:** simula otra fecha y hora (`"2026-12-31 23:59"`). Déjalo vacío en el servidor real. |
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
- Los rankings, el calendario, la lista de buenos y malos, el árbol y las carreras se guardan en
  `<mundo>/pastaland-eventos-datos.json`, así que se conservan entre reinicios.
- Todas las decoraciones (regalos, trineo, adornos del árbol, luces, textos) son entidades
  temporales que **nunca se guardan en el mundo**: si el servidor se apaga de golpe, desaparecen solas
  al volver a cargar.
- Los villancicos se generan con `tools/generar_villancicos.py`.
- Los nombres de los objetos en los mensajes se muestran en el idioma de cada jugador.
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
