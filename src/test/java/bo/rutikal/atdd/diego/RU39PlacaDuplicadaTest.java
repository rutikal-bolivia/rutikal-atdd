package bo.rutikal.atdd.diego;

import java.util.Locale;
import org.openqa.selenium.By;
import org.openqa.selenium.support.ui.Select;
import org.testng.Assert;
import org.testng.annotations.Test;

/**
 * RU-39, RF-O03. Crear un vehículo local y repetir el alta con la placa original
 * y un código distinto. Se espera el rechazo de la segunda alta y una sola fila.
 */
public class RU39PlacaDuplicadaTest extends AceptacionLocal {
    @Test
    public void impideRegistrarDosVehiculosConLaMismaPlaca() {
        // Arrange — Preparación.
        String semilla = dato("SUFFIX").substring(0, 5).toUpperCase(Locale.ROOT);
        String placa = "QA" + semilla;
        ingresar("ADMINEMAIL");
        abrir("/admin/vehiculos/");

        // Act — Lógica.
        abrirFormulario("DQA-A-" + semilla, placa);
        visible(boton("Guardar")).click();
        visible(By.xpath("//*[normalize-space(.)='Vehículo registrado']"));
        driver.findElement(By.tagName("body")).sendKeys(org.openqa.selenium.Keys.ESCAPE);
        espera.until(org.openqa.selenium.support.ui.ExpectedConditions.invisibilityOfElementLocated(By.xpath("//*[normalize-space(.)='Vehículo registrado']")));
        abrirFormulario("DQA-B-" + semilla, placa);
        visible(boton("Guardar")).click();
        String respuesta = espera.until(d -> {
            String texto = d.findElement(By.tagName("body")).getText();
            String contenido = texto.toLowerCase(Locale.ROOT);
            return (contenido.contains("placa") && (contenido.contains("ya") || contenido.contains("duplic")))
                    || texto.contains("Vehículo registrado") ? texto : null;
        });
        long filas = driver.findElements(By.xpath("//tr[.//td[normalize-space(.)='" + placa + "']]")).size();

        // Assert — Verificación.
        Assert.assertFalse(respuesta.contains("Vehículo registrado"), "El segundo registro debe rechazarse.");
        Assert.assertTrue(respuesta.toLowerCase(Locale.ROOT).contains("placa"));
        Assert.assertEquals(filas, 1L, "Debe haber una sola fila con la placa.");
    }

    private void abrirFormulario(String codigo, String placa) {
        espera.until(org.openqa.selenium.support.ui.ExpectedConditions.elementToBeClickable(boton("Nuevo vehículo"))).click();
        new Select(visible(By.xpath("//label[.//span[normalize-space(.)='Ruta piloto']]/select")))
                .selectByValue(dato("ROUTEID"));
        visible(By.cssSelector("input[placeholder='PK-ACH-01']")).sendKeys(codigo);
        visible(By.xpath("//label[.//span[normalize-space(.)='Placa (opcional)']]/input")).sendKeys(placa);
        var capacidad = visible(By.xpath("//label[.//span[normalize-space(.)='Capacidad (personas)']]/input"));
        capacidad.clear();
        capacidad.sendKeys("35");
        var activo = visible(By.xpath("//label[contains(.,'Activo (sus posiciones')]/input"));
        if (!activo.isSelected()) activo.click();
    }
}
