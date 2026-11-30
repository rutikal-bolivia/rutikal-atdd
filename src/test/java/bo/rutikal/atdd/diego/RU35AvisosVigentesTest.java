package bo.rutikal.atdd.diego;

import org.openqa.selenium.By;
import org.testng.Assert;
import org.testng.annotations.Test;

/**
 * RU-35, RF-P16 y RF-OP02. Abrir el centro de avisos de QA y consultar las dos pestañas.
 * Se espera la alerta vigente y la noticia de prueba. La alerta finalizada no es vigente.
 */
public class RU35AvisosVigentesTest extends AceptacionLocal {
    @Test
    public void muestraLaNoticiaYLaAlertaVigentes() {
        // Arrange — Preparación.
        String alerta = dato("ACTIVEALERT");
        String terminada = dato("EXPIREDALERT");
        String noticia = dato("NEWS");

        // Act — Lógica.
        abrir("/avisos/");
        visible(boton("Alertas operativas")).click();
        boolean muestraActiva = visible(By.xpath("//*[normalize-space(.)='" + alerta + "']")).isDisplayed();
        boolean muestraTerminada = driver.findElements(By.xpath("//*[normalize-space(.)='" + terminada + "']"))
                .stream().anyMatch(e -> e.isDisplayed());
        visible(boton("Noticias")).click();
        boolean muestraNoticia = visible(By.xpath("//*[normalize-space(.)='" + noticia + "']")).isDisplayed();

        // Assert — Verificación.
        Assert.assertTrue(muestraActiva);
        Assert.assertFalse(muestraTerminada, "La lista de vigentes no debe incluir la alerta finalizada.");
        Assert.assertTrue(muestraNoticia);
    }
}
