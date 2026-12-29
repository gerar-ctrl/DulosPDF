# Dulos PDF

Lector de PDF moderno, rápido, ligero y **100% offline** para Android (Kotlin + Jetpack Compose), inspirado en la fluidez de Adobe Acrobat Reader e impulsado por un **Modo Lectura / Reflujo** real con tamaño de fuente adaptable (`A-` / `A+` de 12sp a 36sp) y 9 tipografías integradas sin conexión.

> **Diseñado por Gerardo Velázquez 2026**

## Características principales

- **100% Offline-first y Local-first**: Sin permiso `INTERNET`, sin nube y sin telemetría.
- **Biblioteca Local (estilo Acrobat Reader)**:
  - Filtros rápidos: **Recientes**, **Todos los PDFs** (escaneo vía `MediaStore` + SAF) y **Favoritos**.
  - Buscador instantáneo por nombre de archivo.
  - Botón flotante **(+)** para abrir cualquier PDF desde el administrador de archivos del dispositivo.
  - Tarjetas limpias con miniatura de portada cacheada en disco, cantidad de páginas, tamaño y porcentaje de lectura guardado.
- **Vista de Lector Clásico (`PdfRenderer` nativo)**:
  - Desplazamiento vertical continuo o vista página por página.
  - Zoom con pellizco (pinch-to-zoom) y doble toque.
  - Barra inferior discreta con indicador `página / total`, salto directo a página, buscador de texto dentro del documento e índice/marcadores (TOC).
- **Función Estrella — Modo Lectura / Reflujo (`A+ Reflujo`)**:
  - Extracción offline de texto real con `pdfbox-android` reconstruyendo títulos, párrafos y viñetas sin scroll horizontal.
  - Controles **A- / A+** y deslizador de **12sp a 36sp**, interlineado, márgenes y alineación.
  - **9 tipografías offline integradas**: *Lora*, *Merriweather*, *Literata*, *Source Serif 4*, *Inter*, *Roboto*, *Atkinson Hyperlegible*, *OpenDyslexic* y *JetBrains Mono*.
  - Sincronización bidireccional de página entre Vista Clásica y Modo Lectura.
  - Respaldo automático para páginas escaneadas con **Zoom optimizado de lectura** y arquitectura lista para OCR offline (`OfflineOcrEngine`).
- **Temas, Productividad y Navegación**:
  - Temas **Claro** (predeterminado), **Sepia** y **Oscuro**.
  - Selector de brillo local independiente dentro del lector.
  - Guardado automático por documento en SQLite (página, modo, fuente, tamaño, tema, favoritos y marcadores).
  - Copiar texto seleccionado o compartir párrafo/página hacia otras apps (como Gemini o notas).
  - Botón superior derecho **"X"** con diálogo de confirmación (`"¿Deseas salir de Dulos PDF?"`) y soporte completo del botón físico/gesto **Atrás**.
  - `intent-filter` para `application/pdf` para establecer Dulos PDF como lector predeterminado.

## Compilación local y GitHub Actions

```bash
./gradlew testDebugUnitTest
./gradlew assembleRelease
```

El flujo de GitHub Actions en `.github/workflows/build-apk.yml` ejecuta las pruebas unitarias y genera automáticamente el artefacto instalable `DulosPDF.apk`.
