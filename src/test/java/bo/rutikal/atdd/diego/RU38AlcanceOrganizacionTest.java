package bo.rutikal.atdd.diego;

import org.openqa.selenium.By;
import org.testng.Assert;
import org.testng.annotations.Test;

/** RU-38, RF-O06 y RNF-13. Comprobar el alcance de un administrador de organización. */
public class RU38AlcanceOrganizacionTest extends AceptacionLocal {
    @Test
    public void limitaConductoresYVehiculosYReservaOrganizaciones() {
        // Preparación. La cuenta pertenece a una de dos organizaciones sintéticas.
        By conductorPropio = conductor(dato("NAMEA"));
        By conductorAjeno = conductor(dato("NAMEB"));
        By placaPropia = placa(dato("PLATEA"));
        By placaAjena = placa(dato("PLATEB"));
        By listaOrganizaciones = encabezado("Organizaciones");
        By listaVehiculos = encabezado("Vehículos y GPS");
        By accesoDenegado = By.xpath("//*[normalize-space(.)='Acceso denegado'"
                + " or normalize-space(.)='No autorizado']");
        abrir("/");
        ingresar("ORGEMAIL");

        // Lógica y verificación. Solo deben verse los registros de la organización de la sesión.
        abrir("/admin/conductores/");
        Assert.assertTrue(visible(conductorPropio).isDisplayed());
        Assert.assertFalse(estaVisible(conductorAjeno), "Conductores muestra un registro de la otra organización.");

        abrir("/admin/organizaciones/");
        espera.until(navegador -> !navegador.getCurrentUrl().contains("/admin/organizaciones")
                || estaVisible(accesoDenegado) || estaVisible(listaOrganizaciones));
        Assert.assertFalse(estaVisible(listaOrganizaciones),
                "La cuenta de organización no debe poder ver el listado de Organizaciones.");

        abrir("/admin/vehiculos/");
        espera.until(navegador -> !navegador.getCurrentUrl().contains("/admin/vehiculos")
                || estaVisible(accesoDenegado) || estaVisible(listaVehiculos));
        Assert.assertTrue(estaVisible(listaVehiculos),
                "Vehículos y GPS debe permitir a la cuenta consultar su propia placa.");
        Assert.assertTrue(visible(placaPropia).isDisplayed());
        Assert.assertFalse(estaVisible(placaAjena), "Vehículos y GPS muestra una placa de la otra organización.");
    }

    private By encabezado(String texto) {
        return By.xpath("//h1[normalize-space(.)='" + texto + "']");
    }

    private By conductor(String nombre) {
        return By.xpath("//td[contains(normalize-space(.), '" + nombre + "')]");
    }

    private By placa(String numero) {
        return By.xpath("//td[normalize-space(.)='" + numero + "']");
    }
}
