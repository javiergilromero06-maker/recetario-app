# Recetario

App Android personal para guardar enlaces a recetas de Instagram, Facebook, TikTok, YouTube y webs. Guarda el enlace, nunca el vídeo.

- Se guarda desde el menú **Compartir** o pegando el enlace, y avisa si ya existe.
- Paneles con la imagen de cada vídeo, categorías, búsqueda y filtros.
- Ajuste de raciones y lista de la compra que suma las unidades compatibles.
- Copia de seguridad en JSON. Interfaz en español, con modo oscuro.

Hecha con Kotlin, Jetpack Compose y Room.

## Privacidad

Los datos están solo en el móvil: no hay registro, servidor ni credenciales de redes sociales. La app usa Internet únicamente para copiar la imagen de vista previa de cada enlace. Si la página no la entrega con una petición simple, la abre en segundo plano, sin iniciar sesión y sin descargar el vídeo. Se puede desactivar en **Ajustes > Imagen de cada vídeo**, y entonces la app no se conecta.

Requiere Android 8.0 o posterior.

## Generar el APK

### 1. Preparar el proyecto

1. Descomprime la carpeta en una ruta corta, sin tildes ni espacios y fuera de OneDrive. Por ejemplo, `C:\Recetario`.
2. Instala la última versión estable de Android Studio (<https://developer.android.com/studio>).
3. En Android Studio, elige **Open** y selecciona la carpeta `Recetario`.
4. Espera a que termine la sincronización. La primera vez descarga Gradle y las bibliotecas, y puede tardar bastante.
5. Si pide instalar el SDK de Android 37.1, acepta.

Si aparece un aviso de que la versión del plugin de Android no es compatible, actualiza Android Studio desde **Help > Check for Updates**.

### 2. Pasar las pruebas

En la pestaña **Terminal** de Android Studio:

```
.\gradlew.bat :dominio:test
```

En macOS o Linux, usa `sh gradlew :dominio:test`.

### 3. Crear la clave y el APK

1. Abre **Build > Generate Signed App Bundle or APK**, elige **APK** y pulsa **Next**.
2. En **Key store path**, pulsa **Create new**. Guárdala como `recetario.jks`, con alias `recetario`.
3. Elige la variante **release** y pulsa **Create**.
4. El APK queda en `app/release/app-release.apk`.

**Guarda una copia de `recetario.jks` y de su contraseña fuera del portátil.** Android solo acepta actualizaciones firmadas con la misma clave. Sin ella tendrías que desinstalar la app, y eso borra las recetas.

Alternativa sin menús: copia `keystore.properties.ejemplo` como `keystore.properties`, rellénalo y ejecuta `.\gradlew.bat :app:assembleRelease`. El APK queda en `app/build/outputs/apk/release/`.

### 4. Instalar en el móvil

1. Pasa el APK al móvil (cable, Drive o correo) y ábrelo.
2. Autoriza la instalación desde esa aplicación cuando Android lo pida.
3. En el menú Compartir de Instagram, mantén pulsado **Recetario** y elige **Fijar**, si tu móvil lo ofrece. Así aparece siempre al principio.

### 5. Actualizar

Sube `versionCode` en `app/build.gradle.kts`, genera el APK con la misma clave e instálalo encima. Las recetas se conservan. Antes de actualizar, exporta una copia desde **Ajustes**.

El botón **Run** de Android Studio instala una versión de pruebas aparte, con sus propios datos.

## Estructura

| Carpeta | Contenido |
|---|---|
| `dominio/` | Lógica sin Android: raciones, compra, filtros, enlaces y formato de la copia. Incluye las pruebas. |
| `app/.../datos/` | Tablas y consultas de Room, repositorio, copia de seguridad y tema. |
| `app/.../compartir/` | Ficha de guardado rápido que se abre desde el menú Compartir. |
| `app/.../ui/` | Pantallas: lista, detalle, editor, compra, categorías y ajustes. |

## Cambiar la base de datos

Si añades o cambias una columna, sube `version` en `BaseDatos.kt` y añade una migración. No actives la migración destructiva: borra todas las recetas.

## Limitaciones

- Los enlaces cortos de TikTok y Facebook suelen cambiar cada vez que se comparten. Un vídeo repetido puede no detectarse.
- La única copia de seguridad es la que exportes desde **Ajustes**. Los datos no se suben a Google Drive.

## Licencias

Iconos: Material Symbols, de Google, con licencia Apache 2.0.

## Licencias de terceros

- Letras Bricolage Grotesque y Hanken Grotesk: SIL Open Font License 1.1.
- Iconos Material Symbols, de Google: Apache License 2.0.

Los textos completos están en `licencias/`. Proyecto personal sin relación con Instagram, Facebook, TikTok ni YouTube.
