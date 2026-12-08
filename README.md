# Brisa IPTV — Android

Reproductor M3U con interfaz oscura, carga desde URL o archivo, búsqueda, categorías, favoritos persistentes y reproducción Media3/ExoPlayer.

## Compilar APK
1. Instala Android Studio (JDK 17 y Android SDK 35).
2. Abre esta carpeta como proyecto y espera a la sincronización de Gradle.
3. Menú **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
4. APK generado: `app/build/outputs/apk/debug/app-debug.apk`.
5. Copia el APK al teléfono e instálalo (permite instalación desde esa fuente si Android lo solicita).

El proyecto no incluye Gradle Wrapper binario. Android Studio puede sincronizarlo con su Gradle instalado; si es necesario, instala Gradle 8.9 y ejecuta `gradle wrapper --gradle-version 8.9`.

Nota: solo se admiten listas M3U con URLs de canal HTTP(S). Los streams con DRM o formatos no soportados por Media3 pueden no reproducirse. Utiliza únicamente listas y emisiones para las que tengas autorización.

## Compilar en la nube con GitHub Actions (sin Android Studio)
Sube el contenido de esta carpeta a un repositorio GitHub. En la pestaña **Actions**, abre **Compilar APK Android** y pulsa **Run workflow**. Cuando termine, descarga el artefacto **BrisaIPTV-APK**; dentro está `app-debug.apk`, instalable en Android. También se compila automáticamente al subir cambios a `main` o `master`.
