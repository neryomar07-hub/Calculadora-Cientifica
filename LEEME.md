# Calculadora CS-10 (Android)

Calculadora científica para tablet Android, optimizada para la Samsung Galaxy Tab S10 Ultra
(horizontal y vertical, tema claro/oscuro según el sistema, funciona sin internet).

## Abrir en Android Studio (casa o trabajo)

- **Primera vez en cada PC:** File → New → Project from Version Control, pega la URL del repositorio y elige una carpeta.
- **Cada vez que haya cambios:** Git → Pull (Ctrl+T) y después ▶ Run con la tablet conectada.

## Compilar el APK

Con Android Studio: abre el proyecto, espera a que sincronice Gradle y usa
**Build → Build App Bundle(s) / APK(s) → Build APK(s)**.

Desde la terminal (con el SDK de Android instalado y `ANDROID_HOME` definido):

```bash
./gradlew assembleRelease
```

El APK queda en `app/build/outputs/apk/release/app-release.apk`.

## Instalar en la tablet

1. Copia el APK a la tablet (cable USB, Google Drive o correo).
2. Ábrelo desde **Mis archivos**.
3. Si One UI lo pide, permite **Instalar apps desconocidas** para esa aplicación.

## Estructura

- `app/src/main/assets/index.html`: la calculadora (interfaz y motor de cálculo).
- `app/src/main/java/.../MainActivity.kt`: pantalla de la app que la muestra a pantalla completa.
