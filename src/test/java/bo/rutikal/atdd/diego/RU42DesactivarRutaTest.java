package bo.rutikal.atdd.diego;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.openqa.selenium.By;
import org.testng.Assert;
import org.testng.annotations.Test;

/**
 * RU-42, RF-A02. Crear una ruta sintética activa como precondición de QA, verla
 * en el catálogo público, desactivarla como super administrador y verificar su retiro.
 */
public class RU42DesactivarRutaTest extends AceptacionLocal {
    @Test
    public void retiraDelCatalogoUnaRutaDesactivada() {
        // Arrange — Preparación.
        String ruta = dato("ROUTENAME");
        String buscar = API + "/rutas?activo=1&q=" + URLEncoder.encode(ruta, StandardCharsets.UTF_8);

        // Act — Lógica.
        abrir("/");
        boolean publicadaInicialmente = catalogoContiene(buscar, ruta);
        ingresar("ADMINEMAIL");
        abrir("/admin/rutas/");
        visible(By.cssSelector("input[placeholder='Nombre, sentido o descripción…']")).sendKeys(ruta);
        var editar = new org.openqa.selenium.support.ui.WebDriverWait(driver, java.time.Duration.ofSeconds(85)).until(
                org.openqa.selenium.support.ui.ExpectedConditions.visibilityOfElementLocated(
                        By.xpath("//article[.//*[normalize-space(.)='" + ruta + "']]//a[@title='Editar línea']")));
        String urlEditor = editar.getAttribute("href");
        Assert.assertNotNull(urlEditor, "La ruta recién registrada debe tener un editor.");
        driver.get(urlEditor);
        Number estadoEditor = (Number) driver.executeAsyncScript("""
            const done = arguments[arguments.length - 1];
            fetch(location.href, {method: 'HEAD'}).then(r => done(r.status));
            """);
        Assert.assertEquals(estadoEditor.intValue(), 200,
                "El editor debe responder al abrir una ruta de QA recién registrada.");
        var activo = visible(By.xpath("//label[contains(.,'Activa')]/input[@type='checkbox']"));
        if (activo.isSelected()) activo.click();
        visible(boton("Guardar datos")).click();
        visible(By.xpath("//*[normalize-space(.)='Datos guardados'"
                + " or normalize-space(.)='Línea actualizada' or normalize-space(.)='Ruta actualizada']"));
        abrir("/");
        boolean retiradaDelCatalogo = !catalogoContiene(buscar, ruta);

        // Assert — Verificación.
        Assert.assertTrue(publicadaInicialmente);
        Assert.assertTrue(retiradaDelCatalogo, "La API pública del catálogo debe excluir la ruta inactiva.");
    }

    private boolean catalogoContiene(String url, String nombre) {
        Object resultado = driver.executeAsyncScript("""
            const [url, nombre, done] = arguments;
            fetch(url, { headers: { Accept: 'application/json' } })
              .then(async (response) => {
                if (!response.ok) throw new Error('HTTP ' + response.status);
                const result = await response.json();
                return result.data.some(route => route.nombre === nombre);
              })
              .then(done, error => done(error.message));
            """, url, nombre);
        Assert.assertTrue(resultado instanceof Boolean, "La consulta pública debe completarse: " + resultado);
        return Boolean.TRUE.equals(resultado);
    }
}
