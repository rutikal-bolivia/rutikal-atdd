package bo.rutikal.atdd.diego;

import java.net.URI;
import java.time.Duration;
import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.annotations.Test;
import org.testng.asserts.SoftAssert;

/** RU-42, RF-A02. La ruta inactiva debe retirarse del catálogo y de la ficha pública. */
public class RU42DesactivarRutaTest extends AceptacionLocal {
    private static final By BUSCAR_CATALOGO = By.cssSelector("input[placeholder='Buscar línea, destino o corredor…']");
    private static final By BUSCAR_ADMIN = By.cssSelector("input[placeholder='Nombre, sentido o descripción…']");
    private static final By ACTIVA = By.xpath("//label[contains(.,'Activa')]/input[@type='checkbox']");
    private static final By GUARDADO = By.xpath("//*[normalize-space(.)='Datos guardados'"
            + " or normalize-space(.)='Línea actualizada' or normalize-space(.)='Ruta actualizada']");
    private static final Duration CARGA_CATALOGO = Duration.ofSeconds(100);

    @Test
    public void retiraDelCatalogoYDeLaFichaUnaRutaDesactivada() {
        // Preparación. Se usa una ruta QA activa, independiente de RU-41 e incluida en la exportación.
        String ruta = dato("PUBLICROUTENAME");
        String rutaPublica = "/lineas/" + dato("PUBLICROUTEID");
        By detalle = By.xpath("//a[normalize-space(.)='Detalle' and (@href='" + rutaPublica
                + "' or @href='" + rutaPublica + "/')]");
        By ficha = By.xpath("//h1[normalize-space(.)='" + ruta + "']");
        var verificacion = new SoftAssert();
        ChromeDriver visitante = nuevoNavegador();
        String editor = null;
        boolean restaurarEstado = false;

        try {
            // Lógica. El visitante abre el detalle desde el catálogo, antes de cualquier cambio administrativo.
            buscarEnCatalogo(visitante, ruta);
            var enlace = new WebDriverWait(visitante, CARGA_CATALOGO)
                    .until(ExpectedConditions.visibilityOfElementLocated(detalle));
            String urlFicha = enlace.getAttribute("href");
            Assert.assertEquals(URI.create(urlFicha).getAuthority(), URI.create(WEB).getAuthority());
            enlace.click();
            new WebDriverWait(visitante, Duration.ofSeconds(15))
                    .withMessage("Precondición: la ficha pública de la ruta activa debe mostrar su nombre.")
                    .until(ExpectedConditions.visibilityOfElementLocated(ficha));

            ingresar("ADMINEMAIL");
            abrir("/admin/rutas/");
            visible(BUSCAR_ADMIN).sendKeys(ruta);
            By enlaceEditor = By.xpath("//article[.//*[normalize-space(.)='" + ruta
                    + "']]//a[@title='Editar línea']");
            editor = new WebDriverWait(driver, CARGA_CATALOGO)
                    .until(ExpectedConditions.visibilityOfElementLocated(enlaceEditor)).getAttribute("href");
            Assert.assertEquals(URI.create(editor).getAuthority(), URI.create(WEB).getAuthority());
            driver.get(editor);
            Assert.assertTrue(visible(ACTIVA).isSelected(), "La ruta QA debe estar activa antes de desactivarla.");
            restaurarEstado = true;
            visible(ACTIVA).click();
            visible(boton("Guardar datos")).click();
            visible(GUARDADO);
            driver.navigate().refresh();
            Assert.assertFalse(visible(ACTIVA).isSelected(), "El estado inactivo debe persistir al recargar.");

            // Verificación. La misma sesión de visitante comprueba el catálogo y vuelve a la URL guardada.
            buscarEnCatalogo(visitante, ruta);
            By sinResultados = By.xpath("//h2[normalize-space(.)='No encontramos líneas con esos filtros']");
            new WebDriverWait(visitante, CARGA_CATALOGO).until(navegador ->
                    estaVisible(navegador, sinResultados) || estaVisible(navegador, detalle));
            verificacion.assertFalse(estaVisible(visitante, detalle), "El catálogo conserva la ruta inactiva.");

            visitante.get(urlFicha);
            By fichaNoDisponible = By.xpath("//*[normalize-space(.)='No se encontró la línea solicitada.'"
                    + " or normalize-space(.)='404' or normalize-space(.)='410']");
            new WebDriverWait(visitante, Duration.ofSeconds(15))
                    .until(navegador -> estaVisible(navegador, ficha) || estaVisible(navegador, fichaNoDisponible));
            verificacion.assertFalse(estaVisible(visitante, ficha),
                    "La ficha directa sigue mostrando la ruta inactiva a un visitante (#33).");
            verificacion.assertAll();
        } finally {
            try {
                if (restaurarEstado) {
                    driver.get(editor);
                    if (!visible(ACTIVA).isSelected()) {
                        visible(ACTIVA).click();
                        visible(boton("Guardar datos")).click();
                        visible(GUARDADO);
                    }
                }
            } finally {
                visitante.quit();
            }
        }
    }

    private void buscarEnCatalogo(WebDriver visitante, String ruta) {
        visitante.get(WEB + "/");
        new WebDriverWait(visitante, Duration.ofSeconds(15))
                .until(ExpectedConditions.elementToBeClickable(By.linkText("Líneas"))).click();
        var buscador = new WebDriverWait(visitante, CARGA_CATALOGO)
                .until(ExpectedConditions.elementToBeClickable(BUSCAR_CATALOGO));
        buscador.sendKeys(Keys.chord(Keys.CONTROL, "a"), ruta);
    }
}
