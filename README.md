# rutikal-atdd

Pruebas de aceptación (ATDD) de **Rutikal** con Java 17, TestNG 7.10, Selenium 4.27 y WebDriverManager.

## Requisitos

JDK 17 o superior, Maven 3.9 y Google Chrome.

## Cómo ejecutarlas

```powershell
# Una prueba de solo lectura contra producción
mvn clean test -Dtest=RU51SitioDesdeCelularTest -Dbase.url=https://rutikalbolivia.com

# Las 5 de un integrante (entorno local http://localhost:3000)
mvn clean test "-Dtest=**/juan/*Test"

# Todas, sin abrir ventanas
mvn clean test -Dheadless=true
```

Entorno local: `docker compose up -d` en `backend/` y en `web-app/`.

## Credenciales (nunca en el código)

Copia `.env.example` como `.env` en esta carpeta (junto al `pom.xml`) y complétalo. `.env` está en `.gitignore`.
También se pueden definir como variables de entorno o con `-D`.

| Variable | Uso |
|---|---|
| `RUTIKAL_ADMIN_CORREO` / `RUTIKAL_ADMIN_CLAVE` | Administrador |
| `RUTIKAL_OPERADOR_CORREO` / `RUTIKAL_OPERADOR_CLAVE` | Operador |
| `RUTIKAL_ADMORG_CORREO` / `RUTIKAL_ADMORG_CLAVE` | Administrador de ATDD Org A |

Si falta una variable, la prueba queda **omitida** (skipped) con un mensaje que dice cuál falta.

## Casos automatizados

| Integrante | Caso TestLink | Clase Java | Flujo | Entorno |
|---|---|---|---|---|
| Juan Claros | RU-50 | `juan/RU50AyudaYPrivacidadTest` | F1 | Producción (solo lee) |
| Juan Claros | RU-51 | `juan/RU51SitioDesdeCelularTest` | F1 | Producción (solo lee) |
| Juan Claros | RU-56 | `juan/RU56ConductorDatosIncompletosTest` | F2 | Producción (crea y borra datos) |
| Juan Claros | RU-58 | `juan/RU58EditarNoticiaPublicadaTest` | F3 | Producción (crea y borra datos) |
| Juan Claros | RU-59 | `juan/RU59AccesoSuperAdminSinRolTest` | F4 | Producción (solo lee) |
| Nicole | RU-20 | `nicole/RU20DetalleDeLineaTest` | F1 | Producción (solo lee) |
| Nicole | RU-21 | `nicole/RU21FiltroPorTransporteTest` | F1 | Producción (solo lee) |
| Nicole | RU-78 | `nicole/RU78ReenviarInvitacionConductorTest` | F2 | Producción (crea y borra datos) |
| Nicole | RU-79 | `nicole/RU79OrganizacionNombreRepetidoTest` | F4 | Producción (crea y borra datos) |
| Nicole | RU-80 | `nicole/RU80TarifaPrecioNegativoTest` | F3 | Producción (no guarda cambios) |
| Franco Parra | RU-64 | `franco/RU64CaidaServicioSaldoTest` | F1 | Producción (solo lee) |
| Franco Parra | RU-65 | `franco/RU65NavegacionConTecladoTest` | F1 | Producción (solo lee) |
| Franco Parra | RU-69 | `franco/RU69VehiculoDuplicadoTest` | F2 | Local (crea datos) |
| Franco Parra | RU-71 | `franco/RU71ParadaSigueCerradaTest` | F3 | Local (crea datos) |
| Franco Parra | RU-73 | `franco/RU73BorradorNoPublicoTest` | F3 | Local (crea datos) |
| Alan Maldonado | RU-7 | `alan/RU07ConsultarSaldoTest` | F1 | Producción (solo lee; requiere `SALDO_CI` y `SALDO_FECHA`) |
| Alan Maldonado | RU-11 | `alan/RU11RegistrarConductorAsignarTest` | F2 | Local (crea datos) |
| Alan Maldonado | RU-12 | `alan/RU12RestringirRutasFueraDeAlcanceTest` | F4 | Local (cambia un horario de prueba) |
| Alan Maldonado | RU-13 | `alan/RU13AlertaInhabilitaParadaTest` | F3 | Local (publica y finaliza una alerta) |
| Alan Maldonado | RU-14 | `alan/RU14IndicadoresExportarCsvTest` | F4 | Local (solo lee) |

### Notas de las pruebas de Nicole

- RU-20 y RU-21 eran casos manuales del sitio web: en TestLink se pasaron a *Automated*.
- RU-78, RU-79 y RU-80 son casos nuevos que toman la parte web de RU-26, RU-29 y RU-27
  (esos casos tienen pasos en la app del celular, que Selenium no puede automatizar).
- RU-20 compara horarios y tarifas con los datos del panel leyendo el mismo servicio (API).
  Por defecto usa `https://api.rutikalbolivia.com/api/v1` en producción y
  `http://localhost:8000/api/v1` en local; se cambia con `API_URL`.
- RU-78, RU-79 y RU-80 usan `RUTIKAL_ADMIN_CORREO` / `RUTIKAL_ADMIN_CLAVE` (super administrador).
- Defectos encontrados en producción (las pruebas solo piden que haya un mensaje, sin exigir su texto):
  - RU-79: el mensaje de nombre repetido sale en inglés ("The nombre has already been taken.").
  - RU-80: con precio -1 dice "El precio debe ser un número con hasta dos decimales."
    en vez de "El precio no puede ser negativo.".

### Notas de las pruebas de Franco

- RU-69, RU-71 y RU-73 crean datos: solo corren en el entorno local y se **omiten solas** si
  `base.url` apunta a producción.
- RU-69 registra dos conductores en `ATDD Org A` (otra: `RUTIKAL_ORGANIZACION`) y activa sus
  invitaciones con la API local (`API_URL`, por defecto `http://localhost:8000/api/v1`).
- RU-69 queda **en rojo a propósito** (ATDD): hoy el backend acepta la misma placa para dos
  conductores el mismo día. Pasará a verde cuando se implemente esa regla.

## Datos base del entorno local (pruebas de Alan)

Las pruebas RU-11 a RU-14 necesitan, en el entorno local, dos organizaciones con sus líneas, un horario,
una cuenta de administrador de organización con alcance, una cuenta de operador y una ruta piloto con
indicadores. `herramientas/alan/datos-base-local.py` los crea a través de la API (solo acepta `localhost`)
y guarda las cuentas en `.env`. Necesita en `.env` el super administrador de tu entorno local
(`RUTIKAL_ADMIN_CORREO` y `RUTIKAL_ADMIN_CLAVE`) y Docker con el contenedor `rutikal-qa-db-1`.

```powershell
python herramientas/alan/datos-base-local.py
mvn clean test "-Dtest=**/alan/*Test"
```

## Problemas frecuentes

| Síntoma | Solución |
|---|---|
| `web-builder` termina con `env: can't execute 'bash'` (Windows) | Git convirtió `web-app/docker/entrypoint.sh` a CRLF. En `web-app/`: `git config core.autocrlf input`, borrar `docker/entrypoint.sh`, `git checkout -- docker/entrypoint.sh` y otra vez `docker compose up -d --build`. |
