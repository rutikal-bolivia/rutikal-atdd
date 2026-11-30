package bo.rutikal.atdd.diego;

import org.openqa.selenium.By;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.annotations.Test;
import org.testng.asserts.SoftAssert;

/**
 * RU-34, RF-P17. Abrir Consultar saldo y probar carnet vacío, letras y fecha futura.
 * Se espera un mensaje de campo, sin tarjetas, para cada dato inválido.
 * El subescenario carnet inexistente requiere billetaje QA. La URL oficial se bloquea
 * en el navegador para que ninguna solicitud de prueba llegue a producción.
 */
public class RU34CarnetInvalidoTest extends AceptacionLocal {
    @Test
    public void validaLosDatosAntesDeConsultarElSaldo() {
        // Arrange — Preparación.
        abrir("/consultar-saldo/");
        var carnet = visible(By.id("ci"));
        var fecha = visible(By.id("fn"));
        var consulta = boton("Consultar");
        var assertions = new SoftAssert();

        // Act — Lógica.
        fecha("2000-05-15");
        visible(consulta).click();
        String errorVacio = visible(By.id("ci-error")).getText();
        carnet.sendKeys("ABCD");
        driver.manage().logs().get("performance");
        visible(consulta).click();
        espera.until(d -> !d.findElements(By.id("ci-error")).isEmpty()
                || d.getPageSource().contains("No se pudo consultar el saldo"));
        boolean intentoExterno = driver.manage().logs().get("performance").getAll().stream()
                .anyMatch(e -> e.getMessage().contains("Network.requestWillBeSent")
                        && e.getMessage().contains("cmisocket.miteleferico.bo"));
        boolean letrasInvalidas = "true".equals(carnet.getAttribute("aria-invalid"));
        carnet.clear();
        carnet.sendKeys("1234567");
        fecha("2099-12-31");
        visible(consulta).click();
        boolean futuraInvalida = !Boolean.TRUE.equals(driver.executeScript(
                "return arguments[0].validity.valid", fecha))
                || !driver.findElements(By.id("fn-error")).isEmpty();

        // Assert — Verificación.
        assertions.assertTrue(errorVacio.contains("Ingresa el número"));
        assertions.assertTrue(letrasInvalidas, "El carnet alfabético debe recibir un error de campo.");
        assertions.assertFalse(intentoExterno, "El carnet alfabético no debe iniciar una consulta.");
        assertions.assertTrue(futuraInvalida, "La fecha futura debe quedar inválida.");
        assertions.assertTrue(driver.findElements(By.xpath("//h2[contains(.,'encontrada')]")).isEmpty());
        assertions.assertAll();
    }
}
