package bo.rutikal.atdd.alan;

import bo.rutikal.atdd.base.PruebaAceptacionBase;
import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.Assert;
import org.testng.SkipException;
import org.testng.annotations.Test;

/****************************************/
// Historia de usuario: Como operador quiero publicar una alerta de cierre que inhabilite
//   una parada mientras esté vigente, para que el pasajero se entere y no la use.
//
// Caso de prueba (TestLink): RU-13 · Crear una alerta de servicio que inhabilita una parada (v3)
// Requerimiento: RF-OP01 – Crear y retirar alertas de servicio con tipo, severidad,
//   vigencia y rutas o paradas afectadas; mientras la alerta está vigente, esas rutas y
//   paradas se muestran inhabilitadas. RF-P11 – Consultar las alertas de servicio vigentes.
// Flujo: F3 · Catálogo y comunicación (panel web y sitio público)
//
// Pre-condiciones:
//   - Tener una cuenta de operador (RUTIKAL_OPERADOR_*).
//   - Tener elegida una parada de PumaKatari (RUTIKAL_PARADA_PUMA) que ninguna otra
//     alerta vigente tenga inhabilitada (si no, la prueba se omite con un aviso).
//
// Paso 1. Iniciar sesión con la cuenta de operador. -> El panel muestra solo las
//         secciones permitidas para el rol de operador.
// Paso 2. Ir a Alertas operativas. -> Se muestra la lista de alertas operativas.
// Paso 3. Pulsar Nueva. -> Se abre el formulario de la alerta.
// Paso 4. Llenar una alerta de cierre con severidad alta, vigente por 2 horas desde
//         ahora, que afecte a la parada elegida. -> Los campos se validan sin errores.
// Paso 5. Guardar la alerta. -> La alerta aparece en la lista de alertas vigentes.
// Paso 6. Abrir la app Rutikal. -> Llega un aviso de alerta nueva.          [manual: app]
// Paso 7. Abrir la lista de alertas en la app. -> La alerta aparece.        [web: /avisos]
// Paso 8. Abrir en la app la parada afectada. -> Aparece inhabilitada.      [web: Impacto]
// Paso 9. En el panel, retirar la alerta. -> Ya no aparece entre las vigentes.
// Paso 10. Volver a abrir la parada en la app. -> Aparece habilitada.       [web: Impacto]
//
// Alcance de la automatización: Selenium maneja el navegador, no la app del teléfono.
//   Los pasos 6, 7, 8 y 10 se verifican en el equivalente web del mismo dato: la alerta
//   en «Alertas operativas» del sitio público (RF-P11) y la parada en «Paradas
//   inhabilitadas» de la vista Impacto del panel (RF-OP01). Lo que ve el pasajero en la
//   app (aviso, parada inhabilitada) sigue siendo una verificación manual.
// DEFECTO CONOCIDO · Mantis #29: en la app móvil, la línea con alerta de cierre vigente no
//   se muestra inhabilitada en su detalle y la tarjeta de la alerta no se abre. Afecta a
//   los pasos 6 a 8 en la app, no a la parte web que verifica esta prueba.
/****************************************/
// Ejecutar: mvn clean test -Dtest=RU13AlertaInhabilitaParadaTest
// Solo en el entorno local (publica y finaliza una alerta).

public class RU13AlertaInhabilitaParadaTest extends PruebaAceptacionBase {

    private static final List<String> SOLO_SUPER_ADMIN =
            List.of("/admin/organizaciones", "/admin/usuarios", "/admin/roles", "/admin/auditoria");
    private static final By VISTA_TABLERO = By.cssSelector("button[title='Alertas agrupadas por estado']");
    private static final By VISTA_IMPACTO = By.cssSelector("button[title='Qué líneas y paradas están inhabilitadas ahora']");

    private long seccionesDeSuperAdmin() {
        espera.until(d -> d.findElements(By.xpath("//a[contains(@href,'/admin/')]"))
                .stream().anyMatch(WebElement::isDisplayed));
        return SOLO_SUPER_ADMIN.stream()
                .filter(ruta -> !driver.findElements(By.cssSelector("a[href^='" + ruta + "']")).isEmpty())
                .count();
    }

    private static By alertaEnGrupo(String grupo, String titulo) {
        return By.xpath("//section[header/h2[normalize-space()='" + grupo + "']]//*[contains(text(), '" + titulo + "')]");
    }

    /** Cambia de vista solo si hace falta (un aviso emergente puede tapar el botón). */
    private void elegirVista(By vista) {
        WebElement boton = visible(vista);
        if (!"true".equals(boton.getAttribute("aria-pressed"))) {
            ((org.openqa.selenium.JavascriptExecutor) driver).executeScript("arguments[0].click();", boton);
        }
    }

    /** Paradas listadas en «Paradas inhabilitadas» de la vista Impacto. */
    private List<String> paradasInhabilitadas() {
        elegirVista(VISTA_IMPACTO);
        // Sin alertas activas, la vista Impacto solo muestra «Ninguna alerta activa…».
        espera.until(ExpectedConditions.or(
                ExpectedConditions.visibilityOfElementLocated(conTexto("Paradas inhabilitadas")),
                ExpectedConditions.visibilityOfElementLocated(conTexto("Ninguna alerta activa"))));
        return driver.findElements(By.xpath(
                        "//*[starts-with(normalize-space(), 'Paradas inhabilitadas (')]/ancestor::section[1]//li//span[contains(@class,'font-semibold')]"))
                .stream().map(WebElement::getText).toList();
    }

    @Test
    public void laAlertaVigenteInhabilitaLaParadaHastaRetirarla() {

        /********** 1. Preparación de la prueba **********/
        String parada = requerido("parada.puma", "RUTIKAL_PARADA_PUMA");
        String titulo = unico("ATDD cierre");

        /********** 2. Lógica de la prueba **********/
        // Paso 1: sesión del operador.
        iniciarSesionComo("operador");
        abrir("/admin");
        long seccionesAjenas = seccionesDeSuperAdmin();

        // Paso 2: Alertas operativas.
        abrir("/admin/alertas");
        visible(conTexto("Alertas operativas"));
        if (paradasInhabilitadas().contains(parada)) {
            throw new SkipException("Pre-condición: la parada " + parada
                    + " ya está inhabilitada por otra alerta vigente. Finalízala o elige otra parada.");
        }
        elegirVista(VISTA_TABLERO);

        // Paso 3: Nueva alerta.
        clicable(boton("Nueva alerta")).click();
        visible(By.id("alerta-titulo")).sendKeys(titulo);

        // Paso 4: cierre, severidad alta, 2 horas desde ahora, la parada elegida.
        driver.findElement(By.id("alerta-descripcion")).sendKeys("Prueba de aceptación RU-13: cierre temporal de la parada " + parada + ".");
        clicable(By.xpath("//button[@aria-pressed and .//span[normalize-space()='Cierre']]")).click();
        clicable(By.xpath("//button[@aria-pressed and normalize-space()='Alta']")).click();
        clicable(boton("Empieza ahora")).click();
        clicable(boton("2 horas")).click();
        visible(By.cssSelector("input[placeholder^='Buscar parada']")).sendKeys(parada);
        clicable(By.xpath("//label[.//span[normalize-space()='" + parada + "']]/input[@type='checkbox']")).click();
        boolean camposConError = !driver.findElements(By.cssSelector("[aria-invalid='true']")).isEmpty();
        String resumenImpacto = visible(conTexto("Inhabilitará")).getText();

        // Paso 5: publicar.
        clicable(boton("Publicar alerta")).click();
        espera.until(ExpectedConditions.invisibilityOfElementLocated(By.id("alerta-titulo")));
        elegirVista(VISTA_TABLERO);
        boolean vigenteTrasPublicar = !espera.until(ExpectedConditions
                .visibilityOfAllElementsLocatedBy(alertaEnGrupo("Activas ahora", titulo))).isEmpty();

        // Paso 8 (equivalente web): la parada aparece inhabilitada.
        List<String> inhabilitadasConAlerta = paradasInhabilitadas();

        // Paso 7 (equivalente web): la alerta aparece entre las vigentes del sitio público.
        String panel = driver.getWindowHandle();
        driver.switchTo().newWindow(org.openqa.selenium.WindowType.TAB);
        abrir("/avisos");
        boolean enAvisosPublicos = !espera.until(ExpectedConditions
                .visibilityOfAllElementsLocatedBy(By.xpath("//h2[contains(., '" + titulo + "')]"))).isEmpty();
        driver.close();
        driver.switchTo().window(panel);

        // Paso 9: retirar (finalizar) la alerta.
        elegirVista(VISTA_TABLERO);
        clicable(By.xpath("//section[header/h2[normalize-space()='Activas ahora']]//*[contains(text(), '" + titulo
                + "')]/ancestor::*[.//button[contains(., 'Finalizar')]][1]//button[contains(., 'Finalizar')]")).click();
        clicable(boton("Finalizar ahora")).click();
        visible(conTexto("Alerta finalizada"));
        espera.until(ExpectedConditions.invisibilityOfElementLocated(alertaEnGrupo("Activas ahora", titulo)));
        boolean vigenteTrasRetirar = !driver.findElements(alertaEnGrupo("Activas ahora", titulo)).isEmpty();

        // Paso 10 (equivalente web): la parada ya no aparece inhabilitada.
        List<String> inhabilitadasSinAlerta = paradasInhabilitadas();

        /********** 3. Verificación del resultado esperado (Assert) **********/
        Assert.assertEquals(seccionesAjenas, 0L, "Paso 1: el operador ve secciones del super administrador");
        Assert.assertFalse(camposConError, "Paso 4: el formulario marca campos con error");
        Assert.assertTrue(resumenImpacto.contains("1 parada"), "Paso 4: la alerta no afecta a la parada: " + resumenImpacto);
        Assert.assertTrue(vigenteTrasPublicar, "Paso 5: la alerta no aparece en Activas ahora");
        Assert.assertTrue(enAvisosPublicos, "Paso 7: la alerta no aparece en los avisos públicos");
        Assert.assertTrue(inhabilitadasConAlerta.contains(parada),
                "Paso 8: la parada " + parada + " no aparece inhabilitada: " + inhabilitadasConAlerta);
        Assert.assertFalse(vigenteTrasRetirar, "Paso 9: la alerta sigue en Activas ahora");
        Assert.assertFalse(inhabilitadasSinAlerta.contains(parada),
                "Paso 10: la parada " + parada + " sigue inhabilitada: " + inhabilitadasSinAlerta);
    }
}
