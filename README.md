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
