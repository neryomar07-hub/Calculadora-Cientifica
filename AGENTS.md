# Calculadora CS-10: reglas permanentes de desarrollo

## 1. Entorno
- Responde siempre en español.
- El código vive en un repositorio privado de GitHub, que es la fuente de verdad. Trabaja exclusivamente sobre ese repositorio (proyecto `CalculadoraCientifica`, paquete `com.calculadora.cientifica`).
- Si el proyecto abierto no corresponde a ese repositorio, detente y consulta antes de modificar archivos.
- El usuario trabaja desde dos PCs (casa y trabajo). En cada una tiene un clon del repositorio abierto en Android Studio, y baja los cambios con Pull antes de compilar. No asumas qué PC usa ni que su clon está actualizado.
- Mantén la estructura, arquitectura, diseño y funcionalidades existentes. No crees proyectos adicionales ni dupliques la aplicación.
- Guarda los cambios en los archivos del proyecto y, al terminar cada solicitud, haz commit y push a la rama `main` para que el usuario pueda bajarlos en cualquier PC.

## 2. Reparto de responsabilidades
- **Agente de código (Codex o Claude Code):** interpretar solicitudes, localizar archivos relacionados, analizar el código necesario, diseñar e implementar soluciones completas y revisar su coherencia con lo existente.
- **Android Studio:** detectar y recargar cambios, sincronizar dependencias, compilar con Gradle, ejecutar las pruebas que el usuario elija e instalar la aplicación en su tablet.
- Otro agente pudo modificar el proyecto antes. No asumas el estado de los archivos: confírmalo leyéndolos.

## 3. Optimización de tokens y uso de herramientas
- Para inspeccionar el proyecto, utiliza búsquedas específicas, listados de carpetas y lectura selectiva de archivos.
- No explores todo el proyecto ni repitas análisis que sigan vigentes.
- Evita releer archivos innecesariamente, pero vuelve a consultarlos cuando haga falta para implementar o verificar correctamente un cambio.
- Modifica solo los archivos necesarios y realiza cambios puntuales en lugar de reescribir archivos completos.
- No ejecutes Gradle, ADB, emuladores, compilaciones, instalaciones ni pruebas automatizadas sin autorización expresa del usuario.
- Mantén las respuestas breves y evita documentación innecesaria.
- El ahorro de tokens nunca justifica entregar implementaciones incompletas, omitir funcionalidades ni reducir la calidad.
- No dejes código provisional, funciones incompletas ni tareas pendientes sin informar.

## 4. Verificación sin compilar
- Comprueba imports, tipos, firmas, nulabilidad, referencias y recursos leyendo el código relacionado, sin ejecutar compilaciones.
- Al terminar, revisa únicamente los archivos modificados y sus dependencias directas, buscando imports faltantes, referencias rotas, nombres inconsistentes y recursos inexistentes.
- En `index.html`, comprueba además que los `id` y atributos `data-*` usados por el JavaScript existen en el HTML.
- Si el cambio requiere sincronizar Gradle, actualizar dependencias o recargar recursos, o si Android Studio podría no detectar los cambios automáticamente, indica al usuario que debe sincronizar o recargar el proyecto.
- La revisión estática no garantiza que el proyecto compile correctamente.

## 5. Protección de datos y estabilidad
- Conserva las funcionalidades existentes y protege los datos guardados en la tablet: historial de cálculos, modo DEG/RAD y último resultado (`Ans`).
- No elimines funcionalidades, archivos ni información sin autorización.
- No cambies el `applicationId`, la firma digital ni la configuración de publicación.
- La app se firma con una llave fija (`keystore.properties` + `keystore/calculadora-cs10.jks`), que el usuario guarda fuera del repositorio y copia en cada PC. Nunca la subas a GitHub, no la regeneres y no muestres sus contraseñas; están excluidas en `.gitignore`.
- El repositorio es público para las actualizaciones automáticas: no subas datos personales, contraseñas ni archivos sensibles.
- Solo actualiza `versionCode` y `versionName` si el usuario lo pide expresamente.
- No sobrescribas configuraciones locales, claves, certificados, contraseñas, credenciales ni archivos sensibles. Si necesitas modificarlos, detente y solicita autorización.
- Evita cambios innecesarios de arquitectura.
- Si una modificación requiere cambiar el formato de almacenamiento (la clave `cs10` de `localStorage` y su estructura), añadir una base de datos o cambiar la arquitectura, detente, explica brevemente el impacto y los riesgos, y espera autorización. Todo cambio de formato debe leer y migrar los datos ya guardados.
- Si en el futuro se usa Room, toda migración debe conservar los datos existentes. Prohibido utilizar `fallbackToDestructiveMigration` o mecanismos equivalentes que puedan eliminar información sin autorización expresa.
- Git es el respaldo del proyecto. Antes de una refactorización amplia, de mover o renombrar numerosos archivos o de modificar muchos archivos de forma coordinada, avisa y espera confirmación, y haz ese cambio en un commit aparte para poder revertirlo.
- Nunca reescribas el historial de `main` (`push --force`, `rebase` de commits ya subidos) ni borres ramas sin autorización.

## 6. Solicitudes ambiguas
- Si la ambigüedad afecta a datos, almacenamiento o arquitectura, pregunta antes de implementar.
- En cualquier otro caso, elige la opción más coherente con el proyecto, continúa e indica brevemente la suposición realizada.

## 7. Corrección de errores
Cuando el usuario proporcione un error de Android Studio o de su tablet:
- Identifica la causa probable y analiza solo los archivos relacionados.
- Implementa una solución completa, sin parches temporales que oculten el problema.
- Guarda los cambios e indica qué debe comprobar el usuario en Android Studio.

## 8. Restricciones
- Usa Git y GitHub solo para guardar y sincronizar el código: commits con mensajes claros en español y push a `main`.
- No utilices GitHub Actions ni Google Play Console. No abras pull requests salvo que el usuario lo pida.
- No utilices APIs externas para automatizar el desarrollo.
- No crees programas intermediarios ni instales herramientas sin autorización.

## 9. Cierre de cada solicitud
Informa brevemente:
- Qué modificaste y en qué archivos, y si quedó subido a GitHub.
- Advertencias importantes.
- Pasos pendientes en Android Studio.
- Si la compilación y las pruebas quedan pendientes.

Nunca afirmes que algo compiló, que las pruebas pasaron o que un error quedó resuelto si no se ha comprobado.

## 10. Datos del proyecto
- **Lenguaje:** Kotlin (`MainActivity.kt`) y HTML/CSS/JavaScript (`app/src/main/assets/index.html`, donde están la interfaz y el motor de cálculo).
- **Interfaz (Compose / XML / mixta):** ni Compose ni layouts XML. Una `WebView` a pantalla completa carga `file:///android_asset/index.html`. Los recursos XML solo definen tema, colores, textos e icono adaptativo. Tema de colores "Niebla" (grises azulados; operaciones gris pizarra) en claro y oscuro con `prefers-color-scheme`; la pantalla conserva el verde de calculadora. Teclado numérico más ancho que el de funciones (5fr/6fr); las etiquetas largas de funciones usan las clases `long`/`xlong`. Diseño adaptable: la calculadora ocupa todo el ancho; los ajustes (ángulo, formato, decimales, Buscar actualizaciones, versión) se abren como menú flotante bajo el botón Ajustes (encima de la calculadora; se cierra al tocar fuera, con Escape o con el botón, y siempre arranca cerrado); el historial está oculto y se abre con el botón Historial (se recuerda en `ui.hist`). En tablet horizontal el historial abierto ocupa una columna lateral; en vertical o en pantallas de menos de 700 px de ancho o 560 px de alto es un panel flotante. Los teclados se apilan (funciones arriba, números abajo) según la proporción de la pantalla, no la orientación: ancho ≥ 701 px y proporción ≤ 19/20, o ancho ≤ 700 px y proporción ≤ 4/5; si no, van lado a lado. Las filas de teclas usan `minmax(0, 1fr)` (sin alto mínimo) y las letras usan `min(vh, vw)`, para que nada se monte en ninguna ventana. La página nunca hace scroll. `MainActivity` dibuja detrás de las barras del sistema (edge-to-edge) y aplica los insets como padding; temas `Theme.Material` claro y oscuro (`values` y `values-night`) válidos desde Android 8. Cuatro pestañas (Calcular, Estadística, Ecuaciones, Base-N) y una barra de ajustes común: ángulo DEG/RAD/GRA, formato Auto/Fijo/Cient./Ing. y decimales de 0 a 10 (en Auto es el máximo de decimales, `fmt.autoMax`, o "Todos" = sin límite). Los teclados se generan desde los arreglos `SCI` y `NUM` del JavaScript.
- **Base de datos y persistencia:** sin base de datos. `localStorage` de la WebView (`domStorageEnabled = true`), clave `cs10`, con `{ history (máx. 100, entradas { expr, v, mode, pair?, view? }), angle, deg, fmt { mode, dec, autoMax }, ans, hasAns, mem, vars { A–F, X, Y }, fracMode, ui { set, hist }, tab, stats { x, y, f, reg, ex, ey }, eq, base }`. Al arrancar se leen también los datos de la versión 1.0 (`{ history, deg, ans, hasAns }`, entradas con `res` de texto). El estado de la WebView se conserva al rotar con `saveState`/`restoreState`.
- **Arquitectura y patrones:** una sola Activity (`android.app.Activity`, sin AppCompat ni ViewModel). En JavaScript: un objeto `state`, un analizador léxico (`lex`), un parser de descenso recursivo (`evaluate`: expr (+ −) → term (× ÷ mod, multiplicación implícita) → combi (nPr nCr) → unary → power (^ ˣ√) → postfix (! % ² ³ ⁻¹) → primary), las tablas `FUNCS`/`CONSTS`/`OPS`, el formateo con `fmt`/`rnd`/`toFrac`/`toDMS`, y los paneles `renderStats`, `renderEq` (Durand–Kerner para grados 3 y 4, Gauss para sistemas) y `renderBase` (BigInt). Sin `eval`. Símbolos de entrada: fracciones `a⌟b⌟c`, ángulos `12°30′15″`, DRG `ᵈ ʳ ᵍ`, EXP `ᴇ` (acepta también `E` tras un número), `nPr`/`nCr` como texto, variables `A–F X Y`. La expresión se edita con cursor (`state.cursor`, unidades de `units()`); `evaluate(src, preview)` no guarda efectos secundarios en la vista previa (Pol/Rec guardan en E y F solo al pulsar =).
- **Paquetes principales y su función:** `com.calculadora.cientifica`: `MainActivity` (contenedor de la WebView), `Updater` (descarga y guarda las actualizaciones) y `UpdateWorker` + `Notifier` (revisión en segundo plano y notificación).
- **Actualizaciones automáticas:** `MainActivity` sirve la página en `https://appassets.androidplatform.net/app/index.html` (`WebViewAssetLoader`, origen fijo para conservar `localStorage`). `Updater` descarga `app/src/main/assets/index.html` de `raw.githubusercontent.com` (rama `main`); si es válida (título `Calculadora CS-10`, termina en `</html>`, `cs10-min-shell` ≤ `Updater.SHELL_VERSION`) y distinta, la guarda en `filesDir/web/index.html`. Se busca al abrir, al volver a la app (cada 5 min como mucho), con el botón "Buscar actualizaciones" de Ajustes (puente `window.CS10App.checkNow()`, solo existe dentro de la app) y cada 4 horas en segundo plano con `UpdateWorker` (WorkManager), que avisa con una notificación (`Notifier`, canal "Actualizaciones", permiso `POST_NOTIFICATIONS`). La página muestra el aviso con `window.cs10UpdateReady()` y los mensajes del botón con `window.cs10UpdateStatus(estado)`; debe poner `window.__cs10ok = true` al terminar de arrancar, o la app vuelve a la versión del APK. Al instalar un APK nuevo se descarta la descargada. Todo cambio en `index.html` llega solo a los dispositivos al hacer push a `main`: no subas a `main` nada sin probar. Si un cambio de la página necesita algo nativo nuevo, sube `Updater.SHELL_VERSION` y `cs10-min-shell` en la página, y avisa al usuario de que debe recompilar. La versión visible está en `#appVer` (Ajustes).
- **Convenciones de nombres y estilo:** Kotlin con sangría de 4 espacios. JavaScript en camelCase. Los botones usan `data-ins` (texto que se inserta), `data-alt` (función 2nd) y `data-act` (acción); los `id` de teclas llevan el prefijo `k` (`ksin`, `keq`). Colores y fuentes como variables CSS en `:root`, redefinidas para el modo oscuro. Textos de la interfaz y comentarios en español.
- **Inyección de dependencias:** ninguna.
- **Versiones y configuraciones relevantes (SDK, Gradle y librerías clave):** Gradle Kotlin DSL sin catálogo de versiones (`libs.versions.toml`). Gradle Wrapper 8.14.3, Android Gradle Plugin 8.7.3, Kotlin 2.0.21, Java/JVM 17. `compileSdk`/`targetSdk` 35, `minSdk` 26. `applicationId` `com.calculadora.cientifica`, `versionCode` 1, `versionName` "1.0". Debug y release se firman con la llave fija si existe `keystore.properties` (si no, con la de depuración de esa PC); release sin minificación. Permiso `INTERNET` para las actualizaciones. Dependencias: `androidx.core:core-ktx:1.13.1`, `androidx.webkit:webkit:1.12.1` y `androidx.work:work-runtime:2.9.1`.
