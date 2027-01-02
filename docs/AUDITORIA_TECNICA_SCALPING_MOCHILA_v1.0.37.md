# AUDITORIA TECNICA INTEGRAL Y DOCUMENTACION DE ARQUITECTURA
## Suite Scalping Mochila · Version 1.0.37 (versionCode 37)

**Proposito del documento:** Radiografia tecnica 100% factual del estado real del codigo fuente de **Scalping Mochila**, diseñada para revision independiente por terceros (ChatGPT / auditoria de ingenieria) y formulacion de mejoras priorizadas.

**Principios de transparencia aplicados:**
- Inventario estrictamente verificado sobre el codigo real del repositorio (no se inventan modulos ausentes ni capacidades no implementadas).
- Orden de secciones alineado al menu **Mas** real de la APK (`MasScreen.kt`) y a la barra inferior principal (`ScalpingApp.kt`).
- Separacion explicita entre lo verificado en compilacion/pruebas JVM y lo pendiente o no verificado en dispositivo/produccion (Regla de Gobernanza R-12).
- **Seguridad y privacidad:** Este documento excluye deliberadamente credenciales, contraseñas, llaves API, tokens, correos privados y secretos de configuracion.

---

## 1. IDENTIFICACION Y ARQUITECTURA

### 1.1 Identidad del aplicativo y versiones
| Campo | Valor verificado en codigo |
|---|---|
| Nombre comercial / App Name | **Scalping Mochila** (`app_name` en `strings.xml`, `rootProject.name` en `settings.gradle.kts`, `metadata.json`) |
| `applicationId` | `com.aistudio.applet.zlivyx` |
| `namespace` | `com.example` |
| Version actual (fallback local) | `versionName = "1.0.37"` · `versionCode = 37` (`app/build.gradle.kts`) |
| Compilacion CI/CD | GitHub Actions genera `v1.0.${github.run_number}` y `app-debug.apk` directa en Releases |
| SDK Android | `compileSdk` / `targetSdk` 37 (Android SDK 37.0) · `minSdk` 24+ |
| Lenguaje y UI | 100% Kotlin + Jetpack Compose + Material Design 3 (`enableEdgeToEdge()`) |
| Stack de dependencias clave | AGP `9.1.1`, Kotlin `2.4.21`, KSP `2.3.14`, Compose BOM `2026.06.01`, Room `2.7.0`, Firebase BOM `35.1.0`, OkHttp `4.10.0`, Retrofit `2.12.0`, Coil `2.7.0`, Credentials `1.5.0`, Robolectric `4.16.1` |
| Tamaño del codigo fuente | **125 archivos `.kt`** en `app/src/main/java` + **5 suites de prueba** con **93 tests `@Test`** en `app/src/test/java` |

### 1.2 Arquitectura general (MVVM + Repository + Motores de Dominio)
La aplicacion adopta una arquitectura **MVVM reactiva sin Hilt** (inyeccion manual / singleton ligero desde `ScalpingViewModel` y `ScalpingDatabase.getInstance(context)`):

```
[ UI Jetpack Compose (ui/screens, ui/components, ui/auth, ui/theme) ]
          |  collectAsStateWithLifecycle() / Eventos de usuario
          v
[ ScalpingViewModel (ui/ScalpingViewModel.kt) ]
          |  Corrutinas (viewModelScope + Dispatchers.IO / Default)
          +---> [ Motores de Dominio Puros (domain/*.kt) ]
          |       Estrategias, Indicadores, Scoring, Riesgo, Volatilidad,
          |       Efectividad, Horarios, Observador 9 dias, Carteras, PDF
          |
          +---> [ Repositorio Local y Persistencia (data/local, data/*.kt) ]
          |       Room SQLite (9 tablas) + SharedPreferences cifrados/locales
          |
          +---> [ Clientes de Red y Servicios Externos (data/network, data/firebase) ]
          |       Coinbase, Kraken, Yahoo Finance, Frankfurter/BCE,
          |       Google News RSS, GitHub Releases, Firebase Auth/Firestore/AI Logic
          |
          +---> [ Procesos en Segundo Plano y SO (com.example.*) ]
                  ScalpingForegroundService (dataSync), LocalNotifier,
                  AppUpdateChecker, ApkAutoUpdater (FileProvider)
```

### 1.3 Estructura real de paquetes y carpetas
- `app/src/main/java/com/example/` — Punto de entrada y servicios Android: `MainActivity.kt`, `ScalpingForegroundService.kt`, `LocalNotifier.kt`, `AppUpdateChecker.kt`, `ApkAutoUpdater.kt`, `AppLocaleManager.kt`.
- `app/src/main/java/com/example/data/` — Modelos de dominio, semilla de activos (`BasketSeed.kt`), gobernanza (`AppGovernanceRegistry.kt`), tiendas locales (`FinancialControlStore.kt`, `UserAccountStore.kt`, `AiAccountSecurityStore.kt`, `AppLanguageStore.kt`).
- `app/src/main/java/com/example/data/firebase/` — Integracion cloud: autenticacion real (`FirebaseAuthRepository.kt`), sincronizacion por usuario (`FirestoreSyncRepository.kt`), cliente Gemini/AI Logic (`FirebaseAiClient.kt` / consultor multimodal).
- `app/src/main/java/com/example/data/local/` — Room SQLite: `ScalpingDatabase.kt` (v2 con `MIGRATION_1_2`), `ScalpingDao.kt`, `ScalpingEntities.kt`, `ScalpingRepository.kt`.
- `app/src/main/java/com/example/data/network/` — Feeds de mercado y noticias: `MarketFeedClient.kt`, `MacroEventEngine.kt`, `InvestmentMarketClient.kt`, cliente de noticias/resumenes.
- `app/src/main/java/com/example/domain/` — Motores puros testeables en JVM: `TechnicalIndicatorsEngine.kt`, `UnifiedStrategyCatalog.kt`, `StrategyCatalog.kt`, `InternetStrategiesEngine.kt`, `SixEnginesLab.kt`, `CompositeSignalScorer.kt`, `RiskGate.kt`, `HorizonVerifier.kt`, `EffectivenessVerifierEngine.kt`, `SignalLifecycleEvaluator.kt`, `IntradayTrendAnalyzer.kt`, `VolatilityAnalyzer.kt`, `InvestmentPortfolioEngine.kt`, `ScientificProjectionEngine.kt`, `ContentHygieneEngine.kt`, `NineDayObserverEngine.kt`, entre otros.
- `app/src/main/java/com/example/ui/` — Contenedor principal (`ScalpingApp.kt`), `ScalpingViewModel.kt`, exportadores PDF (`ManualPdfExporter.kt`, generador de informe ejecutivo financiero).
- `app/src/main/java/com/example/ui/auth/` — Acceso, registro, verificacion de correo y selector de plan (`WelcomeAuthScreen.kt`).
- `app/src/main/java/com/example/ui/components/` — Graficas interactivas de velas/curvas, `ProAccessGate.kt`, tarjetas de estado y badges.
- `app/src/main/java/com/example/ui/screens/` — Pantallas funcionales (ver inventario completo en Capitulo 2).
- `app/src/main/java/com/example/ui/theme/` — Esquema Material 3, tipografia y paleta corporativa Navy / Gold / Cerulean / Esmeralda.
- `app/src/main/assets/` — Activos empaquetados, incluyendo `auditoria_tecnica_scalping_mochila.pdf`.
- `docs/` — Documentacion tecnica y auditoria en Markdown y PDF dentro del repositorio.
- `.github/workflows/build-apk.yml` — Flujo automatizado de compilacion, pruebas JVM y publicacion de Release APK.

### 1.4 Compilacion de APK y relacion verificable con Git/GitHub
- **Repositorio de referencia en codigo:** `sirlegoles-sys/Scalping-Mochila` (referenciado en `AppUpdateChecker.kt` para consultar `https://api.github.com/repos/sirlegoles-sys/Scalping-Mochila/releases/latest`).
- **Workflow verificable (`.github/workflows/build-apk.yml`):**
  1. Se dispara en `push` / `pull_request` sobre `main`/`master` o manualmente (`workflow_dispatch`).
  2. Usa Java 21 (Temurin) y Android SDK 37 (`platforms;android-37.0`).
  3. Restaura un `debug.keystore` persistente (desde `debug.keystore.base64` o Draft Release privado `ci-debug-key`) para garantizar **la misma firma criptografica** en todas las versiones, permitiendo instalar actualizaciones encima sin perder datos SQLite.
  4. Inyecta `app/google-services.json` desde GitHub Secrets (`GOOGLE_SERVICES_JSON_BASE64` o `GOOGLE_SERVICES_JSON`) en tiempo de compilacion sin exponerlo en historial publico si no se desea.
  5. Ejecuta `./gradlew :app:assembleDebug --no-daemon --stacktrace` y luego pruebas unitarias JVM (`ParityFixturesTest` y `PillarEnginesTest`).
  6. Publica `app-debug.apk` como artifact (30 dias) y como GitHub Release directa con tag `v1.0.<run_number>` y `make_latest: true`.
- **Nota de entorno local:** El contenedor de compilacion en la nube no mantiene directorio `.git` local; la sincronizacion hacia GitHub se realiza mediante el panel GitHub de AI Studio.

---

## 2. INVENTARIO COMPLETO DE SECCIONES DE LA APLICACION

La navegacion se organiza mediante un estado tipado en `ScalpingViewModel` (`AppScreen`) con manejo explicito de boton atras (`BackHandler`) y una barra de navegacion inferior de 5 accesos permanentes: **Radar**, **Avisos**, **Volatilidad**, **Inversion** y **Mas**.

### 2.1 Pantallas previas y transversales (Fuera de la barra inferior)
1. **Bienvenida, Autenticacion y Selector de Plan (`WelcomeAuthScreen.kt`)**
   - **Ubicacion:** Pantalla inicial cuando no hay sesion activa o al cambiar cuenta.
   - **Objetivo:** Acceso mediante Google Sign-In (`CredentialManager`) o Correo/Contraseña con verificacion real de email en Firebase Auth; incluye aviso legal educativo obligatorio y seleccion inicial de **Plan Gratis vs Plan Pro**.
   - **Dependencias:** `FirebaseAuthRepository`, `UserAccountStore`, `ProAccessGate`.
   - **Estado:** Funcional (requiere `google-services.json` valido y proveedores habilitados en Firebase Console).
   - **Mejora conocida:** La compra real de Plan Pro aun no esta conectada a Google Play Billing (se gestiona como estado local/plan de cuenta).

2. **Compuerta de Actualizacion Obligatoria (`MandatoryUpdateGateScreen.kt`)**
   - **Ubicacion:** Pantalla modal bloqueante cuando una version minima remota lo exige.
   - **Objetivo:** Impedir operacion con versiones obsoletas y permitir descarga directa de la APK desde GitHub Releases.
   - **Dependencias:** `AppUpdateChecker`, `ApkAutoUpdater`.
   - **Estado:** Funcional.

3. **Ficha de Señal / Analisis de Activo (`FichaScreen.kt` y `AssetDetailScreen.kt`)**
   - **Ubicacion:** Accesibles al tocar cualquier instrumento o tarjeta de aviso desde Radar, Avisos, Volatilidad o Mercados.
   - **Objetivo:** Mostrar grafico de velas M5/intradia con niveles de entrada, invalidacion, objetivo y proyeccion cientifica de 30 minutos y cierre de dia, resumen de indicadores y consulta IA opcional.
   - **Dependencias:** `TechnicalIndicatorsEngine`, `ScientificProjectionEngine`, `RiskGate`, `HorizonVerifier`, `FirebaseAiClient`.
   - **Estado:** Funcional.

### 2.2 Barra Inferior Principal (5 Destinos Permanentes)

#### A. Radar (`InicioScreen.kt` — Destino 1)
- **Objetivo:** Tablero ejecutivo de arranque con estado del motor, resumen de mercado, avisos destacados, bloque unificado de noticias/tendencias y acceso directo al estado de actualizacion.
- **Informacion que presenta:**
  - **Banner unico de actualizacion in-place (nuevo en v1.0.37):** Cuando existe una version superior en GitHub Releases, muestra una unica tarjeta superior `"Nueva actualizacion disponible"` que, al tocarse, se transforma en su mismo lugar en barra de progreso lineal (`0%..100%`) e inicia la instalacion Android sin duplicar barras inferiores.
  - Estado del servicio de vigilancia en segundo plano y resumen rapido de alertas viables vs seguimiento.
  - Modulo integrado de **Noticias y Tendencias del Dia** sincronizado con la seccion de Noticias.
  - Acceso rapido a señales destacadas y estado de cestas.
- **Fuentes:** Room local (`SignalFolioEntity`, `MarketBarEntity`), `MarketFeedClient`, `MacroEventEngine`, `AppUpdateChecker`.
- **Estado:** Funcional.
- **Mejora reciente:** Se elimino la banda publicitaria de vista previa de desarrollador y la tarjeta duplicada de descarga inferior.

#### B. Avisos (`AvisosScreen.kt` — Destino 2)
- **Objetivo:** Bandeja estructurada de señales activas y recientes con filtros por veredicto, mercado y temporalidad.
- **Informacion que presenta:** Tarjetas ordenadas por prioridad y vigencia (`SignalLifecycleEvaluator`), diferenciando señales **Rapidas (30m)** vs **Swing / Largo Plazo (12h-16h)**, direccion (`ALZA`/`BAJA`), puntaje compuesto, motivo tecnico en español claro, precio de referencia e invalidacion.
- **Fuentes y motores:** `UnifiedStrategyCatalog`, `CompositeSignalScorer`, `RiskGate`, `SignalLifecycleEvaluator`, tabla `signal_folios`.
- **Estado:** Funcional.
- **Mejora conocida:** La verificacion de spread en tiempo real para CFDs sigue dependiendo de datos indicativos o captura manual porque no existe API directa del bróker CFD.

#### C. Volatilidad (`VolatilidadScreen.kt` — Destino 3)
- **Objetivo:** Medir donde se concentra la energia y el movimiento explosivo del dia, separado de la tendencia direccional sostenida.
- **Informacion que presenta:**
  - Aviso explicativo claro sobre la diferencia entre **Volatilidad** (velocidad/amplitud del sacudon, ideal para scalping rapido) y **Tendencia** (direccion sostenida a lo largo de la sesion).
  - Ranking **Top 5 por clase de activo** (Cripto, Forex, Acciones/ETFs, Colombia), clasificacion de patrones (compresion, expansion, choque macro, reversion) y deteccion de **Efecto Arrastre** por grupo correlacionado.
- **Motores:** `VolatilityAnalyzer`, `IntradayTrendAnalyzer`, `EfectoArrastreEngine`, `MarketFeedClient`.
- **Estado:** Funcional.

#### D. Inversion (`InvestmentPlansScreen.kt` — Destino 4 · Tambien en menu Mas)
- **Objetivo:** Centro unificado **Inversion y Finanzas** en 3 pestañas integradas para planificacion de capital, simulacion/registro de entradas y reportes ejecutivos.
- **Pestañas y funciones reales:**
  1. **Pestaña 1 — Planes:** Creacion de planes multi-sector / por paises / con tickers personalizados del usuario, simulador "Punto Cero", tarjeta **`AddExistingRealPlanCard`** para incorporar planes reales ya existentes en bróker, y seccion dedicada **"Planes creados"** con edicion y seguimiento.
  2. **Pestaña 2 — Entradas (Simulador estilo XTB):** Registro **Manual** (instrumento Acciones/Cripto/Forex, direccion, volumen/lote, precio de entrada, spread, **`% Ajuste por bróker`**, Stop Loss, Take Profit, margen/apalancamiento y resultado real o virtual) y registro **Automatico por Foto con IA** (selector cero-permisos `PickVisualMedia` + analisis multimodal con Firebase AI Logic para autocompletar los campos de la entrada o su cierre).
  3. **Pestaña 3 — Informes:** Comparativa **Cuenta Real vs Cuenta Virtual**, curva interactiva de capital (Equity Curve), ranking de rentabilidad por activo, importacion de extractos de bróker mediante foto/IA y exportacion de **Informe Ejecutivo PDF**.
- **Almacenamiento y motores:** `InvestmentPortfolioEngine`, `InvestmentMarketClient`, `FinancialControlStore`, `FirebaseAiClient`, Room (`journal_entries`), exportador PDF financiero.
- **Estado:** Funcional (sujeto a limites de Plan Gratis vs Pro mediante `ProAccessGate`).

#### E. Mas (`MasScreen.kt` — Destino 5)
A continuacion se documentan las **10 secciones exactas del menu Mas en su orden real en pantalla**:

---

### 2.3 Inventario Exacto del Menu "Mas" (En su Orden Real 1 a 10)

#### 1. Noticias y Tendencias (`NoticiasTendenciasScreen.kt` + `TendenciasScreen.kt`)
- **Ubicacion:** Menu `Mas` -> Item #1 (tambien vista resumida en `Radar`).
- **Objetivo:** Centralizar titulares financieros verificados, filtros de higiene anti-ruido, impacto en tasas de interes/macro y resumenes diarios generados por el motor.
- **Informacion presentada:** Noticias frescas (<= 7 dias), clasificacion por region/sector (EE.UU., Europa, LatAm/Colombia, Cripto, Macro), proyeccion semanal de impacto y tarjetas de resumen diario.
- **Fuentes y motores:** `MacroEventEngine` (Google News RSS), `ContentHygieneEngine` (elimina titulares viejos, duplicados y ruido), `MarketNewsTrendEngine`.
- **Politica legal de enlaces (actualizada en v1.0.37):**
  - Si la tarjeta proviene de un articulo de prensa con URL verificada del medio original (`verifiedArticleUrl`), muestra el boton **"Leer articulo original en <Fuente>"** con atribucion legal explicita.
  - Si la tarjeta es una **sintesis interna del dia** construida por la aplicacion, **NO muestra enlace externo ni redireccion a busquedas rotas de Google News**; presenta un aviso transparente de sintesis interna.
- **Estado:** Funcional.

#### 2. Formacion y Diccionario (`FormacionScreen.kt`)
- **Ubicacion:** Menu `Mas` -> Item #2.
- **Objetivo:** Academia integrada en español sencillo (no corporativo) para usuarios no financieros.
- **Informacion presentada:** Explicacion paso a paso de todas las estrategias, guia de los 13 indicadores tecnicos, diccionario de 40+ terminos de trading/scalping y capsulas educativas vinculadas a noticias en vivo.
- **Motores:** `FormationCatalog`, `FormationAcademyEngine`, `PlainSpanishGuides`.
- **Estado:** Funcional.

#### 3. Comparador de graficas en vivo (`ComparatorScreen.kt`) — *Modulo Pro*
- **Ubicacion:** Menu `Mas` -> Item #3.
- **Objetivo:** Comparar simultaneamente 2 o mas activos normalizados en porcentaje desde apertura para detectar lideres, rezagados y divergencias.
- **Informacion presentada:** Curvas comparativas superpuestas, declaracion explicita de direccion (`ALZA`/`BAJA`), brecha relativa y reporte de arrastre.
- **Motores:** `ComparatorEngine`, `MarketFeedClient`, protegido por `ProAccessGate`.
- **Estado:** Funcional (requiere Plan Pro).

#### 4. Resultados y Efectividad (`EffectivenessScreen.kt`) — *Modulo Pro*
- **Ubicacion:** Menu `Mas` -> Item #4.
- **Objetivo:** Auditar objetivamente si las señales emitidas cumplieron su objetivo o fallaron en el mercado real, sin maquillar estadisticas.
- **Informacion presentada:**
  - Tablero dual: **Rapidas (30m)** (`Ganada Rapida`, `Perdida Rapida`, `En curso 30m`) y **Largo Plazo / Seguimiento Swing (16h)** (`Ganada Largo`, `Perdida Largo`, `Seguimiento 16h`), incluyendo transicion automatica de rapida invalidada a seguimiento 16h con calculo estimado de swap nocturno.
  - Desglose por categoria, por activo y por estrategia individual.
  - Semaforo cientifico de `HorizonVerifier`: las velas ambiguas (que tocan TP y SL en la misma barra M5) se marcan `BLANCO` (indeterminado), nunca se inventa acierto ni se cuentan como 0%.
- **Motores:** `EffectivenessVerifierEngine`, `HorizonVerifier`, protegido por `ProAccessGate`.
- **Estado:** Funcional (requiere Plan Pro).

#### 5. Inversion y Finanzas (`InvestmentPlansScreen.kt`)
- **Ubicacion:** Menu `Mas` -> Item #5 (acceso espejo del destino 4 de la barra inferior).
- **Objetivo y funcionamiento:** Descrito en detalle en seccion 2.2.D (3 pestañas: `Planes`, `Entradas` simulador XTB manual/IA, `Informes` con PDF ejecutivo).
- **Estado:** Funcional.

#### 6. Sesiones y Horarios (`VentanasScreen.kt`)
- **Ubicacion:** Menu `Mas` -> Item #6.
- **Objetivo:** Informar ventanas operativas globales en hora local Colombia (COT, UTC-5): Asia/Tokio, Londres, Nueva York, solapamiento Londres-NY, Bolsa de Valores de Colombia (BVC) y Cripto 24/7.
- **Informacion presentada:** Desglose en vivo de mercados abiertos, estrategias "Sonando ahora", "Armadas en espera" y "Desactivadas fuera de ventana".
- **Motores:** `SessionWindowEngine`.
- **Estado:** Funcional.

#### 7. Estrategias (4 bloques activos) (`EstrategiasScreen.kt`)
- **Ubicacion:** Menu `Mas` -> Item #7.
- **Objetivo:** Consultar, entender y activar/desactivar estrategias por bloque operativo.
- **Informacion presentada:** Catalogo unificado de las **8 estrategias activas de produccion** organizadas en 4 bloques operativos (5 Rapidas + 3 Swing/Sesion), explicacion clara en español, requisitos y estado activo.
- **Motores:** `UnifiedStrategyCatalog`, `StrategyCatalog`, `InternetStrategiesEngine`.
- **Estado:** Funcional.

#### 8. Perfil, Huella y Ajustes (`AjustesScreen.kt`)
- **Ubicacion:** Menu `Mas` -> Item #8.
- **Objetivo:** Gestion de cuenta, seguridad biometrica, idioma, notificaciones, plan y — oculto bajo seccion colapsable comercialmente limpia — todas las herramientas tecnicas y de auditoria.
- **Informacion presentada:**
  - Perfil del usuario, autenticacion Firebase / Google, cierre de sesion y estado de plan (Gratis / Pro).
  - Bloqueo biometrico por huella/rostro (`USE_BIOMETRIC`), selector de idioma (`es`, `en`, `pt`, `fr`), diagnostico de notificaciones Android (`POST_NOTIFICATIONS` + boton probar aviso local).
  - **Seccion colapsable `"Acerca de, Creditos, Pruebas e Historiales"` (consolidada en v1.0.37):**
    - Acceso a **Bitacora y Diagnostico** (`AuditLogScreen.kt`: trazas `capture_traces`, acuses `notification_outbox`, exportacion JSON).
    - Acceso a **Pruebas y Laboratorio** (`ParityLabScreen.kt`: 6 motores aislados del Laboratorio, Observador de 9 dias, pruebas de paridad).
    - Acceso a **Historiales completos** (`ActividadScreen.kt`: historial integral de episodios y actividad).
    - Visualizacion de **Reglas de Gobernanza** (`AppGovernanceRegistry`: R-01..R-12) e **Inventario Maestro**.
    - Boton directo **"Auditoria Tecnica PDF"** (`ManualPdfExporter.shareBundledTechnicalAuditPdf(context)`) para abrir o compartir este documento directamente desde el telefono.
- **Estado:** Funcional.

#### 9. Mercados 10+10 + Colombia (`MercadosScreen.kt`)
- **Ubicacion:** Menu `Mas` -> Item #9.
- **Objetivo:** Gestionar la cesta viva de activos monitorizados en todos los mercados.
- **Informacion presentada:**
  - Cesta base aprobada **10 Cripto USD (sin USDT) + 10 Tradicionales/Forex**, ampliada con **Acciones Top 10 XTB / ETFs** y **mercado Colombia (BVC / USD-COP)**.
  - Nota informativa de **Top 10 automatico** por dinamismo/liquidez + capacidad de **agregar instrumentos independientes** escritos por el usuario.
  - Estado de datos por activo (M5 en vivo vs referencia diaria BCE en Forex).
- **Fuentes y motores:** `BasketSeed`, `MarketFeedClient`, `InvestmentMarketClient`, tabla `asset_policies`.
- **Estado:** Funcional.

#### 10. Manual Visual PDF (español) (`ManualPdfExporter.kt`)
- **Ubicacion:** Menu `Mas` -> Item #10.
- **Objetivo:** Generar y compartir en un toque un manual ilustrado amigable para el usuario final (no tecnico ni gerencial).
- **Informacion presentada (reescrito en v1.0.37 a 4 paginas ilustradas):**
  - Pagina 1: Portada con escudo del Leon, filosofia de la app y esquema ilustrado de pantalla movil con **flechas y llamadas numeradas (1 a 4)**.
  - Pagina 2: Mini-grafico de velas japonesas (piso, techo, invalidacion) y diagrama visual con flechas explicando **Volatilidad vs Tendencia**.
  - Pagina 3: Esquema de Cesta Top-10 multi-mercado y recorrido de las 3 pestañas de **Inversion y Finanzas** (`Planes -> Entradas -> Informes PDF`).
  - Pagina 4: Reglas de transparencia en enlaces de Noticias, seguridad de cuenta y tabla comparativa **Plan Gratis vs Plan Pro**.
- **Estado:** Funcional (generado nativamente con `android.graphics.pdf.PdfDocument` y compartido via `FileProvider`).

---

## 3. ESTRATEGIAS

El aplicativo separa de forma estricta dos planos:
1. **Plano Produccion (fuera del Laboratorio):** **8 estrategias unificadas** (`UnifiedStrategyCatalog.kt`), repartidas en **5 Rapidas (intradia / scalping)** y **3 Swing / Sesion (mediano-largo plazo)**, agrupadas visualmente en **4 bloques activos** en `EstrategiasScreen.kt`.
2. **Plano Laboratorio y Packs Especializados (aislados):** Los **6 motores de laboratorio** (`SixEnginesLab.kt`), el catalogo historico ampliado (`StrategyCatalog.kt`, hasta 19 perfiles numerados + 9 estrategias web `INT-01..INT-09` en `InternetStrategiesEngine.kt`), utilizados en `ParityLabScreen`, pruebas de paridad y academia (`FormationCatalog`).

### 3.1 Catalogo de las 8 Estrategias Activas de Produccion (`UnifiedStrategyCatalog.kt`)
| # | Nombre Original / Tecnico | Nombre Actual en App | Bloque / Horizonte | Mercados y Temporalidad | Que busca y condiciones de Seguimiento vs Viable | Invalidacion y Vigencia |
|---|---|---|---|---|---|---|
| 1 | `E1_EMA_TREND_PULLBACK` / Motor 1 | **Pulso Tendencial EMA** | Rapida (M5 · 30m) | Cripto M5, Acciones/ETFs, Forex (si hay M5) | Alineacion EMA 9 > EMA 20 > EMA 50 con retroceso controlado hacia zona EMA 9/20. Seguimiento: cruce inicial; Viable: vela cerrada con confirmacion de impulso y puntaje >= umbral | Ruptura contraria de EMA 20 / minimo estructural reciente. Vigencia rapida 30 min (6 velas M5) |
| 2 | `E2_BREAKOUT_SQUEEZE` / Motor 2 | **Ruptura de Compresion** | Rapida (M5 · 30m) | Cripto M5, Acciones volatiles | Contraccion de bandas de Bollinger seguida de ruptura con expansion de rango/ATR. Seguimiento: compresion detectada; Viable: cierre fuera de banda con aceleracion | Retorno dentro del rango medio de Bollinger (SMA 20). Vigencia 30 min |
| 3 | `E3_MEAN_REVERSION_EXTREME` / Motor 3 | **Rebote en Extremo (Piso/Techo)** | Rapida (M5 · 30m) | Cripto M5, Acciones/ETFs | Sobreextension extrema (RSI/Estocastico + banda exterior + mecha de rechazo en piso o techo). Viable solo si hay vela de giro cerrada | Nuevo extremo mas alla de la mecha de rechazo. Vigencia 30 min |
| 4 | `E5_MOMENTUM_NO_RSI` / Motor 5 + INT-09 | **Impulso Puro y Pivotes** | Rapida (M5 · 30m) | Cripto M5, Acciones | Estructura de medias moviles + Pivot Points + aceleracion de precio **sin depender de RSI** (regla de diseño Motor 5). Filtra congestion lateral | Perforacion del pivote inmediato o perdida de pendiente. Vigencia 30 min |
| 5 | `E6_BASKET_DRAG_ARRASTRE` / Motor 6 | **Efecto Arrastre de Cesta** | Rapida (M5 · 30m) | Cestas correlacionadas (Cripto 10, Acciones) | Lideres de la cesta arrancan sincronizados y disparan alerta individual para cada rezagado que gira con conteo total del grupo | Reversion del lider o divergencia fallida del rezagado. Vigencia 30 min |
| 6 | `E4_SESSION_TREND_LONG` / Motor 4 | **Tendencia de Sesion (Largo Plazo)** | Swing (M5/H1 · 12h-16h) | Todos los mercados con sesion activa | Continuacion direccional sostenida tras apertura (45m media / 60m confirmada) con alineacion multi-marco | Ruptura de estructura de sesion o cierre contrario bajo EMA 50/200. Seguimiento continuo hasta 12h-16h |
| 7 | `E15_MACRO_SHOCK_EXHAUSTION` / #15-#18 | **Choque Macro y Agotamiento** | Swing / Evento (1h-16h) | Cripto, Acciones, Indices, FX | Caida o subida de panico (> umbral de choque) con pico de volumen y vela de agotamiento / rebote estructural | Continuacion del desplome bajo el minimo de panico. Seguimiento 16h |
| 8 | `E19_PERSISTENT_MULTISESSION` / #19 | **Tendencia Multi-Sesion Persistente** | Swing (D1/H4 · 16h+) | Acciones, ETFs, Cripto, Colombia | Persistencia direccional a traves de multiples sesiones/dias con burbuja o recuperacion estructurada (`LongTermResearchEngine`) | Quiebre de media estructural multi-sesion. Seguimiento 16h+ |

### 3.2 Estrategias de Laboratorio y Pack Web (`SixEnginesLab.kt`, `InternetStrategiesEngine.kt`, `StrategyCatalog.kt`)
- **6 Motores Aislados del Laboratorio (`SixEnginesLab`):** Ejecutan cada hipotesis en aislamiento total (sin lanzar excepciones ni contaminar el Radar productivo) para comparar falsos positivos, MFE y MAE. Motor 5 y Motor 6 respetan explicitamente la restriccion de operar **sin RSI ni Squeeze**.
- **Pack Internet (`INT-01` a `INT-09`):** 9 estrategias clasicas catalogadas y verificadas por pruebas unitarias, incluyendo `INT-09` (Medias Moviles + Pivot Points con filtro de congestion).
- **Regla de no sobre-notificacion:** Solo las señales clasificadas como **VIABLE** (evidencia tecnica completa + riesgo verificable en `RiskGate`) pueden disparar notificacion en barra Android; las de **SEGUIMIENTO** y **DESCARTADAS** permanecen internas.

---

## 4. INDICADORES, FORMULAS Y PUNTUACION

### 4.1 Indicadores matematicos implementados (`TechnicalIndicatorsEngine.kt`)
Todos los calculos son deterministas en Kotlin puro sobre series ordenadas de velas cerradas (`MarketBar` con `isClosed == true`):
- **SMA (Media Movil Simple):** Promedio aritmetico de cierres sobre ventana $N$.
- **EMA (Media Movil Exponencial — 9, 20, 50, 200):** $\text{EMA}_t = \alpha \cdot C_t + (1 - \alpha) \cdot \text{EMA}_{t-1}$ con $\alpha = \frac{2}{N + 1}$. Incluye detector exacto de cruces (`crossOver` / `crossUnder`).
- **ALMA (Arnaud Legoux Moving Average):** Media ponderada con distribucion gaussiana configurable (`window`, `offset`, `sigma`) para reducir retardo frente a EMA/SMA.
- **Bandas de Bollinger (20, 2.0):** Banda central $\text{SMA}_{20}$, superior/inferior $\text{SMA}_{20} \pm k \cdot \sigma_{20}$, y ancho relativo (*bandwidth*) para medir compresion (*squeeze*).
- **ATR (Average True Range):** Promedio suavizado del True Range $\max(H_t - L_t, |H_t - C_{t-1}|, |L_t - C_{t-1}|)$ usado para dimensionar volatilidad, stop tecnico y cono de proyeccion.
- **RSI (Relative Strength Index — 14):** Suavizado de Wilder sobre ganancias y perdidas medias; $RSI = 100 - \frac{100}{1 + RS}$.
- **Estocastico (%K / %D):** Posicion relativa del cierre dentro del rango alto-bajo de los ultimos $N$ periodos con media suavizada `%D`.
- **Pivot Points clasicos:** $P = \frac{H + L + C}{3}$, $R_1 = 2P - L$, $S_1 = 2P - H$, $R_2 = P + (H - L)$, $S_2 = P - (H - L)$.
- **Retorno desde apertura, aceleracion y pendiente intradia (`IntradayTrendAnalyzer`):** Variacion porcentual contra apertura de sesion, tasa de cambio entre bloques de 45 min y 60 min, y alineacion multi-temporalidad (MTF).

### 4.2 Sistema de puntuacion compuesta (`CompositeSignalScorer.kt`)
- Combina sub-puntajes acotados en `[0..100]` de forma transparente:
  1. Estructura y tendencia (alineacion de medias / pivotes).
  2. Momentum / aceleracion o rechazo en extremo segun estrategia.
  3. Confirmacion de volatilidad / rango util (ATR suficiente sin ruido excesivo).
  4. Confluencia de cesta o sesion activa.
  5. **Penalizacion por cautela macro:** Si `MacroEventEngine` detecta evento de alto impacto activo (tasas, IPC, choque de noticias), aplica recorte transparente al puntaje y etiqueta de cautela.
- **Clasificacion final del semaforo:**
  - **VIABLE (Verde):** Puntaje sobre umbral + datos frescos + riesgo valido en `RiskGate`.
  - **SEGUIMIENTO (Amarillo):** Patron en formacion o falta confirmacion de cierre/riesgo.
  - **DESCARTADA / SIN DATOS (Rojo/Gris):** Datos faltantes (ej. Forex sin M5 en vivo), congestion lateral o riesgo invalido.

---

## 5. MOTORES ANALITICOS, SEGUIMIENTO, EFECTIVIDAD Y OBSERVADOR

| Motor (archivo en `domain/`) | Responsabilidad exacta | Reglas clave verificadas |
|---|---|---|
| `HorizonVerifier.kt` | Evalua cada `SignalFolio` contra velas M5 cerradas posteriores | Rapida = 6 velas M5 (+30 min); Largo plazo `#4` = 144 velas M5 (12h). Si una vela toca TP y SL a la vez, marca `BLANCO` (nunca adivina orden intrabar). Calcula MFE y MAE separados. |
| `EffectivenessVerifierEngine.kt` | Audita rendimiento neto en USD y tasas de acierto por activo, categoria y estrategia | Evalua `Rapid30mVerdict` y `Long16hVerdict`. Si una rapida se invalida antes de 16h, puede pasar a seguimiento Swing 16h aplicando descuento estimado de **swap nocturno** por dias cruzados. |
| `SignalLifecycleEvaluator.kt` | Gestiona vigencia y limpieza de la bandeja Top-8 / Avisos | Expulsa señales rapidas vencidas o ya resueltas mientras conserva vivas las señales de largo plazo en curso. |
| `VolatilityAnalyzer.kt` | Clasifica regimenes de volatilidad y construye Top-5 por clase de activo | Distingue compresion, expansion explosiva, tendencia ordenada y agotamiento. |
| `EfectoArrastreEngine.kt` | Detecta arrastre entre activos correlacionados de una cesta | Emite alertas individuales para cada rezagado que gira indicando el conteo completo del grupo impulsor. |
| `ScientificProjectionEngine.kt` | Construye cono probabilistico a +30 min y rango estimado de cierre de dia | Calculo determinista basado en ATR, pendiente y volatilidad reciente (sin magia ni "prediccion garantizada"). |
| `NineDayObserverEngine.kt` | Motor cientifico de observacion de 9 dias ("Modelo 1") | Reporta explicitamente "muestra insuficiente" cuando no se alcanza el minimo de dias/observaciones; guarda estudios en `nine_day_studies`. |
| `ContentHygieneEngine.kt` | Higiene editorial de noticias | Descarta titulares > 7 dias, duplicados, texto basura/promocional y aplica tope maximo por activo. |
| `InvestmentPortfolioEngine.kt` | Armado de portafolios multi-sector, 10 paises y simulador Punto Cero | Admite catalogo abierto con tickers personalizados del usuario y validacion de suma 100%. |
| `ComparatorEngine.kt` | Comparacion normalizada de graficas en vivo | Declara explicitamente direccion `ALZA` o `BAJA` del diferencial y evita comparaciones ambiguas. |

---

## 6. FUENTES DE DATOS, APIS EXTERNAS, IA Y ACTUALIZACION

### 6.1 Endpoints externos reales verificados en codigo
| Proveedor | Endpoint / Mecanismo | Uso en la app | Limitaciones reales conocidas |
|---|---|---|---|
| **Coinbase Exchange** (`MarketFeedClient.kt`) | `/products/{id}/ticker` y `/products/{id}/candles` | Velas M5 y cotizacion en vivo para cesta Cripto USD (sin USDT) | API publica sujeta a rate-limits; latencia de sondeo HTTP (no WebSocket persistente) |
| **Kraken** (`MarketFeedClient.kt`) | `api.kraken.com/0/public/OHLC` | Respaldo/complemento de velas OHLC cripto | Intervalos publicos y limites de tasa |
| **Yahoo Finance** (`MarketFeedClient.kt`, `InvestmentMarketClient.kt`) | `query1.finance.yahoo.com/v8/finance/chart/{ticker}` | Cotizaciones y velas de Acciones Top 10, ETFs, indices, Colombia y tickers personalizados | Endpoint publico no oficial; puede presentar retrasos de 15 min o cambios de disponibilidad en ciertos tickers |
| **Frankfurter / BCE** (`MarketFeedClient.kt`) | `api.frankfurter.app/latest` | Referencia diaria de 10 pares Forex | **Dato diario indicativo (NO M5 CFD).** La app etiqueta explicitamente `DIARIO · NO M5 CFD` y bloquea falsas señales M5 sobre Forex sin velas intradia reales |
| **Google News RSS** (`MacroEventEngine.kt`) | Feeds RSS oficiales por tema/region | Titulares macro, tasas de interes y eventos de mercado (filtrados <= 7 dias) | Dependiente de disponibilidad RSS y calidad de metadatos de fuente; los resumenes internos del dia ya NO enlazan a busquedas rotas |
| **GitHub Releases API** (`AppUpdateChecker.kt`) | `api.github.com/repos/sirlegoles-sys/Scalping-Mochila/releases/latest` | Deteccion de nueva version y descarga directa de `app-debug.apk` | Requiere repositorio publico o asset accesible por HTTPS |

### 6.2 Servicios Firebase e Inteligencia Artificial
- **Firebase Authentication (`FirebaseAuthRepository.kt`):** Google Sign-In mediante Jetpack `CredentialManager` (`GetSignInWithGoogleOption`) + Correo/Contraseña con verificacion obligatoria de email (`sendEmailVerification`). No utiliza autenticacion anonima.
- **Firebase Firestore (`FirestoreSyncRepository.kt`):** Sincronizacion por usuario autenticado (`uid`) para perfiles/preferencias/respaldos en la nube.
- **Firebase AI Logic (`Firebase.ai` / Gemini):**
  - Consultor cientifico-probabilistico en fichas de alerta (`AlertAiConsultantClient`, con saneamiento estricto de historial alternado `user`/`model` y prompt probabilistico sin promesas financieras).
  - Lectura multimodal de imagenes adjuntas (via Android Photo Picker sin permisos de almacenamiento) para autocompletar formularios del **Simulador de Entradas (XTB)** y para importar resultados de **extractos de bróker** en la pestaña Informes.
  - **Sin API key embebida en codigo:** Opera mediante Firebase AI Logic / configuracion del proyecto Firebase.

---

## 7. NOTIFICACIONES, SEGUNDO PLANO Y CICLO DE VIDA

### 7.1 Servicio en segundo plano (`ScalpingForegroundService.kt`)
- Declarado en `AndroidManifest.xml` con `android:foregroundServiceType="dataSync"`.
- Mantiene el ciclo de vigilancia en segundo plano con notificacion persistente de servicio de bajo ruido para evitar cierre agresivo por Android Doze cuando el usuario activa monitoreo continuo.

### 7.2 Canalizacion de alertas y politica cero spam (`LocalNotifier.kt` + `notification_outbox`)
- Solicita `POST_NOTIFICATIONS` en tiempo de ejecucion (Android 13+) desde Jetpack Compose.
- **Regla estricta de emision:** Solo las señales **VIABLE** (verdes con evidencia y riesgo verificable) disparan notificacion visible en barra; seguimientos y descartes se registran unicamente en base local.
- **Trazabilidad forense (ING-08):** Separa en `notification_outbox` tres estados verificables: permiso del SO, aceptacion de entrega (`SENT`) y visibilidad confirmada en barra (`SHOWN`).

### 7.3 Auto-actualizacion de APK in-place (`AppUpdateChecker.kt`, `ApkAutoUpdater.kt`)
- Consulta GitHub Releases al iniciar/refrescar.
- En **v1.0.37**, el banner unico superior en `InicioScreen` cambia en el mismo lugar a barra de progreso porcentual durante la descarga en `cacheDir` y lanza el instalador del sistema usando `FileProvider` + permiso `REQUEST_INSTALL_PACKAGES`.
- Al compartir siempre la misma firma `debug.keystore` en CI, Android actualiza encima preservando Room y preferencias.

### 7.4 Permisos declarados en `AndroidManifest.xml` (Cumplimiento Google Play)
Permisos declarados (7 exactos): `INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`, `REQUEST_INSTALL_PACKAGES`, `USE_BIOMETRIC`.
- **Cero permisos amplios de almacenamiento:** No declara `READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES` ni `READ_MEDIA_VIDEO`; toda carga de fotos (entradas/extractos) usa el Android Photo Picker (`ActivityResultContracts.PickVisualMedia`).

---

## 8. RIESGO, FINANZAS, SIMULADOR DE ENTRADAS E INVERSION

### 8.1 Compuerta de Riesgo (`RiskGate.kt`)
- Evalua viabilidad operativa antes de promover una alerta a `VIABLE`.
- **Bloqueo por spread no verificado:** Si el activo no cuenta con spread verificable (ej. referencia diaria BCE), `RiskGate` impide promocion en modo estricto y distingue claramente entre escenarios de referencia `$8 USD` vs `$5 USD`.
- **Direccion obligatoria de SL/TP:** Valida matematicamente que en `LONG` el SL este estrictamente por debajo de la entrada y el TP por encima (y a la inversa en `SHORT`); protege contra relaciones riesgo/beneficio degeneradas.

### 8.2 Hub Unificado "Inversion y Finanzas" (`InvestmentPlansScreen.kt` + `FinancialControlStore.kt`)
Unifico los antiguos modulos dispersos de Inversion y Control Financiero en un solo flujo de 3 pestañas:
1. **Planes:**
   - Seleccion por paises (10 paquetes al 100%), sectores o activos libres.
   - Simulador de capital "Punto Cero" y asignacion porcentual.
   - **`AddExistingRealPlanCard`:** Permite registrar planes reales que el usuario ya tenia abiertos fuera de la app.
   - Lista dedicada **"Planes creados"** con gestion completa.
2. **Entradas (Simulador estilo XTB):**
   - **Modo Manual:** Seleccion de mercado (Acciones, Cripto, Forex), direccion, volumen/lote, precio de entrada, spread, **`% Ajuste por bróker`** (deslizamiento/comision/diferencial real), Stop Loss, Take Profit, margen estimado y registro de precio/utilidad final en cuenta Real o Virtual.
   - **Modo Automatico por Foto (IA):** Adjunta captura de pantalla del bróker y la IA extrae instrumento, precios, volumen y resultado para prellenar el formulario antes de guardar.
3. **Informes:**
   - Separacion estricta entre **Cuenta Real** y **Cuenta Virtual** (nunca mezcla saldos ni flujos de caja/depositos con PnL operativo).
   - **Curva de Capital (Equity Curve)** interactiva, drawdown maximo y **Ranking por Activo**.
   - Importacion de extractos de bróker por imagen con IA + exportacion de **Informe Ejecutivo PDF**.

### 8.3 Modelo Comercial Gratis vs Pro (`ProAccessGate.kt`)
- Controla de forma centralizada las funciones avanzadas (Comparador en vivo, Efectividad completa, herramientas avanzadas de Inversion/IA) mostrando bloqueo elegante y claro con comparativa de beneficios al usuario en Plan Gratis.
- **Brecha abierta:** El cobro automatizado en tienda (Google Play Billing) no esta integrado todavia.

---

## 9. ALMACENAMIENTO, MODELOS DE DATOS Y RESPALDO

### 9.1 Base de datos local Room SQLite (`scalping_mochila_local.db`, version 2)
Definida en `ScalpingDatabase.kt` y `ScalpingEntities.kt`, con migracion explicita `MIGRATION_1_2` para conservar datos entre versiones:
1. `asset_policies` — Politica por instrumento (activo/inactivo, cesta, reglas y parametros).
2. `market_bars` — Historico de velas OHLCV cerradas por simbolo y temporalidad.
3. `episodes` — Episodios de vigilancia, transiciones de mercado y eventos detectados.
4. `notification_outbox` — Cola y auditoria de notificaciones Android (permiso, `SENT`, `SHOWN`).
5. `capture_traces` — Trazas forenses de captura de red y latencia/errores por proveedor.
6. `fx_reference_rates` — Tasas diarias de referencia BCE (Frankfurter) con fecha oficial.
7. `signal_folios` — Folios completos de señales emitidas con anotacion de entrada/SL/TP y velas de respaldo (incluye deserializacion tolerante a campos legacy).
8. `journal_entries` — Diario financiero de entradas reales/virtuales con PnL bruto, comisiones, PnL neto, notas y banderas de disciplina (`radarAdvised`, `priceHitTarget`, `riskRespected`).
9. `nine_day_studies` — Estudios del Observador de 9 dias con hipotesis, fase, dias completados y veredicto.

### 9.2 Almacenes ligeros y nube
- `FinancialControlStore` (`SharedPreferences`): Configuracion de cuenta real/virtual, planes creados, registros del simulador XTB y ajustes de bróker.
- `UserAccountStore` y `AiAccountSecurityStore`: Estado de perfil local, plan activo, hash con sal para contraseñas locales y enmascaramiento seguro de claves.
- `AppLanguageStore`: Preferencia de idioma (`es`/`en`/`pt`/`fr`).
- `FirestoreSyncRepository`: Respaldo y sincronizacion en la nube por `uid` autenticado.
- **Exportaciones:** Exportacion JSON forense desde Bitacora, Manual Visual PDF (4 paginas), Informe Ejecutivo Financiero PDF y Auditoria Tecnica PDF empaquetada en `assets/`.

---

## 10. ESTADO DE VERIFICACION, PRUEBAS, GOBERNANZA Y BRECHAS PENDIENTES

### 10.1 Gobernanza interna (`AppGovernanceRegistry.kt`)
El proyecto mantiene 12 reglas fijas (`R-01` a `R-12`) y trazabilidad contra inventarios reales (Listado Primario `9/61`, Maestro `831/886`, 35 mejoras). Destaca la **Regla R-12 (Honestidad de Verificacion)**: ninguna capacidad externa se declara "verificada en produccion" solo porque el proyecto compile.

### 10.2 Lo que SI esta verificado localmente (Evidencia automatizada)
- **Compilacion Gradle (`compile_applet` / `:app:assembleDebug`):** Verificada sobre el codigo actual `v1.0.37`.
- **93 pruebas unitarias JVM y Robolectric** distribuidas en 5 suites (`app/src/test/java/com/example/`):
  - `ParityFixturesTest.kt` (**70 tests**): Estrategias, indicadores (`EMA`, `ALMA`, `Bollinger`, `RSI`, `Estocastico`, `Pivotes`), `INT-09`, `VolatilityAnalyzer`, `EfectoArrastre`, `ContentHygieneEngine`, `MacroEventEngine`, `ScientificProjectionEngine`, `SignalLifecycleEvaluator`, `EffectivenessVerifierEngine`, `InvestmentPortfolioEngine`, `ComparatorEngine`, `FormationCatalog`, `AiAccountSecurityStore`, `AlertAiConsultantClient`.
  - `PillarEnginesTest.kt` (**14 tests**): `RiskGate`, `SixEnginesLab`, `FinancialReportEngine`, `AppGovernanceRegistry`, `BasketSeed` (10+10 sin USDT), `NineDayObserver`, importador CSV idempotente, `IntradayTrendAnalyzer`, Motor 5/6 sin RSI, `CompositeSignalScorer`, choque macro #15.
  - `ScalpingCoreFixesTest.kt` (**4 tests**): Correcciones nucleares de ciclo de señal y calculo.
  - `ExampleRobolectricTest.kt` (**4 tests**): Contexto Android, inicio/parada segura de `ScalpingForegroundService`, deserializacion retrocompatible de `SignalFolioEntity` legacy y arranque de `MainActivity` hacia `WelcomeAuthScreen`.
  - `ExampleUnitTest.kt` (**1 test**): Sanity check JVM.

### 10.3 Lo que NO esta verificado en dispositivo real / produccion (Brechas honestas)
| Area | Estado actual | Brecha exacta a resolver |
|---|---|---|
| **Feed CFD en vivo de bróker (ej. XTB)** | Parcial / No conectado | No existe integracion API directa con bróker CFD; spreads de Forex son indicativos BCE diarios y acciones dependen de Yahoo Finance (posible delay). |
| **Prueba soak 24h en telefono fisico** | Sin verificar | No hay telemetria real de bateria, reconexion tras Doze/Wi-Fi->4G ni estabilidad de `ScalpingForegroundService` durante 24 horas continuas en hardware real. |
| **Google Play Billing (Suscripcion Pro)** | Pendiente | Existe `ProAccessGate` y selector visual de plan, pero falta facturacion real de Google Play Console + validacion de recibos en backend. |
| **WebSockets de baja latencia** | Pendiente | El sondeo actual es HTTP periodico; pasar a WebSocket para Cripto reduciria latencia y consumo de datos. |
| **CI/CD completo de pruebas Robolectric** | Parcial | `.github/workflows/build-apk.yml` ejecuta `ParityFixturesTest` y `PillarEnginesTest` (84 tests), pero omite `ScalpingCoreFixesTest` y `ExampleRobolectricTest` en el paso CI. |
| **Arquitectura de ViewModel monolitico** | Deuda tecnica | `ScalpingViewModel.kt` concentra un gran volumen de estado y casos de uso; conviene dividirlo por dominios (`RadarVM`, `InvestmentVM`, `NewsVM`, `AuthVM`) para mantenibilidad. |
| **Observabilidad de crashes en produccion** | Pendiente | No hay Firebase Crashlytics ni analitica de caidas configurada para dispositivos reales de usuarios finales. |
| **Permiso `REQUEST_INSTALL_PACKAGES`** | Riesgo Play Store | Valido para distribucion directa por GitHub Releases, pero **debe retirarse** (o separarse en variante) si se publica en Google Play Store (politica estricta de instalacion externa). |

---

## 11. APENDICE: RESUMEN DE MEJORAS DE LAS ULTIMAS 72 HORAS (`v1.0.34` -> `v1.0.37`) Y GUIA PARA CHATGPT

### 11.1 Registro cronologico de mejoras ejecutadas (Ultimas 72 horas)
1. **Version `1.0.34` — Unificacion estrategica y cestas:**
   - Consolidacion de **8 estrategias activas de produccion** (5 Rapidas + 3 Swing) fuera del Laboratorio.
   - Incorporacion de explicacion clara **Volatilidad vs Tendencia**.
   - Apertura de cesta a todos los mercados + nota de **Top-10 automatico** + adicion libre de instrumentos independientes por el usuario.
   - Unificacion del bloque de **Noticias y Tendencias** en el inicio (`Radar`).
2. **Version `1.0.35` — Autenticacion real Firebase y pipeline CI seguro:**
   - Activacion de registro/login real por Correo y Contraseña con verificacion de email + Google Sign-In.
   - Integracion del selector inicial **Plan Gratis vs Plan Pro**.
   - Actualizacion de `.github/workflows/build-apk.yml` para inyectar `app/google-services.json` automaticamente desde GitHub Secrets.
3. **Version `1.0.36` — Pulido comercial y Hub unificado de Inversion y Finanzas:**
   - Eliminacion de artefactos internos visibles al comprador (se retiro `"Banda publicitaria (Vista previa Fase 3)"` y accesos crudos de bitacora del menu comercial).
   - Activacion estricta de `ProAccessGate` en modulos Pro.
   - Fusion de Inversion y Control Financiero en un solo modulo de **3 pestañas**:
     - `Planes` (con `AddExistingRealPlanCard` y lista `"Planes creados"`).
     - `Entradas` (simulador estilo XTB con modo Manual y modo Automatico por Foto IA, soporte Acciones/Cripto y campo `% Ajuste por bróker`).
     - `Informes` (Real vs Virtual, Equity Curve, Ranking por activo, importacion IA de extractos de bróker y descarga de Informe Ejecutivo PDF).
4. **Version `1.0.37` — Transparencia legal, UX de actualizacion, Manual Visual y Auditoria:**
   - **Barra unica de actualizacion in-place (`InicioScreen.kt`):** Eliminada la segunda barra duplicada inferior; la misma tarjeta superior `"Nueva actualizacion disponible"` se transforma en la barra de progreso `%` de descarga al tocarla.
   - **Cumplimiento legal de enlaces en Noticias (`NoticiasTendenciasScreen.kt`):** Los resumenes diarios generados internamente por la app ya NO incluyen links falsos ni redirecciones a Google News; solo los articulos con URL verificada del medio original muestran boton `"Leer articulo original en <Fuente>"` con atribucion legal.
   - **Consolidacion de Pruebas e Historiales en Ajustes (`AjustesScreen.kt`, `ScalpingApp.kt`):** `Bitacora y Diagnostico`, `Pruebas y Laboratorio`, `Historiales completos`, Gobernanza, Inventario Maestro y el boton **"Auditoria Tecnica PDF"** quedaron agrupados en la seccion colapsable `"Acerca de, Creditos, Pruebas e Historiales"`.
   - **Nuevo Manual Visual Ilustrado PDF de 4 paginas (`ManualPdfExporter.kt`):** Reescrito con tono amigable (no gerencial), logo del Leon, esquema de telefono con flechas y llamadas numeradas, mini-grafico de velas, diagrama Volatilidad vs Tendencia, esquema Cesta Top-10, recorrido de Inversion/Entradas/Informes y guia Gratis vs Pro.
   - **Generacion de esta Auditoria Tecnica Integral en Markdown + PDF** tanto en `docs/` del repositorio como empaquetada dentro de la APK (`assets/auditoria_tecnica_scalping_mochila.pdf`).

### 11.2 Ubicacion de entregables
- **En el repositorio GitHub / ZIP del proyecto:**
  - `docs/AUDITORIA_TECNICA_SCALPING_MOCHILA_v1.0.37.md`
  - `docs/AUDITORIA_TECNICA_SCALPING_MOCHILA_v1.0.37.pdf`
- **Directamente dentro de la APK en el telefono:**
  - `Mas -> Perfil, Huella y Ajustes -> Acerca de, Creditos, Pruebas e Historiales -> Auditoria Tecnica PDF` (comparte/abre el PDF listo para subir a ChatGPT).

### 11.3 Preguntas sugeridas para revision independiente con ChatGPT
1. *Arquitectura:* "Con base en los capitulos 1, 9 y 10, ¿cual es el orden optimo para dividir `ScalpingViewModel` y agregar Crashlytics + WebSockets sin romper las 93 pruebas existentes?"
2. *Precision de trading:* "Revisa los capitulos 3, 4, 5 y 6: ¿que riesgos estadisticos introduce operar con Yahoo Finance/BCE frente a un bróker CFD real y como mitigarlos en la UX?"
3. *Salida a Google Play:* "Con base en los capitulos 7, 8 y 10, ¿que cambios exactos se requieren para pasar de distribucion APK directa (`REQUEST_INSTALL_PACKAGES`) a Google Play Store con suscripcion real de Plan Pro?"
