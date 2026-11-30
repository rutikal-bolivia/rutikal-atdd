package bo.rutikal.atdd.juan;

import bo.rutikal.atdd.base.PruebaAceptacionBase;
import org.openqa.selenium.By;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.Assert;
import org.testng.annotations.Test;

/****************************************/
// Historia de usuario: Como pasajero quiero consultar la ayuda y la política de
//   privacidad en el sitio web para resolver mis dudas y saber cómo se usan mis datos.
//
// Caso de prueba (TestLink): RU-50 · Consultar la ayuda y la política de privacidad en el sitio web
// Requerimiento: RF-P16 – En el sitio web público, consultar la ayuda y la política de privacidad.
// Flujo: F1 · Consulta pública (sitio web)
//
// Paso 1. Abrir el navegador y entrar a rutikalbolivia.com.
//         -> Se muestra la página de inicio de Rutikal.
// Paso 2. Pulsar Ayuda en el menú superior.
//         -> Se abre la página de ayuda con su contenido.
// Paso 3. Bajar hasta el pie de la página y pulsar el enlace Política de privacidad.
//         -> Se abre la página con el texto de la política de privacidad.
// Paso 4. Pulsar el logo de Rutikal.
//         -> Se vuelve a la página de inicio.
/****************************************/
// Ejecutar: mvn clean test -Dtest=RU50AyudaYPrivacidadTest -Dbase.url=https://rutikalbolivia.com

public class RU50AyudaYPrivacidadTest extends PruebaAceptacionBase {

    @Test
    public void seConsultanLaAyudaYLaPoliticaDePrivacidad() {

        /********** 1. Preparación de la prueba **********/
        // Paso 1: abre la página de inicio y espera su título principal (<h1>).
        abrir("/");
        Assert.assertTrue(visible(By.tagName("h1")).isDisplayed(), "No cargó la página de inicio");

        /********** 2. Lógica de la prueba **********/
        // Paso 2: pulsa «Ayuda» en el menú superior (enlace dentro del <header>).
        clicable(By.xpath("//header//a[normalize-space()='Ayuda']")).click();
        // Espera a que la URL cambie a /ayuda (con o sin "/" final) y lee su título.
        espera.until(ExpectedConditions.urlMatches(".*/ayuda/?$"));
        String tituloAyuda = visible(By.tagName("h1")).getText();

        // Paso 3: baja al pie de página (<footer>) y pulsa «Política de privacidad».
        // Selenium hace scroll automáticamente hasta el enlace antes de pulsarlo.
        clicable(By.xpath("//footer//a[normalize-space()='Política de privacidad']")).click();
        espera.until(ExpectedConditions.urlMatches(".*/privacidad/?$"));
        String tituloPrivacidad = visible(By.tagName("h1")).getText();
        // Largo del texto de la página, para comprobar que trae contenido real.
        int largoPrivacidad = driver.findElement(By.tagName("main")).getText().length();

        // Paso 4: pulsa el logo de Rutikal del encabezado (enlace a "/" con aria-label).
        clicable(By.cssSelector("header a[href='/'][aria-label*='Rutikal']")).click();
        espera.until(ExpectedConditions.urlMatches("^https?://[^/]+/?$"));

        /********** 3. Verificación del resultado esperado (Assert) **********/
        // Paso 2: la página de ayuda tiene su título propio.
        Assert.assertTrue(tituloAyuda.toLowerCase().contains("ayudarte"),
                "La página de ayuda no muestra su contenido. Título: " + tituloAyuda);
        // Paso 3: la página de privacidad muestra su título y un texto extenso.
        Assert.assertTrue(tituloPrivacidad.toLowerCase().contains("política de privacidad"),
                "No se abrió la política de privacidad. Título: " + tituloPrivacidad);
        Assert.assertTrue(largoPrivacidad > 500,
                "La política de privacidad casi no tiene texto (" + largoPrivacidad + " caracteres)");
        // Paso 4: el logo devolvió a la página de inicio (URL raíz y su <h1> visible).
        Assert.assertTrue(visible(By.tagName("h1")).isDisplayed(), "No se volvió a la página de inicio");
    }
}
