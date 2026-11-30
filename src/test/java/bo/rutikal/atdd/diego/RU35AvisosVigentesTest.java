package bo.rutikal.atdd.diego;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.Assert;
import org.testng.annotations.Test;

/** RU-35, RF-P11 y RF-P16. Consultar avisos públicos como pasajero. */
public class RU35AvisosVigentesTest extends AceptacionLocal {
    private static final By TITULOS = By.cssSelector("a[href*='/avisos/'] h2, a[href*='/avisos/'] h3");
    private static final By SIGUIENTE = By.xpath(
            "//*[self::a or self::button][@rel='next' or @aria-label='Siguiente'"
            + " or @aria-label='Página siguiente' or normalize-space(.)='Siguiente'"
            + " or normalize-space(.)='Cargar más' or normalize-space(.)='Más noticias']");

    @Test
    public void muestraAvisosVigentesYPermiteConsultarNoticiasPosteriores() {
        // Preparación. Hay al menos 50 noticias publicadas más recientes que la noticia objetivo.
        By noticiaReciente = titulo(dato("NEWS"));
        By noticiaPosterior = titulo(dato("OLDERNEWS"));
        By alertaVigente = texto(dato("ACTIVEALERT"));
        By alertaFinalizada = texto(dato("EXPIREDALERT"));

        // Lógica. Un visitante compara las alertas y avanza en la lista únicamente con controles del sitio.
        abrir("/");
        visible(By.linkText("Avisos")).click();
        visible(boton("Alertas operativas")).click();
        Assert.assertTrue(visible(alertaVigente).isDisplayed());
        Assert.assertFalse(estaVisible(alertaFinalizada), "Una alerta finalizada figura entre las vigentes.");

        visible(boton("Noticias")).click();
        Assert.assertTrue(visible(noticiaReciente).isDisplayed(), "La primera noticia publicada debe aparecer.");
        while (!estaVisible(noticiaPosterior)) {
            WebElement siguiente = driver.findElements(SIGUIENTE).stream()
                    .filter(elemento -> elemento.isDisplayed() && elemento.isEnabled()
                            && !"true".equals(elemento.getDomAttribute("aria-disabled")))
                    .findFirst().orElse(null);
            Assert.assertNotNull(siguiente, "La noticia publicada fuera de las primeras 50 no aparece "
                    + "y Avisos no ofrece un control para consultar más noticias.");
            var titulosPrevios = driver.findElements(TITULOS).stream().map(WebElement::getText).toList();
            siguiente.click();
            espera.until(navegador -> {
                var titulos = navegador.findElements(TITULOS).stream().map(WebElement::getText).toList();
                return !titulos.isEmpty() && !titulos.equals(titulosPrevios);
            });
            if (!driver.findElements(TITULOS).stream().map(WebElement::getText)
                    .anyMatch(titulo -> !titulosPrevios.contains(titulo))) {
                Assert.fail("El control de Avisos no mostró noticias adicionales.");
            }
        }

        // Verificación. La noticia que quedó fuera del primer lote es visible para el visitante.
        espera.until(ExpectedConditions.visibilityOfElementLocated(noticiaPosterior));
    }

    private By titulo(String titulo) {
        return By.xpath("//*[self::h2 or self::h3][normalize-space(.)='" + titulo + "']");
    }

    private By texto(String texto) {
        return By.xpath("//*[normalize-space(.)='" + texto + "']");
    }
}
