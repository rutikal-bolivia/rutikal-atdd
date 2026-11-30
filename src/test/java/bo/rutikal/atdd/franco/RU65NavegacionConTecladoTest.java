package bo.rutikal.atdd.franco;

import bo.rutikal.atdd.base.PruebaAceptacionBase;
import java.time.Duration;
import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.annotations.Test;

/****************************************/
// Historia de usuario: Como pasajero que navega solo con el teclado quiero llegar
//   al detalle de una línea sin usar el mouse, para consultar el sitio con autonomía.
//
// Caso de prueba (TestLink): RU-65 · Navegar hasta el detalle de una línea usando solo el teclado
// Flujo: F1 · Consulta pública (sitio web)
//
// Paso 1. Ingresar a /lineas y esperar a que aparezcan las tarjetas de línea
// Paso 2. Presionar Tab varias veces hasta que el foco llegue al enlace «Detalle» de una línea
// Paso 3. Presionar Enter sobre ese enlace
//
// Resultado esperado: el foco llega al enlace «Detalle» solo con Tab, Enter abre el
//   detalle de esa línea (su dirección /lineas/...) y se ve su nombre como título.
//   En ningún momento se usa el mouse.
/****************************************/
// Ejecutar: mvn clean test -Dtest=RU65NavegacionConTecladoTest -Dbase.url=https://rutikalbolivia.com

public class RU65NavegacionConTecladoTest extends PruebaAceptacionBase {

    /** Tope de pulsaciones: si el enlace no llega antes, no es accesible con teclado. */
    private static final int MAXIMO_DE_TABS = 80;

    /** Enlaces «Detalle» de las tarjetas del catálogo «Elige una línea para conocerla mejor». */
    private static final By ENLACES_DETALLE = By.xpath(
            "//section[@aria-labelledby='line-list-title']//article//a[contains(@href, '/lineas/')]");

    @Test
    public void llegaAlDetalleDeUnaLineaSoloConElTeclado() {

        /********** 1. Preparación de la prueba **********/
        abrir("/lineas");
        visible(ENLACES_DETALLE);

        /********** 2. Lógica de la prueba **********/
        WebElement enlace = tabularHastaUnEnlaceDetalle();
        String destino = null;
        String nombreLinea = null;
        if (enlace != null) {
            destino = sinBarraFinal(enlace.getDomAttribute("href"));
            nombreLinea = enlace.findElement(By.xpath("ancestor::article//h3")).getText();
            driver.switchTo().activeElement().sendKeys(Keys.ENTER);
        }

        /********** 3. Verificación del resultado esperado (Assert) **********/
        Assert.assertNotNull(enlace, "Tras " + MAXIMO_DE_TABS + " pulsaciones de Tab el foco no llegó a "
                + "ningún enlace «Detalle»: el enlace no es accesible con teclado");
        String esperado = destino;
        new WebDriverWait(driver, Duration.ofSeconds(15))
                .withMessage("Enter debía abrir el detalle " + destino)
                .until(d -> sinBarraFinal(d.getCurrentUrl()).endsWith(esperado));
        WebElement titulo = visible(By.tagName("h1"));
        Assert.assertEquals(titulo.getText().trim(), nombreLinea,
                "El título del detalle no es el nombre de la línea elegida");
    }

    /**
     * Presiona Tab sobre el elemento que tiene el foco hasta que el foco cae en un
     * enlace «Detalle» de una línea. Devuelve ese enlace o null si se agota el tope.
     */
    private WebElement tabularHastaUnEnlaceDetalle() {
        for (int pulsacion = 0; pulsacion < MAXIMO_DE_TABS; pulsacion++) {
            driver.switchTo().activeElement().sendKeys(Keys.TAB);
            WebElement enfocado = driver.switchTo().activeElement();
            if (esEnlaceDetalle(enfocado)) {
                return enfocado;
            }
        }
        return null;
    }

    private static boolean esEnlaceDetalle(WebElement elemento) {
        String href = elemento.getDomAttribute("href");
        return "a".equalsIgnoreCase(elemento.getTagName())
                && href != null && href.contains("/lineas/")
                && elemento.getText().contains("Detalle");
    }

    /** El sitio usa barra final (/lineas/12/): se compara sin ella. */
    private static String sinBarraFinal(String url) {
        return url == null ? null : url.replaceAll("/+$", "");
    }
}
