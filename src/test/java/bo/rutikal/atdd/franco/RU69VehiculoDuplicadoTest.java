package bo.rutikal.atdd.franco;

import bo.rutikal.atdd.base.PruebaAceptacionBase;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.SkipException;
import org.testng.annotations.Test;

/****************************************/
// Historia de usuario: Como administrador de una organización quiero que el panel
//   impida asignar un mismo vehículo a dos conductores el mismo día, para que la
//   flota no quede con dos choferes en un solo bus.
//
// Caso de prueba (TestLink): RU-69 · Evitar asignar el mismo vehículo a dos conductores simultáneos
// Flujo: F2 · Conductores y flota (panel web)
//
// Paso 1. Iniciar sesión como administrador y abrir /admin/conductores
// Paso 2. Registrar dos conductores de la misma organización (ambos activan su invitación)
// Paso 3. En «Asignaciones del día», asignar al conductor 1 una ruta y una placa para hoy
// Paso 4. Asignar al conductor 2 la misma placa para el mismo día
//
// Resultado esperado: la primera asignación se guarda («Asignación guardada»). La segunda
//   se rechaza con un mensaje que indica que el vehículo (placa) ya está asignado a otro
//   conductor ese día, y el conductor 2 queda sin asignación.
/****************************************/
// Ejecutar (entorno local): mvn clean test -Dtest=RU69VehiculoDuplicadoTest
//   Necesita RUTIKAL_ADMIN_CORREO / RUTIKAL_ADMIN_CLAVE y la organización «ATDD Org A»
//   de los datos base (otra: -Dorganizacion="Nombre"). API: -Dapi.url (por defecto
//   http://localhost:8000/api/v1).

public class RU69VehiculoDuplicadoTest extends PruebaAceptacionBase {

    private static final String MENSAJE_GUARDADA = "Asignación guardada";

    /** Errores de validación bajo un campo o avisos emergentes que no sean el de éxito. */
    private static final By MENSAJE_DE_ERROR = By.xpath(
            "//span[contains(@class, 'field-error')]"
                    + " | //div[contains(@class, 'fixed') and contains(@class, 'top-4')]"
                    + "/div[not(contains(., '" + MENSAJE_GUARDADA + "'))]");

    private static final By CODIGO_INVITACION = By.xpath(
            "//div[normalize-space()='Código de invitación']/following-sibling::div[1]");

    private final HttpClient http = HttpClient.newHttpClient();

    /** Conductor creado por la prueba: el nombre es único y es lo que muestra el panel. */
    private record Conductor(String nombre, String apellido) {
        String nombreCompleto() {
            return nombre + " " + apellido;
        }
    }

    @Test
    public void rechazaAsignarLaMismaPlacaAOtroConductorElMismoDia() {

        /********** 1. Preparación de la prueba **********/
        exigirEntornoLocal();
        String organizacion = config("organizacion", "RUTIKAL_ORGANIZACION", "ATDD Org A");
        String placa = String.format("ATD%04d", System.currentTimeMillis() % 10_000);
        iniciarSesionComo("admin");
        abrir("/admin/conductores");
        Conductor conductor1 = registrarConductorActivo("Uno", organizacion);
        Conductor conductor2 = registrarConductorActivo("Dos", organizacion);
        clicable(By.xpath("//button[@role='tab' and contains(normalize-space(.), 'Asignaciones del día')]")).click();

        /********** 2. Lógica de la prueba **********/
        asignar(conductor1, placa);
        visible(conTexto(MENSAJE_GUARDADA));
        // El aviso dura unos segundos: se espera a que se vaya para no confundirlo con el siguiente.
        new WebDriverWait(driver, Duration.ofSeconds(10))
                .until(ExpectedConditions.invisibilityOfElementLocated(conTexto(MENSAJE_GUARDADA)));
        asignar(conductor2, placa);
        espera.until(ExpectedConditions.or(
                ExpectedConditions.visibilityOfElementLocated(conTexto(MENSAJE_GUARDADA)),
                ExpectedConditions.visibilityOfElementLocated(MENSAJE_DE_ERROR)));

        /********** 3. Verificación del resultado esperado (Assert) **********/
        Assert.assertTrue(driver.findElements(conTexto(MENSAJE_GUARDADA)).isEmpty(),
                "Se aceptó asignar la placa " + placa + " a un segundo conductor el mismo día:"
                        + " el vehículo quedó con dos conductores simultáneos");
        String mensaje = visible(MENSAJE_DE_ERROR).getText().toLowerCase(Locale.ROOT);
        Assert.assertTrue(mensaje.contains("vehículo") || mensaje.contains("placa"),
                "El rechazo debía explicar que el vehículo ya está asignado; se mostró: " + mensaje);
        Assert.assertTrue(filasDe(conductor2).isEmpty(),
                "El conductor 2 no debía quedar con una asignación");
        Assert.assertEquals(filasConPlaca(placa).size(), 1,
                "La placa " + placa + " debía figurar en una sola asignación del día");
    }

    /** Registra un conductor en la organización y activa su invitación como lo haría desde la app. */
    private Conductor registrarConductorActivo(String sufijo, String organizacion) {
        Conductor conductor = new Conductor(unico("ATDD " + sufijo), "Conductor");
        String correo = "atdd.conductor." + System.nanoTime() + "@rutikal.test";

        clicable(boton("Registrar conductor")).click();
        campo("Nombre").sendKeys(conductor.nombre());
        campo("Apellido").sendKeys(conductor.apellido());
        campo("Correo").sendKeys(correo);
        new Select(driver.findElement(By.xpath("//label[span[normalize-space()='Organización']]/select")))
                .selectByVisibleText(organizacion);
        driver.findElement(boton("Registrar y enviar invitación")).click();

        String codigo = visible(CODIGO_INVITACION).getText().trim();
        driver.findElement(boton("Listo")).click();
        activarInvitacion(correo, codigo);
        return conductor;
    }

    /** Llena el formulario «Asignaciones del día» (conductor, primera ruta, placa) y presiona «Asignar». */
    private void asignar(Conductor conductor, String placa) {
        WebElement selectorConductor = selectorDeAsignacion("Conductor");
        espera.until(d -> !selectorConductor.findElements(
                By.xpath("option[normalize-space()='" + conductor.nombreCompleto() + "']")).isEmpty());
        new Select(selectorConductor).selectByVisibleText(conductor.nombreCompleto());

        WebElement selectorRuta = selectorDeAsignacion("Ruta");
        espera.until(d -> new Select(selectorRuta).getOptions().size() > 1);
        new Select(selectorRuta).selectByIndex(1);

        // El formulario conserva la placa anterior: se reemplaza el valor completo.
        escribirValor(campo("Placa"), placa);
        clicable(boton("Asignar")).click();
    }

    /**
     * El conductor activa su cuenta en la app móvil, que Selenium no maneja: se hace
     * con la misma llamada que usa la app (POST /auth/invitacion).
     */
    private void activarInvitacion(String correo, String codigo) {
        String apiUrl = config("api.url", "API_URL", "http://localhost:8000/api/v1").replaceAll("/+$", "");
        String clave = "Atdd" + System.currentTimeMillis();
        String cuerpo = String.format(
                "{\"correo\":\"%s\",\"codigo\":\"%s\",\"password\":\"%s\",\"password_confirmation\":\"%s\"}",
                correo, codigo, clave, clave);
        HttpRequest solicitud = HttpRequest.newBuilder(URI.create(apiUrl + "/auth/invitacion"))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo))
                .build();
        try {
            HttpResponse<String> respuesta = http.send(solicitud, HttpResponse.BodyHandlers.ofString());
            if (respuesta.statusCode() != 200) {
                throw new IllegalStateException("No se pudo activar la invitación de " + correo
                        + " (HTTP " + respuesta.statusCode() + "): " + respuesta.body());
            }
        } catch (IOException e) {
            throw new IllegalStateException("La API no respondió en " + apiUrl, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Se interrumpió la activación de la invitación", e);
        }
    }

    private WebElement campo(String etiqueta) {
        return visible(By.xpath("//label[span[normalize-space()='" + etiqueta + "']]/input"));
    }

    private WebElement selectorDeAsignacion(String etiqueta) {
        return visible(By.xpath("//label[span[normalize-space()='" + etiqueta + "']]/select"));
    }

    /** Filas de la tabla del día cuyo conductor es el indicado (el panel muestra su nombre). */
    private List<WebElement> filasDe(Conductor conductor) {
        return driver.findElements(By.xpath(
                "//table//tbody/tr[td[1][normalize-space()='" + conductor.nombre() + "']]"));
    }

    private List<WebElement> filasConPlaca(String placa) {
        return driver.findElements(By.xpath("//table//tbody/tr[td[normalize-space()='" + placa + "']]"));
    }

    /** Esta prueba crea conductores y asignaciones: nunca contra producción. */
    private void exigirEntornoLocal() {
        if (baseUrl.contains("rutikalbolivia.com")) {
            throw new SkipException("RU-69 crea datos: solo se ejecuta en el entorno local");
        }
    }
}
