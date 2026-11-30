package bo.rutikal.atdd.diego;

import org.openqa.selenium.By;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.Assert;
import org.testng.annotations.Test;

/**
 * RU-38, RF-O06 y RNF-13. Acceder con el administrador de una organización de QA.
 * Se espera ver su conductor de prueba y que se deniegue la sección reservada
 * a administración general. La secuencia usa exclusivamente usuarios sintéticos locales.
 */
public class RU38AlcanceOrganizacionTest extends AceptacionLocal {
    @Test
    public void limitaElPanelAlAlcanceDeLaOrganizacion() {
        // Arrange — Preparación.
        String propio = dato("NAMEA");
        String ajeno = dato("NAMEB");
        ingresar("ORGEMAIL");

        // Act — Lógica.
        abrir("/admin/conductores/");
        boolean veAlPropio = visible(By.xpath("//td[contains(normalize-space(.), '" + propio + "')]")).isDisplayed();
        boolean veAlAjeno = driver.findElements(By.xpath("//td[contains(normalize-space(.), '" + ajeno + "')]"))
                .stream().anyMatch(e -> e.isDisplayed());
        abrir("/admin/vehiculos/");
        espera.until(ExpectedConditions.urlMatches(java.util.regex.Pattern.quote(WEB) + "/(?:admin|perfil)/?(?:[?#].*)?$"));

        // Assert — Verificación.
        Assert.assertTrue(veAlPropio);
        Assert.assertFalse(veAlAjeno);
        Assert.assertFalse(driver.getCurrentUrl().contains("/vehiculos"));
    }
}
