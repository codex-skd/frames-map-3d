# Changelog — Frames Map 3D (Forge)

## [0.0.0-beta.5] - 2027-01-02

### Fixed

- **El juego se cerraba al arrancar con el mod instalado.** `frames_map_3d.mixins.json` declaraba `compatibilityLevel: JAVA_25`, un nivel que no reconoce el Mixin 0.8.7 que trae Forge 66.0.11; ahora declara `JAVA_21`.
- **Recursos del mod sin cargar.** Faltaba `pack.mcmeta` y Forge descartaba el paquete de recursos, con las traducciones dentro.

### Changed

- **Compilación**: `compileJava` depende de `processResources`, para que el JAR no pueda salir sin clases.

## [0.0.0-beta.4] - 2026-12-06

### Changed

- **`logoFile` → `iconFile`** en los metadatos del mod (se quita el aviso al cargar).
- Descripción del proyecto con la cabecera nueva (única en las 12 líneas).

## [0.0.0-beta.3] - 2026-11-19

### Removed

- Eliminado `src/main/resources/templates/META-INF/neoforge.mods.toml`, resto de la rama NeoForge de la que se parte y que este loader no usa.
- **Sin cambios de comportamiento**. Versión **exenta de subida a CurseForge** (el JAR solo pierde un fichero de metadatos sin uso).

## [0.0.0-beta.2] - 2026-11-19

### Changed

- **Descripción del proyecto unificada**: `docs/curseforge/project_description.md` pasa a ser único e idéntico en las 12 ramas (Fabric, Forge y NeoForge × 1.21.1, 26.1.2, 26.2 y 26.3), con una tabla de requisitos por loader y versión.
- **Sin cambios en el mod**: solo documentación. Versión **exenta de subida a CurseForge** (no hay JAR nuevo que publicar).

## [0.0.0-beta.1] - 2026-11-18

### Added

- **Port a Forge 26.3** (rama `minecraft/26.3/forge-66.0.11/production`), portado desde la versión NeoForge 1.21.1. Mismo comportamiento y mismos 13 idiomas (en_us, es_es y 11 más). Compilado pero **sin probar en juego**.

## [0.0.0-beta.1] - 2026-11-18

### Added

- **Port a NeoForge 26.3** (rama `minecraft/26.3/neoforge-26.3.0.26-beta/production`), portado desde la versión NeoForge 1.21.1. Mismo comportamiento y mismos 13 idiomas (en_us, es_es y 11 más). Compilado pero **sin probar en juego**.

## [0.0.0-beta.1] - 2026-11-18

### Added

- **Port a NeoForge 26.1.2** (rama `minecraft/26.1.2/neoforge-26.1.2.78/production`), portado desde la versión NeoForge 1.21.1. Mismo comportamiento y mismos 13 idiomas (en_us, es_es y 11 más). Compilado pero **sin probar en juego**.

## [1.0.15] - 2026-11-18

### Added

- **Traducciones**: 11 idiomas nuevos (es_mx, pt_br, fr_fr, de_de, it_it, ru_ru, pl_pl, ja_jp, ko_kr, zh_cn, zh_tw) además de en_us y es_es, con las mismas 27 claves y el mismo orden.

## [1.0.14] - 2026-10-30

### Changed

- **Variables de CurseForge**: `docs/curseforge/project_vars.md` pasa a `docs/curseforge/project.env` (formato env: `PROJECT_ID`, `GAME_VERSIONS`, `RELEASE_TYPE`, `RELATIONS`). La documentación genérica se centraliza en `codex-docs/reference/CURSEFORGE.md` y los scripts de subida y consulta leen el nuevo fichero.
- **Sin cambios en el mod**: solo documentación y tooling. Versión **exenta de subida a CurseForge** (no hay JAR nuevo que publicar); se versiona por ser un cambio de proceso importante.

## [1.0.13] - 2026-10-29

### Changed

- **Tokens de CurseForge**: el token de subida y la clave Core ya no se guardan en `docs/curseforge/project_vars.md`; se leen de las variables de entorno de usuario `API_MOD_UPLOAD_CURSEFORGE` y `API_MOD_GET_CURSEFORGE`. Los scripts de subida y consulta se han adaptado y la documentación se ha actualizado.
- **Sin cambios en el mod**: solo documentación y tooling. Versión **exenta de subida a CurseForge** (no hay JAR nuevo que publicar); se versiona por ser un cambio de proceso importante.

## [1.0.12] - 2026-10-13

### Changed

- NeoForge bumped 21.1.249 → 21.1.259. New branch `minecraft/1.21.1/neoforge-21.1.259/production`.
  No gameplay changes.

## [1.0.11] - 2026-10-02

### Fix

- **Los mapas 3D ya no se dibujan fuera de su marco (roto desde 1.0.10)**. La caché GPU hornea la geometría
  sin transformar y la dibuja pasando la pose del marco como model-view, pero esa pose solo lleva la posición
  y rotación *relativas a la cámara*: la orientación de cámara vive en la pila de model-view de `RenderSystem`
  (la frustum matrix que `LevelRenderer` empuja antes de renderizar entidades), no en el `PoseStack` de la
  entidad. El resultado era `P · (T_cam-relativa · R_marco) · v`, sin la rotación de cámara, así que el mapa se
  dibujaba alineado a los ejes del mundo en vez de al marco y se deslizaba por la pantalla al mover o girar la
  cámara. Ahora el dibujo compone la matriz completa `RenderSystem.getModelViewMatrix() · poseStack.last().pose()`,
  que es lo mismo que hace vanilla de forma implícita (hornea la pose en los vértices y reutiliza la matriz de
  `RenderSystem`).

### Notes

- Solo afecta a la ruta de render del cliente; la captura server-side y el formato de red no cambian.
- Compensación: un `Matrix4f` por mapa y frame, despreciable frente a la geometría que ya no se reconstruye.
- **CI**: `PUBLIC_OPTIONAL` vuelve a `"LICENSE NOTICE libs/"` en `.gitlab-ci.yml`, deshaciendo el commit `ci: publish optional public wiki paths`. La allowlist anterior añadía `wiki/ mkdocs.yml .github/`, que podía publicar la wiki privada y los workflows del repositorio en el snapshot público. La wiki no la construye la CI: vive en los repos `.wiki.git` de GitLab y GitHub.

## [1.0.10] - 2026-09-22

### Perf

- **Caché GPU persistente para la geometría de los mapas 3D.** Antes, cada mapa 3D visible
  reconstruía todos sus vértices por CPU en cada frame renderizado, aunque la geometría
  normalmente es idéntica de un frame a otro. Ahora se hornea una vez por combinación de
  nivel de detalle/Start&nbsp;Y (y además por bordes de agua ocultos, en el caso del agua)
  en un `VertexBuffer` persistente en GPU, y cada frame solo hace un `bind()+draw()` barato
  en vez de recorrer todos los quads. Menor coste de CPU con paredes de mapas grandes.
- La iluminación horneada en el buffer se refresca con un margen de 250&nbsp;ms cuando
  cambia (antes se recalculaba implícitamente cada frame al reconstruir todo).

### Notes

- No usa shaders propios: reutiliza el mismo `RenderType`/shader que ya usaba el mod,
  compatible con cualquier shaderpack instalado en el modpack.
- Sin cambios de comportamiento visual esperados salvo el pequeño margen de 250ms al
  actualizar la iluminación de un mapa recién iluminado/oscurecido.

## [1.0.9] - 2026-09-21

### Perf

- **Reducido el coste por frame de renderizar muchos mapas 3D a la vez** (pared de mapas). El cálculo
  de qué bordes de agua ocultar (`hiddenWaterEdges`) hacía, en cada frame renderizado de cada mapa
  visible, 4 comprobaciones de bloque sólido más una consulta de entidades en el área — ahora se
  cachea por marco con un refresco cada 250&nbsp;ms, y se recalcula al instante si cambian la
  orientación, la rotación o el Start&nbsp;Y del propio marco.
- **Las caras opacas del mesh 3D ya no pasan por el pase de transparencias.** El `RenderType` usado
  para la geometría sólida forzaba blending translúcido en la GPU aunque esas caras siempre son
  opacas por construcción (solo el agua necesita transparencia, y sigue teniéndola). Menos coste de
  fill-rate/blending por cada mapa renderizado.

### Notes

- Sin cambios de comportamiento visual esperados; solo timing de recálculo y coste de GPU.

## [1.0.8] - 2026-09-20

### Fix

- **Clientes sin el mod eran expulsados al haber un mapa enmarcado cerca**: los ajustes del frame
  (3D on/off, Start Y y placement nonce) se guardaban en el `SynchedEntityData` del item frame.
  Vanilla difunde los datos de entidad a **todos** los clientes que trackean el marco, así que un
  cliente sin el mod solo conocía los slots vanilla y petaba con `ArrayIndexOutOfBoundsException`
  en cuanto trackeaba un marco con mapa (p. ej. un mapa en el spawn); el servidor echaba la conexión.
  Reportado por el usuario en su servidor 1.21.1 real.
- **Los ajustes ahora viajan en el propio mapa**: se almacenan en el componente
  `minecraft:custom_data` del mapa enmarcado en vez de en datos de entidad sincronizados. Así se
  reutiliza la sincronización de item que vanilla ya hace (y que un cliente sin el mod ignora sin
  problema), de modo que nunca se le manda nada extra. Es la promesa "client-optional" que ya
  documentaban el README y la descripción de CurseForge desde 1.0.7, ahora cumplida de verdad.

### Notes

- Dos marcos con copias del mismo mapa comparten ajustes, al vivir estos en el item.
- Los mapas enmarcados existentes se reinicializan con los valores por defecto (3D on, Start Y 48)
  la próxima vez que cargan.

## [1.0.7] - 2026-09-20

### Feature

- **El mod ahora es opcional en el cliente**: los canales de red se registran con `optional()`, así
  un cliente **sin** el mod puede entrar a un servidor que sí lo tiene sin errores de conexión — para
  él el relieve 3D simplemente no aparece y ve el mapa vanilla plano. Antes el canal era obligatorio
  y NeoForge rechazaba la conexión. Todos los envíos (cliente→servidor y servidor→cliente) se blindan
  con `hasChannel(...)` para no lanzar excepción cuando el otro lado no tiene el canal.
- **El clic derecho ya no se "traga" para clientes sin el mod**: si el cliente no tiene el canal, el
  handler de interacción no cancela el evento, así que la rotación vanilla del marco sigue
  funcionando. También cubre el caso simétrico (cliente con el mod → servidor sin el mod).

## [1.0.6] - 2026-09-20

### Fix

- **La tecla configurable no abría los ajustes del mapa**: al colocar un mapa en un marco, el
  `placementNonce` quedaba en `0` porque `ItemFrameMixin` leía el item *viejo* del marco
  (`frame.getItem()`) en vez del nuevo (`stack`) dentro de `setItem(...)`. Con el nonce en `0`,
  `maps3d$isConfigurable()` devolvía `false` y la tecla (sin asignar por defecto; p. ej. la "B")
  nunca enviaba la petición de abrir ajustes — lo mismo afectaba al clic derecho. Fix: usar
  `frame.getFramedMapId(normalized)` (el item nuevo), igual que el mod original, para generar el
  nonce al colocar un mapa.

## [1.0.5] - 2026-09-20

### Fix

- **Atribución del autor original corregida en el JAR**: los créditos de `neoforge.mods.toml` y los
  archivos `NOTICE`/`LICENSE` empaquetados atribuían el mod original "3D Maps" a `larsphp`, cuando su
  autor real es `rainbowtwister7777` (`larsphp` solo lo redistribuyó en Modrinth). Corregido el nombre
  en credits, README, NOTICE, LICENSE y la descripción del proyecto. También se precisa que "3D Maps"
  es **All Rights Reserved** (no MIT) y que este port se publica bajo MIT. Re-publicado como 1.0.5 para que el JAR publicado lleve el crédito correcto.

## [1.0.4] - 2026-09-20

### Fix

- **Colores invertidos (rojo/azul) en el relieve 3D**: en Minecraft 1.21.1
  `MapColor.getColorFromPackedId(...)` devuelve el color en orden de bytes **ABGR** (el formato que
  espera `NativeImage`), pero `Map3DMesh.shade()` lo leía como **ARGB**, así que los canales rojo y
  azul quedaban intercambiados — el agua salía roja en vez de azul y el resto de colores aparecía
  alterado, sobre todo en las caras laterales e inferiores, donde `shade()` además escalaba los
  canales equivocados. Fix: `shade()` ahora decodifica ABGR y re-encoda ARGB antes de pasarlo a
  `VertexConsumer.setColor(...)` (que espera ARGB). También se elimina el log temporal de diagnóstico
  `logColorHistogram` que se añadió en 1.0.3 para acotar este bug.

## [1.0.3] - 2026-09-20

### Feature

- **Tecla configurable para abrir los ajustes del mapa** (sugerida por el usuario, dado que el 1.0.2
  no llegó a resolver del todo el conflicto con el clic derecho): nueva sección propia "Frames Map 3D"
  en Opciones → Controles, con una tecla ("Open framed map settings") sin asignar por defecto —
  mirando a un marco configurable y pulsándola, se abre la pantalla de ajustes sin pasar por el clic
  derecho en absoluto. Implementado como `RequestOpenFramedMapSettingsPayload` (cliente→servidor,
  reutiliza la misma validación que ya existía) + `OpenSettingsKeybind` (client-only, sigue el patrón
  `@EventBusSubscriber(Dist.CLIENT)` ya usado en otros mods de este workspace).

### Debug

- Log temporal de diagnóstico (`Map3DClientCache.logColorHistogram`) que vuelca un histograma de los
  colores capturados al recibir cada mapa, para acotar el reporte de "colores mal" en las paredes
  laterales del relieve 3D (top sale bien, sides no — no se ha encontrado la causa exacta tras una
  revisión exhaustiva del pipeline de color, se necesitan datos reales del próximo test).

## [1.0.2] - 2026-09-20

### Fix

- **Clic derecho en el marco rotaba el mapa en vez de abrir los ajustes**: solo escuchábamos
  `PlayerInteractEvent.EntityInteract`, pero NeoForge dispara **primero**
  `PlayerInteractEvent.EntityInteractSpecific` (con la posición exacta del impacto — el caso normal
  al hacer clic en un marco) y `EntityInteract` es solo el *fallback* si ese primero no reporta éxito
  (confirmado en el propio javadoc de NeoForge de ambos eventos). Como nunca cancelábamos el primero,
  la rotación vanilla de `ItemFrame#interact` seguía disparándose sin que nuestro handler llegara a
  intervenir. Fix: escuchar también `EntityInteractSpecific` y cancelarlo igual que `EntityInteract`.
  Esto también resuelve el falso positivo de "colores mal capturados en el relieve 3D" que se
  reportó al no poder abrir la pantalla de ajustes para subir el "Start Y" y evitar así mostrar capas
  subterráneas (p. ej. granito, de color rosado/rojizo) por debajo de la superficie.

## [1.0.1] - 2026-09-19

### Fix

- **Crash al arrancar en servidor dedicado**: `Map3DPayloads` (clase común, cargada en ambos lados)
  contenía los manejadores de los paquetes servidor→cliente (`OpenFramedMapSettingsPayload`,
  `Map3DDataPayload`), que usan clases de cliente (`Minecraft`, `FramedMapSettingsScreen`). Al
  ejecutarse `register()` en el servidor dedicado, la JVM intentaba resolver esas clases de cliente
  y el servidor petaba en el arranque (`RegisterPayloadHandlersEvent`, `RuntimeDistCleaner`:
  "Attempted to load class net/minecraft/client/gui/screens/Screen for invalid dist
  DEDICATED_SERVER"). Reportado por el usuario en un servidor dedicado Linux real (no la instancia
  local de pruebas). Fix: los manejadores reales se mueven a una clase de cliente separada
  (`ClientPayloadHandlers`) y el registro de los paquetes servidor→cliente se guarda tras un check
  `FMLEnvironment.dist.isClient()` — en el servidor se registra un handler vacío (solo necesario
  para la negociación de protocolo, nunca se invoca ahí). Verificado con `runServer` local: arranca
  a "Done" sin errores.

## [1.0.0] - 2026-09-19

Primer release estable. Betas 1-3 verificadas y arregladas jugando en la instancia (Develop)
Mystical Realms; el relieve 3D se confirma correcto desde todos los ángulos.

### Fix

- **Botón de ajustes con texto de más**: el botón de Options mostraba el icono del mapa *y* el texto
  "3D Maps Settings..." superpuesto/desbordado, porque `MapItemIconButton` llamaba al render por
  defecto de `Button` (que pinta el mensaje). El original evitaba esto pintando solo el sprite de
  fondo del botón, sin texto. Fix: se replica ese mismo comportamiento (sprite de fondo + icono, sin
  `renderString`), igual que el original.

## [0.0.0-beta.3] - 2026-09-19

### Fix

- **Caras internas visibles desde ciertos ángulos**: `Map3DRenderTypes` no replicaba el
  `withCull(false)` del `RenderPipeline` original al reconstruirlo con la API clásica de 1.21.1 —
  `CompositeState.builder()` activa el culling de caras (backface culling) por defecto si no se
  indica lo contrario, así que desde algunos ángulos se veía el interior del relieve en vez de la
  superficie (tierra/piedra/agua). Fix: `.setCullState(RenderStateShard.NO_CULL)` en los dos
  RenderType (mapa y agua), igual que el original.

## [0.0.0-beta.2] - 2026-09-19

### Fix

- **El renderizado 3D nunca se activaba**: `MapRendererMixin` solo llamaba a
  `Map3DClientCache.render(...)` (que es quien envía la petición de datos al servidor) si ya había
  una malla cacheada — candado circular imposible de romper (nunca pedía porque nunca tenía, nunca
  tenía porque nunca pedía). Confirmado con el log del usuario tras probarlo en la instancia
  (Develop) Mystical Realms: cero peticiones, cero mallas construidas. Fix: `render(...)` se llama
  siempre que el marco quiera 3D (dispara la petición/actualización), y el dibujo 2D vanilla solo se
  cancela cuando ya hay una malla lista para sustituirlo — así se ve el mapa 2D mientras se captura
  la primera vez, y pasa a 3D en cuanto está disponible.

## [0.0.0-beta.1] - 2026-09-18

### Feature (continuación)

- **Porting servidor/red/mixins comunes**: `Map3DSavedData`/`Map3DVolume` (almacenamiento del volumen
  3D), `Map3DServer` (captura y scheduling), `FramedMapServer` (interacción con el marco), los 6
  payloads de red (`RegisterPayloadHandlersEvent` + `PayloadRegistrar` de NeoForge) y los mixins
  comunes `ItemFrameMixin`/`MapItemMixin`. Delegado a OpenCode (`mimo-v2.5`), 2 rondas (port inicial +
  corrección de 18 errores de compilación por diferencias de API Fabric ~26.2 → NeoForge 1.21.1).
  Build y `runServer` verificados (arranca a "Done" sin errores de mixin).
- **Porting capa cliente (renderizado 3D + GUI)**: `Map3DMesh` (mesh builder, portado casi verbatim), `Map3DRenderTypes` (reconstruido con la API clásica `RenderType.create`/`CompositeState` de 1.21.1, la versión original usaba `RenderPipeline` que no existe aquí), `Map3DShaderCompat` (compat Iris simplificada), GUI de ajustes (`FramedMapSettingsScreen`, `Map3DSettingsScreen`, `MapItemIconButton`), `Map3DClientConfig`, `Map3DClientCache`. La arquitectura de renderizado original (extractRenderState/submit/SubmitNodeCollector/MapRenderState) no existe en 1.21.1 — sustituida por un puente estático simple (`Map3DRenderContext`) entre `ItemFrameRendererMixin` y `MapRendererMixin`. `MapRenderStateMixin`/`MapRenderStateExtension` del original no se portan (sin equivalente). Delegado a OpenCode (`mimo-v2.5`), 2 rondas (port + fix de 13 errores de compilación). Build y `runClient` verificados: los 3 mixins de cliente cargan sin error, sin crash. Queda 1 TODO menor (ordinal de un `@Redirect` en `OptionsScreenMixin`, aplicó bien en runtime pero pendiente de verificar visualmente in-game).
- Pendiente: verificar visualmente in-game (colocar un mapa 3D en un marco de objeto y comprobar el renderizado real), crear proyecto CurseForge, pegar logo/arte propio.

### Feature

- **Andamiaje inicial del proyecto**: fork/port de [3D Maps](https://www.curseforge.com/minecraft/mc-mods/d-maps)
  v0.8.2 (Fabric) por rainbowtwister7777, a NeoForge 21.1.249 / Minecraft 1.21.1.
- Estructura de build (`gradle.properties`, `build.gradle`, `settings.gradle`, wrapper), clases
  principales `FramesMap3D` / `FramesMap3DClient`, plantilla `neoforge.mods.toml` y stub de mixins.
- Licencia **MIT** (idéntica a la del original) + `NOTICE` con la atribución.

### Pendiente

- Portar la lógica real del mod (mixins, red, renderizado, GUI) desde las clases decompiladas de
  `3d-maps-0.8.2.jar`.
