package bo.rutikal.atdd.franco;

import bo.rutikal.atdd.base.PruebaAceptacionBase;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.Assert;
import org.testng.SkipException;
import org.testng.annotations.Test;

/****************************************/
// Historia de usuario: Como operador quiero guardar una noticia como borrador para
//   terminarla después, sin que los pasajeros la vean antes de publicarla.
//
// Caso de prueba (TestLink): RU-73 · Guardar una noticia como borrador sin exponerla al público
// Flujo: F3 · Catálogo y comunicación (panel web y sitio público)
//
// Paso 1. Iniciar sesión como operador y abrir /admin/noticias
// Paso 2. Presionar «Nueva noticia», escribir título y contenido
// Paso 3. Elegir «Guardar como borrador» y presionar «Guardar borrador»
// Paso 4. Como pasajero (sin sesión), abrir /avisos y la pestaña «Noticias»
//
// Resultado esperado: el panel confirma «Guardada como borrador» y la noticia aparece
//   en «Borradores» (no en «Publicadas»); en la sección «Noticias» del sitio público
//   ese título no aparece.
/****************************************/
// Ejecutar (entorno local): mvn clean test -Dtest=RU73BorradorNoPublicoTest
//   Necesita RUTIKAL_OPERADOR_CORREO / RUTIKAL_OPERADOR_CLAVE.

public class RU73BorradorNoPublicoTest extends PruebaAceptacionBase {

    private static final By TITULO_NOTICIA = By.id("noticia-titulo");

    /** Clave donde el panel guarda la sesión (lib/api.ts del panel web). */
    private static final String CLAVE_SESION = "rutikal_token";

    /** La pestaña «Noticias» terminó de cargar: hay tarjetas de noticia o el aviso de que no hay ninguna. */
    private static final By NOTICIAS_CARGADAS = By.xpath(
            "//a[starts-with(@href, '/avisos/') and (.//h2 or .//h3)]"
                    + " | //h3[normalize-space()='Sin noticias publicadas']");

    @Test
    public void elBorradorNoSeMuestraEnElSitioPublico() {

        /********** 1. Preparación de la prueba **********/
        exigirEntornoLocal();
        String titulo = unico("ATDD borrador");
        iniciarSesionComo("operador");
        abrir("/admin/noticias");

        /********** 2. Lógica de la prueba **********/
        clicable(boton("Nueva noticia")).click();
        visible(TITULO_NOTICIA).sendKeys(titulo);
        driver.findElement(By.id("noticia-contenido"))
                .sendKeys("Prueba de aceptación RU-73: este borrador no debe verse en el sitio público.");
        WebElement modoBorrador = clicable(
                By.xpath("//button[@aria-pressed and contains(normalize-space(.), 'Guardar como borrador')]"));
        modoBorrador.click();
        espera.until(ExpectedConditions.attributeToBe(modoBorrador, "aria-pressed", "true"));
        driver.findElement(boton("Guardar borrador")).click();
        visible(conTexto("Guardada como borrador"));
        espera.until(ExpectedConditions.invisibilityOfElementLocated(TITULO_NOTICIA));

        /********** 3. Verificación del resultado esperado (Assert) **********/
        Assert.assertTrue(visible(noticiaEnGrupo("Borradores", titulo)).isDisplayed(),
                "La noticia debía aparecer en «Borradores»");
        Assert.assertTrue(driver.findElements(noticiaEnGrupo("Publicadas", titulo)).isEmpty(),
                "Un borrador no debía aparecer en «Publicadas»");

        // El pasajero no tiene sesión: se cierra la del operador antes de ir al sitio público.
        ((JavascriptExecutor) driver).executeScript("window.localStorage.removeItem(arguments[0]);", CLAVE_SESION);
        abrir("/avisos");
        clicable(By.xpath("//button[normalize-space()='Noticias']")).click();
        visible(NOTICIAS_CARGADAS);
        Assert.assertTrue(driver.findElements(conTexto(titulo)).isEmpty(),
                "El borrador «" + titulo + "» quedó expuesto en la sección «Noticias» del sitio público");
    }

    private static By noticiaEnGrupo(String grupo, String titulo) {
        return By.xpath("//section[header/h2[normalize-space()='" + grupo + "']]"
                + "//h3[normalize-space()='" + titulo + "']");
    }

    /** Esta prueba crea noticias: nunca contra producción. */
    private void exigirEntornoLocal() {
        if (baseUrl.contains("rutikalbolivia.com")) {
            throw new SkipException("RU-73 crea datos: solo se ejecuta en el entorno local");
        }
    }
}
