package bo.rutikal.atdd.alan;

import bo.rutikal.atdd.base.PruebaAceptacionBase;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.annotations.Test;

/****************************************/
// Historia de usuario: Como super administrador u operador quiero consultar los
//   indicadores de las rutas piloto por franja y exportarlos en CSV, para analizar
//   el servicio fuera del panel.
//
// Caso de prueba (TestLink): RU-14 · Consultar y exportar indicadores en CSV (v2)
// Requerimiento: RF-A09 – Consultar los indicadores (tiempo de viaje, demanda y ocupación)
//   con las franjas críticas resaltadas, y exportarlos en CSV por un rango de hasta 31 días.
//   RF-OP03 – Consultar los indicadores de las rutas piloto por franja de 15 minutos y
//   exportarlos en CSV. RNF-11 – Granularidad de indicadores: franjas de 15 minutos,
//   disponibles a más tardar 30 minutos después del cierre de la franja.
// Flujo: F4 · Plataforma y accesos (panel web)
//
// Pre-condiciones:
//   - Cuenta de super administrador (RUTIKAL_ADMIN_*) y de operador (RUTIKAL_OPERADOR_*).
//   - Indicadores ya calculados de una ruta piloto para el día de ayer.
//
// Paso 1. Iniciar sesión con el super administrador. -> El panel muestra sus secciones.
// Paso 2. Ir a Indicadores y elegir una ruta piloto y un día. -> Se muestran el tiempo de
//         viaje, la demanda y la ocupación en franjas de 15 minutos.
// Paso 3. Revisar las franjas resaltadas. -> Las franjas sobre el percentil 75 aparecen
//         marcadas como críticas.
// Paso 4. Exportar a CSV un rango de 31 días. -> Se descarga un CSV de ese rango.
// Paso 5. Intentar exportar un rango de 32 días. -> No deja exportar y explica el límite.
// Paso 6. Cerrar sesión e iniciar sesión con el operador. -> El panel muestra sus secciones.
// Paso 7. Ir a Indicadores y elegir una ruta piloto y un día. -> Se muestran los
//         indicadores en franjas de 15 minutos.
// Paso 8. Exportar a CSV los indicadores de ese día. -> Se descarga un CSV con el tiempo
//         de viaje, la demanda y la ocupación por franja de ese día.
// Paso 9. Esperar el cierre de la franja en curso y recargar hasta que aparezcan sus datos.
//         -> Aparecen como máximo 30 minutos después.          [manual: reloj, hasta 30 min]
//
// DEFECTO A REGISTRAR · RU-14 v2 · Pasos 4 y 5 · Failed: Indicadores solo tiene el campo
//   «Día» y «Exportar CSV» descarga ese único día; no hay forma de elegir un rango, así que
//   no se puede exportar 31 días ni se muestra el límite al pedir 32 (RF-A09). Además, la
//   API GET /indicadores/exportar no rechaza más de 31 días: recorta el rango en silencio.
//   Registrar en Mantis y anotar aquí su número.
//   Mientras el defecto esté abierto, los pasos 4 y 5 verifican que SIGUE reproduciéndose.
//   Cuando se corrija, esta prueba fallará con un aviso: hay que cerrar el bug y escribir
//   los pasos 4 y 5 con el criterio de aceptación (comentado abajo).
/****************************************/
// Ejecutar: mvn clean test -Dtest=RU14IndicadoresExportarCsvTest
// Solo lee. Entorno local con indicadores cargados (datos-base-local.py). Usar Chrome
// local (sin -Dremote.url): el CSV se descarga en esta computadora.

public class RU14IndicadoresExportarCsvTest extends PruebaAceptacionBase {

    private static final List<String> SOLO_SUPER_ADMIN =
            List.of("/admin/organizaciones", "/admin/usuarios", "/admin/roles", "/admin/auditoria");
    private static final List<String> GRAFICOS = List.of(
            "Tiempo de viaje promedio por tramo",
            "Demanda: personas esperando en paradas con cámara",
            "Ocupación estimada de los vehículos");

    private Path descargas;

    @Override
    protected void configurarNavegador(ChromeOptions opciones) {
        try {
            descargas = Files.createTempDirectory("rutikal-ru14-");
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo crear la carpeta de descargas", e);
        }
        opciones.setExperimentalOption("prefs", Map.of(
                "download.default_directory", descargas.toAbsolutePath().toString(),
                "download.prompt_for_download", false));
    }

    private long seccionesDeSuperAdmin() {
        espera.until(d -> d.findElements(By.xpath("//a[contains(@href,'/admin/')]"))
                .stream().anyMatch(WebElement::isDisplayed));
        return SOLO_SUPER_ADMIN.stream()
                .filter(ruta -> !driver.findElements(By.cssSelector("a[href^='" + ruta + "']")).isEmpty())
                .count();
    }

    /** Abre Indicadores con la primera ruta piloto y el día indicado; espera los gráficos. */
    private void consultarIndicadores(String dia) {
        abrir("/admin/indicadores");
        visible(By.xpath("//label[span[normalize-space()='Ruta piloto']]/select/option"));
        escribirValor(visible(By.cssSelector("input[type='date']")), dia);
        for (String grafico : GRAFICOS) {
            espera.until(ExpectedConditions.presenceOfNestedElementLocatedBy(
                    By.cssSelector("svg[aria-label='" + grafico + "']"), By.tagName("rect")));
        }
    }

    /** Barras de un gráfico: cuántas hay y cuántas están marcadas como críticas (magenta). */
    private long[] barras(String grafico) {
        List<WebElement> rects = driver.findElements(By.cssSelector("svg[aria-label='" + grafico + "'] rect"));
        long criticas = rects.stream().filter(r -> r.getAttribute("fill").contains("magenta")).count();
        return new long[] {rects.size(), criticas};
    }

    /** Minutos entre la primera y la segunda franja del gráfico (texto «HH:MM: …» de cada barra). */
    private long minutosEntreFranjas(String grafico) {
        List<WebElement> titulos = driver.findElements(By.cssSelector("svg[aria-label='" + grafico + "'] g > title"));
        String js = "return arguments[0].textContent;";
        LocalTime primera = LocalTime.parse(((String) ((JavascriptExecutor) driver).executeScript(js, titulos.get(0))).substring(0, 5));
        LocalTime segunda = LocalTime.parse(((String) ((JavascriptExecutor) driver).executeScript(js, titulos.get(1))).substring(0, 5));
        return Duration.between(primera, segunda).toMinutes();
    }

    private void cerrarSesion() {
        driver.manage().deleteAllCookies();
        ((JavascriptExecutor) driver).executeScript("window.localStorage.clear(); window.sessionStorage.clear();");
    }

    private List<String> esperarCsv() {
        Path csv = new WebDriverWait(driver, Duration.ofSeconds(15)).until(d -> {
            try (Stream<Path> archivos = Files.list(descargas)) {
                return archivos.filter(a -> a.toString().endsWith(".csv")).findFirst().orElse(null);
            } catch (IOException e) {
                return null;
            }
        });
        try {
            return Files.readAllLines(csv, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo leer el CSV descargado", e);
        }
    }

    @Test
    public void consultaLasFranjasCriticasYExportaElCsv() {

        /********** 1. Preparación de la prueba **********/
        String ayer = LocalDate.now(ZoneId.of("America/La_Paz")).minusDays(1).toString();

        /********** 2. Lógica de la prueba **********/
        // Paso 1: sesión del super administrador.
        iniciarSesionComo("admin");
        abrir("/admin");
        long seccionesSuperAdmin = seccionesDeSuperAdmin();

        // Paso 2: Indicadores de una ruta piloto en un día.
        consultarIndicadores(ayer);
        long minutosFranja = minutosEntreFranjas(GRAFICOS.get(0));

        // Paso 3: franjas críticas (sobre el percentil 75) en cada gráfico.
        long[] tiempo = barras(GRAFICOS.get(0));
        long[] demanda = barras(GRAFICOS.get(1));
        long[] ocupacion = barras(GRAFICOS.get(2));

        // Paso 4 y 5: exportar un rango de 31 y de 32 días.
        // DEFECTO A REGISTRAR: no hay campos para elegir el rango, solo el «Día».
        long camposDeFecha = driver.findElements(By.cssSelector("input[type='date']")).size();
        boolean hayCampoHasta = !driver.findElements(By.xpath("//span[contains(@class,'field-label')][contains(., 'Hasta') or contains(., 'Desde')]")).isEmpty();

        // Paso 6: cerrar sesión y entrar como operador.
        cerrarSesion();
        iniciarSesionComo("operador");
        abrir("/admin");
        long seccionesAjenas = seccionesDeSuperAdmin();

        // Paso 7: Indicadores como operador.
        consultarIndicadores(ayer);
        long barrasOperador = barras(GRAFICOS.get(0))[0];

        // Paso 8: exportar el CSV de ese día.
        clicable(boton("Exportar CSV")).click();
        List<String> csv = esperarCsv();
        String encabezado = csv.isEmpty() ? "" : csv.get(0);
        List<String> filas = csv.stream().skip(1).filter(linea -> !linea.isBlank()).toList();

        /********** 3. Verificación del resultado esperado (Assert) **********/
        Assert.assertEquals(seccionesSuperAdmin, (long) SOLO_SUPER_ADMIN.size(), "Paso 1: el super administrador no ve sus secciones");
        Assert.assertEquals(minutosFranja, 15L, "Paso 2: las franjas no son de 15 minutos");
        for (long[] grafico : List.of(tiempo, demanda, ocupacion)) {
            Assert.assertTrue(grafico[0] > 0, "Paso 2: un gráfico no muestra franjas");
            Assert.assertTrue(grafico[1] > 0 && grafico[1] < grafico[0],
                    "Paso 3: las franjas críticas no están marcadas (" + grafico[1] + " de " + grafico[0] + ")");
        }
        // Pasos 4 y 5 · Criterio de aceptación (activar cuando se corrija el defecto):
        //   elegir Desde y Hasta con 31 días -> Exportar CSV -> el archivo trae las franjas
        //   de los 31 días; con 32 días -> no exporta y muestra el límite de 31 días.
        //
        // Defecto: se comprueba que se sigue reproduciendo tal como se registró.
        Assert.assertEquals(camposDeFecha, 1L,
                "El defecto de RU-14 ya no se reproduce (hay más de un campo de fecha): "
                        + "ciérralo en Mantis y escribe los pasos 4 y 5 con el criterio de aceptación");
        Assert.assertFalse(hayCampoHasta,
                "El defecto de RU-14 ya no se reproduce (hay campos Desde/Hasta): "
                        + "ciérralo en Mantis y escribe los pasos 4 y 5 con el criterio de aceptación");
        Assert.assertEquals(seccionesAjenas, 0L, "Paso 6: el operador ve secciones del super administrador");
        Assert.assertTrue(barrasOperador > 0, "Paso 7: el operador no ve los indicadores");
        Assert.assertTrue(encabezado.contains("tiempo_viaje_s") && encabezado.contains("demanda")
                && encabezado.contains("ocupacion_pct") && encabezado.contains("franja_inicio"),
                "Paso 8: el CSV no tiene las columnas esperadas: " + encabezado);
        Assert.assertFalse(filas.isEmpty(), "Paso 8: el CSV no tiene franjas");
    }
}
