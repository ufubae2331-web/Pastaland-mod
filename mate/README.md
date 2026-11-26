# PastaLand Mate 🧉

Mate para el servidor PastaLand (Fabric **1.21.11**): yerba, mate, termo, agua caliente, cebar,
tomar y pasar el mate a tus amigos.

**Es un mod solo de servidor.** Tus amigos entran con su Minecraft normal. Para que el mate, el termo
y la yerba se vean en 3D, el servidor les envía un pequeño paquete de recursos al entrar.

![Mate en la mano](docs/mate-mano.jpg)

![Mate, termo y yerba en el inventario](docs/mate-inventario.jpg)

## Cómo tomar mate

| Paso | Cómo |
|---|---|
| **Yerba** | Seca hojas de cualquier árbol en un **ahumador**, un **horno** o una **fogata**. |
| **Mate** | Mesa de trabajo: **calabaza + pepita de hierro** (la bombilla). |
| **Termo** | Mesa de trabajo, en vertical: **lingote de hierro, cristal, lingote de hierro**. |
| **Agua** | Termo en la mano, **clic derecho mirando al agua** (o a un caldero con agua). |
| **Calentar** | Termo en la mano, clic derecho en una **fogata, fuego u horno encendido** (o bloque de magma). |
| **Cargar** | **Mate en una mano y yerba en la otra**, clic derecho. |
| **Cebar** | **Mate en una mano y termo caliente en la otra**, clic derecho. |
| **Tomar** | **Mantén clic derecho** con el mate cebado. |
| **Pasar** | Clic derecho a otro jugador con el mate en la mano: se lo das. |

La segunda mano se usa con la tecla **F** (cambiar objeto de mano).

**Detalles:**
- Una carga de **yerba da 10 cebadas**. Después se **lava** y hay que cambiarla (mate + yerba nueva).
- Un **termo lleno da 12 cebadas**.
- Tomar un mate da **velocidad y prisa minera durante 1 minuto**.
- **¡El agua para el mate no se hierve!** Si calientas el termo en **lava**, el agua hierve y el mate
  sale **quemado**: amargo, con un poco de mareo y menos energía.
- Si con el termo en la otra mano **mantienes** clic derecho, al terminar un mate se ceba el siguiente.
- Si alguien dice **«gracias»** en el chat con el mate en la mano, se anuncia que ya no quiere más,
  como en una ronda de verdad.

| Cebar | Pasar el mate |
|---|---|
| ![Cebar](docs/mate-cebar.jpg) | ![Pasar](docs/mate-pasar.jpg) |

## Comandos

| Comando | Quién | Qué hace |
|---|---|---|
| `/mate` o `/mate ayuda` | Todos | Explica cómo tomar mate. |
| `/mate kit` | OP | Da un mate, un termo y 8 de yerba. |
| `/mate paquete <enlace>` | OP | Pone el enlace del paquete de recursos, lo comprueba y lo envía. |
| `/mate estado` | OP | Muestra si el enlace es correcto y, jugador por jugador, si tiene el paquete cargado. |

## Instalación

1. Sube `pastaland-mate-1.0.0.jar` a la carpeta **`mods` del servidor**, junto al de Navidad. Usa la
   misma Fabric API, no hace falta otra.
2. Reinicia el servidor. En la consola debe salir `PastaLand Mate cargado 🧉`.
3. Descarga del servidor **`config/pastaland-mate/PastaLand-Mate.zip`**, súbelo a
   **https://mc-packs.net** y copia el **"Download URL"**.
4. En el juego, siendo OP: **`/mate paquete <enlace>`**. Espera el mensaje
   **"Paquete del mate: correcto ✔"**.
5. Sal y vuelve a entrar, acepta el paquete y comprueba con `/mate estado` que pone **"cargado ✔"**.

A diferencia del de Navidad, este paquete se envía **todo el año** a todos los que entran.

> Si un jugador no tiene el paquete, verá el mate, el termo y la yerba como patatas venenosas (con su
> nombre y su descripción). Funcionan igual, solo cambia el aspecto.

## Cómo funciona (para administradores)

- El mate, el termo y la yerba son objetos vanilla (una patata venenosa a la que se le quita la comida)
  con su propio modelo 3D del paquete de recursos y su estado guardado en el objeto. No se registran
  objetos nuevos, por eso los clientes vanilla pueden entrar.
- No se pueden comer ni echar al compostador.
- Los modelos 3D y las texturas son dibujos originales generados con `tools/generar_mate.py` y
  `tools/modelos_3d.py`.

## Compilar

```bash
./gradlew build
```

El `.jar` queda en `build/libs/pastaland-mate-1.0.0.jar`.
