# Ahorra, vaca — app Android de finanzas personales

App para Android (Kotlin + Jetpack Compose + Material3 + Room) de Pablo, que vive en España. Todo en **español**.
Paquete: `com.caudal.finanzas` (el proyecto se llamó antes "Caudal").

## Reglas fijas (no cambiarlas sin que Pablo lo pida)
- **Todo gratis.** Nada de APIs de pago, créditos ni claves. Fuentes usadas: CoinGecko (gratis, limita consultas → hay espaciado de 2,5 s, caché de 60 s y reintento en `PriceService.get`), Yahoo Finance (acciones), Reddit `/hot.json`, RSS de Cinco Días, El País, Expansión, BeInCrypto y Google Noticias.
- **Sin IA dentro de la app**, salvo dos excepciones pedidas por Pablo. Los demás textos y consejos salen de reglas fijas y cálculos.
  1. Leer el texto de la foto de un ticket con ML Kit (`TicketOcr`, dentro del móvil, sin internet). Lo que pone lo interpretan reglas (`SharedReader`).
  2. **Pepe por API** (`pepe/`): si Pablo pone su clave de la API de Claude en Ajustes → Pepe, contesta la API; sin clave, las reglas de `PepeBot`.
     La clave la pega él en la app (`PepeKey`, cifrada con el Keystore). **Nunca** pedirla en el chat ni ponerla en el código, la APK o git.
     Pepe no toca nada sin que se acepte la tarjeta del cambio, y todo se puede deshacer. Es lo único de pago.
- **Números precisos y coherentes.** Nada de "te quedan X" contando ahorros: la **liquidez es solo la cuenta del banco** (tipo `BANK`); los ahorros (Robinhood) no se tocan.
- Nunca recomendar comprar o vender inversiones; avisos de "no es una recomendación".
- Sin anuncios en las noticias (filtro en `NewsService.isAd`).
- Supabase (amigos/chat) está sin configurar: la clave anon vale, **nunca** pedir ni aceptar la service_role.
- No editar los `.kt` (UTF-8) con `Get-Content/Set-Content` de PowerShell: rompe tildes. Usar el editor o Python con `encoding='utf-8'`.

## Diseño (UI/UX)
- **Regla de los 8 puntos**: márgenes, espacios, radios y tamaños en múltiplos de 8 (8, 16, 24, 32, 40, 48…); medio paso de 4 solo para detalles pequeños. Iconos de 16/24/32/40/48. Tarjetas con radio 24 y relleno 16–24.
- **Estilo Cielo** (por defecto, claro; pedido por Pablo a partir de la plantilla "Penny" de Vibecode): `SkyPalette` en `Theme.kt`.
  Tinta #0B0D11, azul #0091EB para rellenos (texto en #007ACC), rosa #DE4376, gris #5A5C66, fondo #FDFDFD, gris de burbuja #EEF0F4.
  Tarjetas blancas de radio 30 con sombra ancha y suave (`floatShadow`), controles de cristal (`Modifier.glass`), botón principal en cápsula negra (`InkPill`).
  Letra **Inter** apretada. El azul es para acciones y enlaces; el verde, solo para dinero que entra o se gana; el rosa, para lo que sale o avisa.
  El estilo oscuro anterior (Origin, con Instrument Serif y JetBrains Mono) sigue en la tienda como **Medianoche** (`style_origin`).
- Piezas nuevas en `ui/penny/`: `Kit` (cápsulas, números que ruedan, gráfico de puntos, tarjeta de proyección), `Stage` (cielo, portada, isla de confirmación, monedas, vaca viajera),
  `Menu`, `Search`, `Review` (revisar suscripciones), `Assistant` (pestaña de Pepe).
- **Nada de imágenes nuevas** para la interfaz: todo se dibuja en Compose.
- No se copian logos, mascotas ni textos de otras apps: solo el estilo. La **estructura y funciones** no cambian con el estilo.
- **Figma**: diseño de referencia en el archivo "Ahorra, vaca — rediseño estilo Aave" (Inicio, Racha, Leche · La vaca, Leche · Canjear y el componente de la vaca con sus caras).
- **La vaca en 3D** (`ui/penny/Cow3D.kt`, `CowView.kt`): una malla de verdad (`res/raw/vaca3d.bin`, generada con `node tools/vaca3d/malla.mjs`) dibujada en vivo; respira, parpadea, mira alrededor y puede girar entera.
  Caras HAPPY/GRUMPY/NEUTRAL/TIRED/FAINTED/THINKING. Hay **una sola vaca viajera** (`TravellingCow` en `MainScreen`): Inicio, cabecera de Pepe, hoja de revisar e isla. `VacaCharacter` y `VacaFullBody` la usan en tarjetas y en el prado.

## Situación de Pablo (datos de ejemplo para entender el diseño)
- Cuenta principal Santander; ahorro en Robinhood al 5 % (a veces pasa por Revolut).
- Nómina fija días 1–5 (unos 250 € llegan hacia el 20); YouTube variable hacia el día 22, el importe se confirma hacia el día 3 (se pone en "¿Cuánto este mes?").
- Alquiler como gasto fijo. Comparte gastos con su amigo Juanpa (usan Tricount).

## Navegación
- Barra de abajo: **Inicio, Pepe y Movimientos**, y aparte el **buscador** (todos los meses). El resto (Patrimonio, Inversión, Próximos cobros, Tu plan, Tu futuro, Análisis, ¿Me lo compro?, prado, racha, tienda, Aprende, Perfil, Noticias, Tu semana, Ajustes) está en el **Menú**, arriba.
- Campana arriba con punto rosa si hay avisos sin ver (`noticesSeenAt`). Portada de Inicio: Añadir, Mover, Dividir y Cuentas.
- **Pepe** (`Assistant.kt`, `PepeSession`): gráfico de puntos por meses, "Revisar" suscripciones, "Si guardas lo que te sobra" (guarda un objetivo real) y el chat.
  API: HTTP con okhttp (el SDK oficial pesa demasiado para la app), historial que solo crece, `fallbacks` activado; modelos en `PepeModel`. Herramientas en `FinanceTools`.

## Pantallas principales
- **Inicio** (en este orden): portada (cielo, la vaca con un bocadillo: "Hola, Nombre." + **frase del día** de `HomePhrases`, 500+, y luego un aviso útil; "En el banco", "Hoy te quedan…" y cuatro acciones), tu plan,
  tarjetas de **racha** (azul, la vaca con la cara de su salud) y **leche** (litros), "En el banco", viaje, últimos movimientos, suscripciones (justo debajo), pregunta de Revolut, Pepe, edad financiera,
  panel "Gasto de la semana" + "Ritmo del mes" (frente a tu mes típico), avisos, "Tus límites del mes" por categoría, recibos, lectura semanal, hucha, retos.
  Se quitaron a petición de Pablo: círculos Estabilidad/Control/Progreso, "Consejo de hoy", "Presión de gasto", el plan "Hasta tu nómina",
  y la morralla (cuentas, cripto, objetivos, "¿Sabías que…?", "¿Lo compro o no?", "Este mes").
- **Categorías**: reglas en `domain/Spend.kt` (palabras/marcas + trozos de palabra); la lista legible está en `CATEGORIAS.md` (generada). Hay categoría **Ropa** aparte de Compras.
- **Lectura semanal** (`WeeklyRead`): los gastos "a golpes" (transporte, ropa, viajes…) se miran por meses y solo avisan si hay un pago anormalmente grande o muchos más pagos; los de diario, frente a la mediana semanal.
- **Avisos de pagos**: nunca se leen correo ni mensajería (`PaymentParser.NEVER_APPS`, `EMAIL_LIKE`); las devoluciones del banco entran como ingreso.
- **Recibos y suscripciones**: se descuentan solos el día del cobro (`BillCharger`), sin duplicar con el aviso del banco.
- **Racha** (`Visits`, `domain/VacaLife.kt`): días seguidos que entras a la app (se apunta en `MainActivity.onStart`). Pantalla `StreakScreen` con calendario y metas que dan leche.
- **Leche**: litros de retos + 2 por logro + metas de racha − lo gastado (`Milk.wallet`). Pantalla `MilkScreen`: "La vaca" (tamagotchi) y "Canjear" (tienda).
- **La vaca tamagotchi** (`VacaPet`): salud 0–100; cada día sin entrar −12, cada día que te pasas −8, día bueno +2; 1 litro = +5. Se cuenta al abrir Inicio (`vm.tickPet`).
- **El prado** (`PetGameScreen`, `ui/screens/PetGameUi.kt`; se abre con la tarjeta de leche de Inicio): la vaca como juego. El cielo sigue su salud (sol, nubes, lluvia, tormenta; de noche, estrellas);
  se le da leche **arrastrando la botella** hasta ella (o tocándola), con corazones y un salto; tocarla la acaricia; desmayada (ojos en cruz, tumbada, "zzz") se **revive** con `VacaPet.litresToRevive` (hasta 30 de salud).
  Abajo: cómo vas hoy (si te pasas, mañana pierde salud) y "Gana más leche" (reto en marcha o sugerido con "Empezar", próxima meta de racha, logros cercanos).
- **Tu plan** (`domain/ActionPlan.kt`, `ActionPlanScreen`; tarjeta "Tu plan" en Inicio bajo "En el banco"), inspirado en Origin con reglas fijas:
  nota de salud 0–100 con comprobaciones (ahorro >10 %, gastas menos de lo que entra, vivienda <30 %, transporte <20 %, límites puestos, ritmo del mes, colchón de 3 meses, sin deudas)
  y acciones ordenadas por euros al año: dinero parado en el banco (por encima de 1,5 meses de gasto, al interés de tu cuenta de ahorro o un 2 %), suscripciones, comisiones,
  subidas de precio, compras repetidas, comida a domicilio, categorías disparadas y vivienda alta. Además: **presupuesto sugerido** (mediana de 6 meses, −10 % en lo no necesario; "Poner estos límites"),
  **tus últimos 6 meses** (entró/salió/sobró) y **tu semana** (también aviso el domingo a las 19:00 en `BillWatch`).
- **Tu futuro** (`domain/Forecast.kt`, `ForecastScreen`): patrimonio a 30 años con 1.000 futuros (Monte Carlo: invertido 5 % ± 15 %, ahorro 2 %, sin inflación), banda p10–p90,
  hitos de vida (comprar casa, hijo, cambio de trabajo, coche, dinero extra, jubilación; guardados en `Prefs.forecastRaw`) y probabilidad de llegar a tu meta. Siempre con aviso de que no es una recomendación.
- **Herramientas de Origin** (`domain/OriginTools.kt`, `ui/screens/OriginUi.kt`), sin IA y gratis:
  **reglas** "Siempre que ponga X → categoría / ocultar" (`SpendRules`, mandan en `spendTag()`; Ajustes → Herramientas y "Crear regla" en un gasto);
  **ocultar un gasto** de tus números (`Prefs.hiddenIds`, se filtra al montar `FinanceData`); **dividir un gasto en categorías**; **editar en bloque** (barra de selección: Categoría, Ocultar, Borrar con "Deshacer");
  **revisar movimientos nuevos** (`ReviewQueue`, tarjeta en Inicio); **aviso de gasto grande** (Ajustes, en `PaymentRecorder.record`); **enlace "Dar de baja"** en suscripciones conocidas (`CancelLinks`);
  **bienes** (vivienda, vehículo, otros: `AccountType.PROPERTY/VEHICLE/VALUABLES`, `Wealth.assets`) y **no contar una cuenta en el patrimonio** (`HiddenAccounts`); **reparto del patrimonio** (`AllocationCard`);
  **arrastre de límites** (`Rollover`, interruptor en el límite); **¿Adónde va tu dinero?** (flujo tipo Sankey en Tu plan); acciones **en marcha / hechas / descartadas** (`Prefs.actionStates`);
  **tu semana en historias** (`WeekStoriesScreen`); **bandeja de avisos** (campana arriba; toda notificación se guarda con `Prefs.addNotice`); **tamaño de letra** (Ajustes);
  **tu cartera hoy** (Inversión); **Aprende** (`Lessons`: 10 lecciones de 1 minuto, acertar da leche); en Tu futuro: **Plan A / Plan B**, gastos e ingresos extra con duración, ver con inflación del 3 % y desglose año a año.
  Lo de Origin que no encaja (EE. UU., de pago o con IA): puntuación de crédito, impuestos, testamentos, su cuenta remunerada, Amazon/Gmail, asesor con IA, pareja (Supabase sin configurar).
- **Tienda** (`Shop`): iconos del móvil (`activity-alias` `Launcher_*` en el manifiesto; `vm.setAppIcon` activa uno) y estilos (`CaudalTheme(style)`: Cielo (claro, por defecto), Medianoche (oscuro), Lavanda, Prado, Chicle, Limón, Noche).
- **Juntar pagos / sumar**: en Movimientos y en Inicio (misma selección `MoveSelection` y barra `MoveSelectionBar`), mantener pulsado, seleccionar y "Juntar" ("Cine jueves"). El desglose va en `rawText` (`Events.encode/parse`); se ve al abrir el evento y se puede "Separar".
- **Diccionario de comercios**: `domain/MerchantDictionary.kt` se genera con `python tools/generar_diccionario.py tools/diccionario_comercios_finanzas.json app/src/main/java/com/caudal/finanzas/domain/MerchantDictionary.kt` (filtra genéricas, ambiguas y la lista `REVIEW_DROP`). No editarlo a mano.
- **Edad financiera**: incluye la comparación con la riqueza neta mediana de España (EFF 2022 del Banco de España: 20.000 € los hogares de menos de 35 años; 142.700 € todos).
- **Patrimonio**: variación con desglose al tocarla; intereses compuestos reales por cuenta (`InterestEarned`). Los objetivos de ahorro (colchón) solo cuentan ahorro, no cripto ni acciones.
- **Movimientos** (antes "Gastos"): entró/salió, en qué puedes gastar, en qué se ha ido (tocar = pagos), cuentas con amigos + Tricount, ingresos.
- **Inversión**: Cripto (precio de la moneda en **dólares**, lo tuyo en **euros**) y Acciones; mercado populares aunque no tengas; ficha con gráfico, velas, estadísticas, por qué se habla, dónde comprar; deslizar para refrescar.
- **Perfil**: tick azul de verificado, tarjeta "Tu Wrapped" (degradado azul solo en la tarjeta; dentro, colores variados) con ficha para compartir.
- **Noticias** (en el Menú): estilo TikTok, sin repetir las vistas, botón "¿Cómo me afecta?" (`NewsImpactAnalyzer`, reglas fijas).
- Botón **+**: transferencia entre cuentas, me deben/debo, gasto, ingreso, cuenta, cripto, acción, gasto fijo, modo viaje, importar extracto del banco.
- **Extracto del banco** (`domain/Statement.kt`): compara con lo apuntado leyendo la base de datos (`vm.openStatement`: mismo importe, ±4 días, eventos pago a pago) y añade lo que falta sin restar uno a uno; al abrirlo pone solo el **saldo disponible real de hoy**: el "Saldo disponible" del archivo si lo trae, o el saldo de la línea más reciente menos los **pagos retenidos** (pagos de la app en esa cuenta, de los últimos días, que el extracto aún no trae: se dejan, no son errores). Lee CSV, .xlsx, .xls antiguo (`XlsReader`, BIFF8) y tablas HTML con extensión .xls; si no puede, enseña el motivo (`ImportFailed`). Detecta y quita repetidos de importaciones anteriores. No lee PDF. **Exportar**: Ajustes → "Exportar mis movimientos" (CSV para Excel).
- **Dinero de otros** ("No es para mí" en ingresos, "Pagado con dinero de otro" en gastos, columna `notMine`): no entra en tus números (`OthersMoney`); lo pendiente se resta de lo que puedes gastar y se muestra en "En el banco".
- **¿Cuánto llevo gastado en…?** (`SpendSearch`): temas con marcas (gasolina, cine…) o texto libre; busca por el comercio, no por la etiqueta.
- **Compartir el extracto**: el .xlsx/.xls/.csv se puede compartir o abrir con la app y va directo a la revisión. `MainActivity` es `singleTask`: si la app ya estaba abierta, lo compartido llega por `onNewIntent`.
- **Nómina de YouTube** (`YouTubeIncome`): ingreso de Google Ireland de más de 100 € del 21 al 24 = nómina de YouTube (aviso del banco, extracto o lo ya apuntado se enlaza a esa fuente).
- **Plan de caja**: un cobro cuyo plazo de este mes ya pasó y no está apuntado no cuenta como dinero que va a entrar.
- **Movimiento** (`ui/Motion.kt`): un tono (pulsar 120 ms, entrar 220, salir 160, muelles sin rebote); `pressable`/`pressScale` en tarjetas y botones; pestañas con fundido; pantallas entran y salen por la derecha; respeta "Quitar animaciones".
- **Modo viaje** (`Trips`, en `domain/Extras.kt`): lo gastado en los días del viaje cuenta como fijo (`Budgeting.isFixed`) para no desvirtuar la media.
- También en Inicio: suscripciones, hucha de redondeo (semana cerrada) y retos de la vaca. En Movimientos → Resumen: frente al mes anterior (mismos días).
- Fuera de la app: widget (`VacaWidget`), atajos del icono (`res/xml/shortcuts.xml`), compartir texto/ticket, y avisos (`BillWatch`, con la alarma de cada hora: cobros, pruebas gratis, poco saldo y resumen de la noche a las 21:00).

## Código
- `domain/`: lógica pura (Planning/BankPlan, Budget, Pulse, Signals, Goals, Wrapped, Debts, NewsImpact…). Con pruebas en `app/src/test`.
- `data/`: Room (versión 10), `Prefs` (SharedPreferences), `PriceService`, `NewsService`.
- `ui/`: Compose. `MainScreen.kt` gestiona pestañas, overlays (`Overlay`) y hojas (`Editing`).
- `AppTourTest` (Robolectric + Roborazzi) recorre toda la app y saca capturas en `screenshots/`. Si cambias textos que el recorrido busca, actualízalo.

## Compilar
Requiere JDK 21 (Android Studio lo trae). En Windows:
```
$env:JAVA_HOME="<ruta al JDK 21>"
.\gradlew.bat testDebugUnitTest assembleRelease
```
Si Gradle falla con "Unable to establish loopback connection", antes de compilar: `$env:JAVA_TOOL_OPTIONS="-Djdk.net.unixdomain.tmpdir=C:\no-existe-esta-carpeta"`.
La APK sale en `app/build/outputs/apk/release/app-release.apk`; se copia como `Ahorra-vaca.apk` en la raíz para pasarla al móvil. Las pruebas completas tardan ~10 min.

**Firma para el móvil:** con minSdk 29, Gradle y `apksigner` solo ponen la firma v3, y algunos instaladores dan
"There was a problem while parsing the package". Hay que volver a firmar la APK con v1+v2+v3 (clave de debug) al copiarla:
```
java -jar <sdk>/build-tools/36.0.0/lib/apksigner.jar sign --ks ~/.android/debug.keystore --ks-pass pass:android --key-pass pass:android --ks-key-alias androiddebugkey --min-sdk-version 21 --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true --out AhorraVaca.apk app/build/outputs/apk/release/app-release.apk
```
(`apksigner.bat` falla por los espacios de la ruta: usar el `.jar`). Solo se incluyen arm64-v8a y armeabi-v7a.
