# Wise Maps

Aplicación Android de movilidad urbana desarrollada para el **Proyecto Conjunto de EI1039 (Diseño de Software) y EI1048 (Paradigmas de Software)** en la Universitat Jaume I (Curso 2026/2027) por el **Equipo Wise**.

- **Integrantes:** Iván Duarte, Víctor Calvo, Mario De La Horra y Daniel Villar.
- **Panel de seguimiento en vivo:** https://progreso-ramas.netlify.app/

## Objetivo

Permitir a usuarios registrados gestionar lugares de interés, vehículos y preferencias para calcular rutas (a pie, en bicicleta o en coche) sobre un mapa interactivo, consultando distancia, duración, trayecto GeoJSON, coste energético (€ en combustible o electricidad) y gasto calórico (kcal).

## Arquitectura y Stack Tecnológico

- **Lenguaje y UI:** Kotlin + Jetpack Compose + Material 3 + patrón **MVVM con Unidirectional Data Flow (UDF)**.
- **Mapas:** MapLibre GL Android SDK.
- **Red y APIs externas:** Retrofit 2 + Gson (*OpenRouteService* para rutas y geocoding, *datos.gob.es* para carburantes y *Red Eléctrica de España* para electricidad).
- **Persistencia local resiliente:** `SharedPreferences` + `Gson` + `CrashSafeStore` (`AndroidCrashSafeStore` / `InMemoryCrashSafeStore`) con escrituras síncronas mediante `commit()`, detección de operaciones interrumpidas y *rollback* ante fallos. Se reemplazó la dependencia de Firebase por almacenamiento local síncrono para garantizar una evaluación determinista y sin configuración remota adicional.
- **Pruebas automatizadas (ATDD):** JUnit 5 (Jupiter) + Mockito, separadas en:
  - `app/src/test/java/es/uji/wise/maps/acceptance/` — Pruebas de aceptación.
  - `app/src/test/java/es/uji/wise/maps/integration/` — Pruebas de integración con *mocks* mediante inyección de dependencias.
- **Patrones de diseño:** los 5 patrones GoF (`Strategy`, `Facade`, `Adapter`, `Singleton` y `Observer`) junto con `Repository` y `Decorator` (envoltorios `CrashSafe*Repository` y caché de precios de energía).
- **CI/CD:** GitHub Actions (`.github/workflows/android-ci.yml`).

### Diagramas UML

- [Diagrama de clases UML – Iteración 1](docs/Diagrama_UML_Iteracion1_Wise.svg)
- [Diagramas de patrones de diseño (GoF)](docs/patrones/)

## Alcance funcional (HU-01 .. HU-24)

| Bloque | Historias de usuario |
| --- | --- |
| **R1 · Usuarios y sesión** | `HU-01` Registro de usuario · `HU-02` Inicio de sesión · `HU-03` Cierre de sesión · `HU-04` Eliminación de cuenta con *rollback* |
| **R2 · Lugares de interés** | `HU-05` Alta por coordenadas · `HU-06` Alta por topónimo (*geocoding*) · `HU-07` Consulta de lugares · `HU-08` Eliminación de lugar |
| **R3 · Vehículos** | `HU-09` Alta de vehículo · `HU-10` Consulta de vehículos · `HU-11` Edición de vehículo · `HU-12` Eliminación de vehículo |
| **R4 · Rutas y costes** | `HU-13` Cálculo de ruta · `HU-14` Coste energético en coche (€) · `HU-15` Gasto calórico a pie/bici (kcal) · `HU-16` Selección de ruta óptima · `HU-17` Guardado de ruta · `HU-18` Consulta de rutas guardadas · `HU-19` Eliminación de ruta guardada |
| **R5 · Favoritos y preferencias** | `HU-20` Favoritos (lugares, vehículos y rutas) · `HU-21` Vehículo/modo de movilidad por defecto · `HU-22` Tipo de ruta por defecto |
| **R6 · Persistencia** | `HU-23` Restauración normal del estado de la aplicación · `HU-24` Persistencia tolerante a cierres abruptos |

## Instalación y ejecución local

1. Clonar el repositorio:
   ```bash
   git clone https://github.com/victorzurd/Proyecto_Maps.git
   cd Proyecto_Maps
   ```
2. Configurar la clave gratuita de OpenRouteService en `local.properties` (en la raíz del proyecto):
   ```properties
   ORS_API_KEY=tu_clave_de_openrouteservice
   ```
3. Compilar la aplicación y las pruebas:
   ```bash
   ./gradlew assembleDebug compileDebugUnitTestKotlin
   ```
4. Ejecutar la batería de pruebas de aceptación e integración:
   ```bash
   ./gradlew testDebugUnitTest
   ```
   Para ejecutar también las pruebas de aceptación contra APIs externas reales:
   ```bash
   ./gradlew testDebugUnitTest -PrunOrsIntegrationTests=true
   ```

### HU-16 · Selección de la ruta óptima

`RouteService.getRoute` compara las alternativas de una misma respuesta de OpenRouteService. La selección se limita a las rutas que devuelve el proveedor.

| Criterio | Se minimiza | En caso de empate |
| --- | --- | --- |
| Más rápida | Duración | Menor distancia |
| Más corta | Distancia | Menor duración |
| Más económica | Coste en euros en coche o kcal a pie y en bicicleta | Menor duración |

Si persiste el empate, se conserva la primera alternativa del proveedor. Para comparar costes se usan los cálculos de HU-14 y HU-15, redondeados a dos decimales. En coche se necesita un vehículo registrado con energía y consumo válidos.

Para ejecutar solo las pruebas de HU-16 sin conexión a las API, usa `./gradlew testDebugUnitTest --tests "*HU16*"`. Las pruebas de integración cubren E1–E7 con Mockito. La aceptación comprueba la ruta más rápida entre Castellón y Valencia (E1), el coste de la ruta económica en coche de combustible (E3) y el rechazo de un criterio inválido (E4).

Con `-PrunOrsIntegrationTests=true`, E1 y E3 consultan OpenRouteService con la clave local. E1 requiere al menos dos alternativas. E3 también consulta el precio medio nacional de la gasolina 95 E5 con el [servicio oficial de carburantes](https://energia.serviciosmin.gob.es/ServiciosRestCarburantes/PreciosCarburantes/help).

## Metodología colaborativa (Git Flow + Conventional Commits)

- `main`: rama estable con iteraciones completadas.
- `it-nn`: rama de integración de cada iteración (`it-01` .. `it-05`).
- `h-xx`: rama de historia de usuario (`h-01` .. `h-24`), fusionada mediante PR `ITnn-Hxx`.
- Formato de commits validado por CI: `<type>(itnnhxx): <description in english>` (tipos: `test`, `feat`, `refactor`, `fix`, `chore`, `docs`).

## Licencia

Distribuido bajo licencia MIT. Ver [LICENSE](LICENSE).
