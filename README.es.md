# CleanYourTablet

[English](README.md) · **Español**

**Tu tablet Alexa, sin el launcher de Alexa.**

Cambia el launcher con anuncios de una tablet Alexa de Amazon por el que prefieras, conserva la
navegación por gestos al estilo iPad con la pequeña app **Gestos** y quita las apps de Amazon que
nunca usas. Sin root, nada permanente y se restaura con una línea.

Sin relación con Amazon.

## Empieza aquí

| Tienes | Ve a |
|---|---|
| **Un ordenador con un asistente de código** (Claude Code, Codex, Gemini CLI…) | [Inicio rápido](#inicio-rápido): el asistente hace el trabajo y tú respondes a sus preguntas. |
| **Un ordenador, sin asistente** | [A mano](#a-mano): los mismos pasos como comandos. |
| **Solo quieres los gestos** | [Instalar Gestos](#instalar-gestos). |

[Cómo funciona](#cómo-funciona) · [Inicio rápido](#inicio-rápido) · [Qué consigues](#qué-consigues) ·
[Tablets compatibles](#tablets-compatibles) · [A mano](#a-mano) ·
[Restaurar](#restaurar-la-tablet) · [Gestos](#gestos) · [Preguntas](#preguntas-frecuentes) ·
[Compilar](#compilar-desde-el-código)

## Cómo funciona

Las tablets Alexa tienen el mismo puente de depuración (adb) que cualquier Android. Activa la
depuración USB una vez y el resto son herramientas estándar de Android:

| Paso | Qué pasa |
|---|---|
| **Copia de seguridad** | Los paquetes instalados y desactivados, la app de inicio y los ajustes, con `tools/backup.sh`. |
| **Launcher nuevo** | Lawnchair (u otro) instalado y puesto como app de inicio. |
| **Gestos** | Se instala y activa primero: en las tablets Alexa el launcher de Alexa dibuja la navegación, así que hay que sustituirla antes de quitarlo. |
| **Desactivar** | El launcher de Alexa, con `pm disable-user`. |
| **Limpieza** | Los anuncios de la pantalla de bloqueo y las apps de Amazon que marques, quitadas solo para tu usuario. |

Quitar una app para tu usuario deja la copia del sistema, así que `tools/restore.sh` puede deshacer
todos los pasos.

## Inicio rápido

| Dónde | Qué hacer |
|---|---|
| **1. En la tablet** | Configuración → Opciones del dispositivo → Acerca de la tablet → toca **Número de serie** siete veces → atrás → Opciones de desarrollador → **Depuración USB** activada. Conéctala al ordenador y déjala desbloqueada. |
| **2. En el ordenador** | `git clone https://github.com/branigan/cleanyourtablet`, abre esa carpeta en tu asistente, pega [`PROMPT.md`](PROMPT.md) e indica el modelo de tu tablet. |
| **3. Sigue los pasos** | Acepta "¿Permitir depuración USB?" en la tablet y responde al asistente: qué launcher, qué apps quitar y si quieres quitar los anuncios de la pantalla de bloqueo. |

El ordenador necesita [adb](https://developer.android.com/tools/releases/platform-tools). Para
compilar Gestos también necesita un JDK 17+ y el SDK de Android (plataforma 36, build-tools
36.0.0). Si no los tienes, descarga `gestos.apk` de las
[releases](https://github.com/branigan/cleanyourtablet/releases) y dile al asistente dónde está.

Clonar el repositorio importa: el asistente usa `tools/backup.sh`, `tools/install-gestures.sh` y
`tools/restore.sh` en vez de escribir los suyos, y ahí están la copia de seguridad y el manejo
seguro de la lista de servicios de accesibilidad.

## Qué consigues

- **Tu launcher como inicio,** con el launcher de Alexa fuera de la memoria. En la tablet de prueba
  ocupaba él solo unos 235 MB de 3 GB.
- **Gestos al estilo iPad** en una barra fina abajo:

  | Gesto | Hace |
  |---|---|
  | Deslizar hacia arriba | Inicio |
  | Deslizar hacia arriba y parar un momento | Apps recientes: una fila de tarjetas con una imagen de cada una. Desliza una tarjeta hacia arriba para quitarla, mantenla pulsada para ver la información de la app |
  | Deslizar de izquierda a derecha | App anterior; la actual sale por la derecha |
  | Deslizar de derecha a izquierda | App siguiente; sale por la izquierda |

  La píldora de la barra sigue tu dedo y se pone azul cuando, al soltar, se abrirán las apps
  recientes. Las recientes también muestran la RAM libre ("RAM libre: 758 MB de 3,4 GB"), en rojo
  por debajo de 400 MB: es el momento de forzar la detención de una app pesada.
- **Sin anuncios en la pantalla de bloqueo,** y vuelves a poder poner tu propio fondo.
- **Ninguna app de Amazon que no quieras:** Prime Video, Music, Audible, Shopping, Alexa, Kids…
  solo las que marques.
- **Un teclado más ligero, si quieres:** [HeliBoard](https://github.com/HeliBorg/HeliBoard), de
  código abierto, con diccionario de español y otros 17 incluidos. En la tablet de prueba usaba
  unos 75 MB frente a los 167 MB del teclado de Amazon.

## Tablets compatibles

Gestos necesita **Android 14 o posterior** (API 34). Compruébalo con
`adb shell getprop ro.build.version.sdk` (34 o más).

| Tablet | Estado |
|---|---|
| Fire HD 8, nombre en clave ATROWI (Fire OS sobre Android 16) | Probada: todo funciona. |
| Otras tablets Alexa con Android 14+ | Debería funcionar. Abre un issue con lo que encuentres. |
| Tablets Alexa con Fire OS 7 u 8 (Android 9 u 11) | El launcher y la limpieza funcionan. Gestos no se instala. |

## A mano

[docs/fire-tablet-setup.md](docs/fire-tablet-setup.md) tiene todos los pasos como comandos, cada
uno con cómo deshacerlo (en inglés). En resumen:

```sh
tools/backup.sh                                   # 1. copia de seguridad, guarda la carpeta que muestra
U=$(adb shell am get-current-user | tr -d '\r')   #    el usuario de las apps (a menudo 10)
adb install --user "$U" Lawnchair.apk             # 2. un launcher, puesto como inicio
adb shell cmd role add-role-holder --user "$U" android.app.role.HOME app.lawnchair
./build.sh && tools/install-gestures.sh           # 3. Gestos, antes del paso siguiente
adb shell pm disable-user --user "$U" com.amazon.firelauncher   # 4. cuando Gestos funcione
```

Opcional, un teclado más ligero (el `-release.apk` de HeliBoard, de sus
[releases](https://github.com/HeliBorg/HeliBoard/releases)):

```sh
adb install --user "$U" HeliBoard_<versión>-release.apk
adb shell ime enable --user "$U" helium314.keyboard/.latin.LatinIME
adb shell ime set --user "$U" helium314.keyboard/.latin.LatinIME
adb shell pm disable-user --user "$U" com.amazon.firekeyboard   # cuando escribir funcione
```

## Restaurar la tablet

```sh
DRY_RUN=1 tools/restore.sh backup/<fecha>   # ver qué haría
tools/restore.sh backup/<fecha>             # hacerlo
adb reboot
```

Vuelve a activar el launcher de Alexa, reinstala todas las apps quitadas desde la copia, y
restaura la app de inicio, los anuncios de la pantalla de bloqueo, la velocidad de las animaciones
y tus servicios de accesibilidad. Gestos sigue instalado: `adb uninstall app.gestos` lo quita.

¿Sin copia? `adb shell pm enable --user <U> com.amazon.firelauncher` recupera la navegación, y
`adb shell cmd package install-existing --user <U> <paquete>` recupera cualquier app quitada. Un
restablecimiento de fábrica lo devuelve todo.

¿Cambiaste de teclado? `adb shell pm enable --user <U> com.amazon.firekeyboard` y elígelo en
Configuración → Sistema → Idiomas e introducción de texto (`restore.sh` no toca el teclado).

## Gestos

La app se llama **Gestos** con la tablet en español y **Gestures** en los demás idiomas.

### Instalar Gestos

Por sí sola, sin el resto de la limpieza:

```sh
./build.sh                      # o descarga gestos.apk de las releases
tools/install-gestures.sh       # la instala y activa el servicio de accesibilidad
```

O a mano: `adb install gestos.apk` y luego Configuración → Accesibilidad → Gestos → activado. La
barra se oculta en la pantalla de bloqueo, así que nunca estorba al desbloquear.

### Ajustes

Configuración → Accesibilidad → Gestos → **Configuración** (no tiene icono de app). Los cambios se
aplican al momento.

| Ajuste | Rango | Por defecto |
|---|---|---|
| Altura de la barra inferior | 10–40 dp | 18 dp |
| Deslizamiento mínimo que cuenta | 20–120 dp | 40 dp |
| Pausa antes de soltar para abrir las apps recientes | 50–600 ms | 100 ms |
| Tiempo para seguir volviendo atrás entre apps | 1–6 s | 3 s |
| Duración del deslizamiento al cambiar de app | 100–600 ms | 250 ms |

### Privacidad

- **Historial de apps:** Gestos guarda en la tablet los nombres de paquete de tus últimas 15 apps,
  excluidos de las copias en la nube.
- **Capturas:** salir de una app con un gesto captura la pantalla. Android ignora las animaciones
  personalizadas entre apps que no son del sistema, así que la captura simula el deslizamiento y
  se convierte en la imagen de la app en las recientes. Las imágenes solo están en memoria: nunca
  se guardan en disco ni se envían, y desaparecen al reiniciar.
- **Notificaciones:** solo una, cuando una actualización de Fire OS ha vuelto a activar el launcher
  de Alexa.
- **RAM:** las recientes muestran solo la memoria libre total. Android no deja que una app vea
  cuánta memoria usan las demás.
- **No lee nada, sin internet:** nunca lee el texto ni la estructura de otras apps
  (`canRetrieveWindowContent="false"`) y no tiene permiso de internet.

## Preguntas frecuentes

**¿Por qué no usar los gestos del propio launcher?**
En las tablets Alexa el sistema da la navegación por gestos y la pantalla de recientes al launcher
de Alexa. Un launcher de terceros no puede ocupar ese papel sin root, así que al desactivar el
launcher de Alexa te quedas sin navegación. Gestos cubre ese hueco.

**¿Es la pantalla de recientes de verdad?**
No. Esa necesita una app del sistema. Gestos muestra las apps que te vio abrir, de la más reciente
a la más antigua, con una imagen de cada una de la que saliste con un gesto y el icono para el
resto.

**¿Deslizar una tarjeta cierra la app?**
La quita de la lista y de los deslizamientos laterales. Desde Android 14 solo el sistema puede
detener otra app, así que la app sigue en memoria hasta que Android necesite el espacio. Para
cerrar de verdad una app colgada o pesada, mantén pulsada su tarjeta: se abre la información de
la app, con **Forzar detención**. La RAM libre sube la próxima vez que abras las recientes.

**¿Puede mostrar cuánta RAM usa cada app?**
No. Desde Android 10 una app solo ve su propio uso de memoria. Las recientes muestran la RAM libre
total; `adb shell dumpsys meminfo` desde un ordenador lista todas las apps.

**¿La barra estorba?**
Recoge los toques de los 18 dp de abajo, incluso en apps a pantalla completa. Hazla más fina en
los ajustes.

**La barra ha desaparecido tras una actualización.**
Vuelve a ejecutar `tools/install-gestures.sh`, o desactiva y activa Gestos en Configuración →
Accesibilidad.

**"Ajuste restringido" al activarla.**
Configuración → Aplicaciones → Gestos → ⋮ → Permitir ajustes restringidos. Pasa cuando el APK
viene de un navegador o un gestor de archivos en vez de adb.

**¿Una actualización de Fire OS lo deshace?**
Puede volver a activar el launcher de Alexa o el teclado de Amazon, o recuperar apps. Gestos
muestra una notificación con el comando cuando el launcher vuelve a estar activo (una app no
puede desactivarlo por sí misma). Repite los pasos. La copia de la primera vez sigue restaurando
el estado original.

## Compilar desde el código

Requisitos: JDK 17+ y el SDK de Android con **plataforma 36** y **build-tools 36.0.0**
(`sdkmanager "platforms;android-36" "build-tools;36.0.0"`). Sin Gradle.

```sh
./build.sh                          # pasa los tests, luego compila y firma gestos.apk
ANDROID_HOME=/ruta/al/sdk BUILD_TOOLS=36.0.1 ./build.sh
```

El APK se firma con tu clave de depuración (`~/.android/debug.keystore`, se crea si falta; usa
`KEYSTORE=` para otra). Las actualizaciones necesitan la misma clave, o desinstalar antes.

Los textos de la app están en `res/values/strings.xml` (inglés) y `res/values-es/strings.xml`
(español). Para otro idioma, copia ese archivo a `res/values-<código>/` y tradúcelo.

| Ruta | Qué es |
|---|---|
| `PROMPT.md` | El prompt para asistentes de código |
| `AGENTS.md` | Reglas para agentes de código que trabajen aquí |
| `src/app/gestos/` | La app Gestos: servicio, lógica de gestos, ajustes |
| `res/values*/strings.xml` | Los textos de la app, uno por idioma |
| `test/GesturesTest.java` | Tests que ejecuta `build.sh` antes de empaquetar |
| `tools/` | `backup.sh`, `restore.sh`, `install-gestures.sh` |
| `docs/fire-tablet-setup.md` | Toda la instalación a mano (en inglés) |

## Licencia

MIT, ver [LICENSE](LICENSE).
