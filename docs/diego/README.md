# Pruebas ATDD de Diego Coaquira

Las cinco pruebas de `bo.rutikal.atdd.diego` usan el proyecto Maven compartido con Java 17, Selenium 4.27 y TestNG 7.10. Cada método conserva sus bloques Arrange, Act y Assert. Los identificadores corresponden a los casos de TestLink.

| Caso | Clase Java | Proceso comprobado |
| --- | --- | --- |
| RU-34 | `RU34CarnetInvalidoTest` | Validar carnet vacío, carnet alfabético y fecha futura antes de consultar el saldo. |
| RU-35 | `RU35AvisosVigentesTest` | Mostrar la alerta vigente y la noticia publicada, y excluir la alerta vencida. |
| RU-38 | `RU38AlcanceOrganizacionTest` | Mostrar el conductor de la organización autorizada, excluir el ajeno y verificar el alcance de la vista de vehículos. |
| RU-39 | `RU39PlacaDuplicadaTest` | Rechazar la segunda alta con la misma placa y conservar un registro en el listado. |
| RU-42 | `RU42DesactivarRutaTest` | Abrir el editor de una línea recién creada, desactivarla y comprobar su retirada del catálogo activo. |

## Ejecución local

Se necesita JDK 17, Maven, Chrome y el backend Docker de QA local del proyecto `rutikal-fase0`. La web y la API elegidas deben usar esa base local. El candidato corregido usa la web en 3101 y la API en 8001. El entorno original usa 3100 y 8000.

Desde la raíz del repositorio, en PowerShell:

```powershell
.\scripts\diego\ejecutar-local.ps1
.\scripts\diego\ejecutar-local.ps1 -Tests RU35AvisosVigentesTest
.\scripts\diego\ejecutar-local.ps1 -Maven 'C:/herramientas/maven/bin/mvn.cmd' -ChromeDriver 'C:/herramientas/chromedriver.exe'
```

El script genera datos sintéticos en el contenedor local y entrega las variables `RUTIKAL_QA_*` al proceso Maven. Usa una base de QA desechable: se crean cuentas, organizaciones, alertas, una noticia y una ruta, y algunos escenarios modifican esos registros. Las credenciales se generan en cada corrida. Los reportes de Surefire y TestNG quedan en `target/surefire-reports/`. Si se usa Maven directamente, las clases de Diego se omiten cuando falta `rutikal.qa.web`. Los valores admitidos son `http://localhost:3100` y `http://localhost:3101`.

## Resultado archivado y cambios requeridos

El 30/11/2026, la corrida Maven/TestNG del candidato corregido registró **5 aprobadas, 0 fallos, 0 errores y 0 omitidas** en 56,873 s. Los cinco tiempos individuales promediaron 10,033 s. La corrida del entorno original registró 2 de 5 aprobadas. El candidato usó las revisiones locales web `55f783f` y API `5a63be8`.

| Caso | Dependencia del producto y alcance |
| --- | --- |
| RU-34 | La web debe rechazar el carnet alfabético antes de consultar al proveedor. Se validan al menos cuatro dígitos y un complemento opcional separado por un guion. La consulta de un carnet real sin tarjetas queda fuera del ATDD local. |
| RU-35 | Se requieren una noticia publicada y dos alertas con vigencias distintas. No se necesitó un cambio de producto para que pasara. |
| RU-38 | Se necesitan dos organizaciones y una cuenta de administración limitada a la suya. La cobertura corresponde al flujo implementado de conductores y vehículos. |
| RU-39 | La API debe validar la unicidad de la placa en alta y edición, y la web debe mostrar el error en el campo Placa. El candidato pasó con la validación de API. El índice único de respaldo se validó en SQLite y queda pendiente comprobar la migración con datos representativos en MySQL. |
| RU-42 | La web debe exportar el editor estático y pasarle el ID por consulta para admitir líneas creadas después del build. El catálogo debe excluir la línea inactiva. La ficha pública directa es un escenario adicional y queda fuera de esta aserción. |

Las correcciones pertenecen a la web y a la API del producto. La publicación de estas pruebas conserva el código de ambos productos y las pruebas y configuración compartida del equipo.
