package bo.rutikal.atdd.alan;

import bo.rutikal.atdd.base.PruebaAceptacionBase;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.testng.Assert;
import org.testng.annotations.Test;

/****************************************/
// Historia de usuario: Como administrador de organización quiero registrar a mis
//   conductores y asignarles vehículo y ruta por día, para organizar el servicio.
//
// Caso de prueba (TestLink): RU-11 · Registrar un conductor y asignarle vehículo y ruta (v3)
// Requerimiento: RF-O01 – Registrar conductores de su organización y enviarles o
//   reenviarles la invitación; el código se muestra una sola vez en el panel.
//   RF-O02 – Asignar a cada conductor un vehículo y una ruta por día, y copiar las
//   asignaciones de un día a otro.
// Flujo: F2 · Conductores y flota (panel web)
//
// Pre-condiciones:
//   - Tener una cuenta de administrador de organización (RUTIKAL_ADMORG_*).
//   - Tener al menos una ruta de la organización (RUTIKAL_RUTA_ORG_A) y una placa.
//   - Tener un correo de prueba para el nuevo conductor (se genera uno único).
//
// Paso 1. Iniciar sesión con la cuenta de administrador de organización. -> El panel
//         muestra solo las secciones permitidas para ese rol.
// Paso 2. Ir a Conductores. -> Se muestra la lista de conductores de la organización.
// Paso 3. Pulsar Registrar conductor. -> Se abre el formulario.
// Paso 4. Llenar nombre, apellido y correo. -> Los campos quedan llenos sin errores.
//         (La organización no se elige: el administrador de organización registra
//         siempre en la suya y el panel no muestra ese campo.)
// Paso 5. Guardar el formulario. -> El conductor queda registrado y su código de
//         invitación se muestra solo esta vez.
// Paso 6. Recargar la página. -> El código ya no aparece y solo está la opción para
//         reenviar la invitación.
// Paso 7. Ir a Conductores > Asignaciones del día. -> Se muestran las asignaciones de hoy.
// Paso 8. Agregar una asignación para el conductor con la ruta y la placa, y guardarla.
//         -> La asignación aparece en la lista de hoy.
// Paso 9. Elegir la fecha de mañana. -> La lista de mañana no tiene la asignación.
// Paso 10. Pulsar Copiar del día anterior. -> Las asignaciones de hoy aparecen también
//          en la lista de mañana.
//
// Nota para TestLink: el panel solo ofrece en «Asignaciones del día» a los conductores
//   que ya activaron su invitación en la app. Entre los pasos 6 y 7 la prueba hace lo
//   que haría el conductor en la app: activa la invitación con el código del paso 5
//   (POST /auth/invitacion). Conviene agregar ese paso, o esa pre-condición, al caso.
/****************************************/
// Ejecutar: mvn clean test -Dtest=RU11RegistrarConductorAsignarTest
// Solo en el entorno local (crea un conductor y asignaciones). Requiere RUTIKAL_ADMORG_*,
// RUTIKAL_RUTA_ORG_A y API_URL (por defecto http://localhost:8000/api/v1).

public class RU11RegistrarConductorAsignarTest extends PruebaAceptacionBase {

    /** Secciones del menú que solo ve el super administrador. */
    private static final List<String> SOLO_SUPER_ADMIN =
            List.of("/admin/organizaciones", "/admin/usuarios", "/admin/roles", "/admin/auditoria");

    private long seccionesDeSuperAdmin() {
        espera.until(d -> d.findElements(By.xpath("//a[contains(@href,'/admin/')]"))
                .stream().anyMatch(WebElement::isDisplayed));
        return SOLO_SUPER_ADMIN.stream()
                .filter(ruta -> !driver.findElements(By.cssSelector("a[href^='" + ruta + "']")).isEmpty())
                .count();
    }

    private WebElement campoDelFormulario(String etiqueta) {
        return visible(By.xpath("//div[contains(@class,'inset-0')]//label[span[normalize-space()='" + etiqueta + "']]/input"));
    }

    private By filaDeAsignacion(String nombre) {
        return By.xpath("//table//tr[td[contains(normalize-space(), '" + nombre + "')]]");
    }

    /** Lo que hace la app del conductor con el código: activar su cuenta. */
    private int activarInvitacionComoLaApp(String correo, String codigo) throws Exception {
        String api = config("api.url", "API_URL", "http://localhost:8000/api/v1");
        String clave = "Atdd" + System.currentTimeMillis();
        String cuerpo = String.format(
                "{\"correo\":\"%s\",\"codigo\":\"%s\",\"password\":\"%s\",\"password_confirmation\":\"%s\"}",
                correo, codigo, clave, clave);
        HttpRequest peticion = HttpRequest.newBuilder(URI.create(api + "/auth/invitacion"))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo))
                .build();
        return HttpClient.newHttpClient().send(peticion, HttpResponse.BodyHandlers.ofString()).statusCode();
    }

    @Test
    public void registraAlConductorYLeAsignaVehiculoYRutaPorDia() throws Exception {

        /********** 1. Preparación de la prueba **********/
        String ruta = requerido("ruta.org.a", "RUTIKAL_RUTA_ORG_A");
        long marca = System.currentTimeMillis();
        String nombre = "ATDD" + marca;
        String correo = "atdd.conductor." + marca + "@rutikal.test";
        String placa = "A" + String.valueOf(marca).substring(7);
        String manana = LocalDate.now(ZoneId.of("America/La_Paz")).plusDays(1).toString();

        /********** 2. Lógica de la prueba **********/
        // Paso 1: sesión del administrador de organización.
        iniciarSesionComo("admorg");
        abrir("/admin");
        long seccionesAjenas = seccionesDeSuperAdmin();

        // Paso 2: Conductores.
        abrir("/admin/conductores");
        visible(boton("Registrar conductor"));

        // Paso 3 y 4: formulario de registro.
        clicable(boton("Registrar conductor")).click();
        campoDelFormulario("Nombre").sendKeys(nombre);
        campoDelFormulario("Apellido").sendKeys("Conductor");
        campoDelFormulario("Correo").sendKeys(correo);
        boolean hayErroresEnFormulario = !driver.findElements(By.cssSelector("div.inset-0 .field-error")).isEmpty();

        // Paso 5: guardar; el código se muestra una vez.
        clicable(boton("Registrar y enviar invitación")).click();
        String codigo = visible(By.xpath("//div[contains(@class,'font-mono')]")).getText().trim();
        clicable(boton("Listo")).click();

        // Paso 6: recargar la página.
        driver.navigate().refresh();
        WebElement filaConductor = visible(By.xpath("//tr[.//div[contains(normalize-space(), '" + nombre + "')]]"));
        boolean codigoVisibleTrasRecargar = driver.getPageSource().contains(codigo);
        boolean ofreceReenviar = !filaConductor.findElements(boton("Reenviar invitación")).isEmpty();

        // Entre el paso 6 y el 7: el conductor activa su invitación en la app.
        int respuestaActivacion = activarInvitacionComoLaApp(correo, codigo);

        // Paso 7: Asignaciones del día (hoy).
        driver.navigate().refresh();
        clicable(By.xpath("//button[@role='tab' and contains(., 'Asignaciones del día')]")).click();
        WebElement campoDia = visible(By.cssSelector("input[type='date']"));
        String diaInicial = campoDia.getAttribute("value");

        // Paso 8: asignar ruta y placa al conductor.
        new Select(visible(By.xpath("//label[span[normalize-space()='Conductor']]/select")))
                .selectByVisibleText(nombre + " Conductor");
        // Las rutas llegan por páginas: se espera a que la ruta de la organización esté en la lista.
        By opcionRuta = By.xpath("//label[span[normalize-space()='Ruta']]/select/option[starts-with(normalize-space(), '" + ruta + "')]");
        visible(By.xpath("//label[span[normalize-space()='Ruta']]/select"));
        espera.until(ExpectedConditions.presenceOfElementLocated(opcionRuta)).click();
        visible(By.xpath("//label[span[normalize-space()='Placa']]/input")).sendKeys(placa);
        clicable(boton("Asignar")).click();
        visible(conTexto("Asignación guardada"));
        String asignacionHoy = visible(filaDeAsignacion(nombre)).getText();

        // Paso 9: la fecha de mañana.
        escribirValor(driver.findElement(By.cssSelector("input[type='date']")), manana);
        espera.until(ExpectedConditions.invisibilityOfElementLocated(filaDeAsignacion(nombre)));
        boolean mananaTieneAsignacion = !driver.findElements(filaDeAsignacion(nombre)).isEmpty();

        // Paso 10: Copiar del día anterior.
        clicable(boton("Copiar del día anterior")).click();
        String asignacionManana = visible(filaDeAsignacion(nombre)).getText();

        /********** 3. Verificación del resultado esperado (Assert) **********/
        Assert.assertEquals(seccionesAjenas, 0L, "Paso 1: el administrador de organización ve secciones del super administrador");
        Assert.assertFalse(hayErroresEnFormulario, "Paso 4: el formulario muestra errores");
        Assert.assertTrue(codigo.matches("[A-Z0-9]{8}"), "Paso 5: no se mostró un código de 8 caracteres: " + codigo);
        Assert.assertFalse(codigoVisibleTrasRecargar, "Paso 6: el código sigue visible después de recargar");
        Assert.assertTrue(ofreceReenviar, "Paso 6: no está la opción Reenviar invitación");
        Assert.assertEquals(respuestaActivacion, 200, "El conductor no pudo activar su invitación con el código");
        Assert.assertEquals(diaInicial, LocalDate.now(ZoneId.of("America/La_Paz")).toString(),
                "Paso 7: Asignaciones del día no abre en la fecha de hoy");
        Assert.assertTrue(asignacionHoy.contains(ruta) && asignacionHoy.contains(placa),
                "Paso 8: la asignación de hoy no muestra la ruta y la placa: " + asignacionHoy);
        Assert.assertFalse(mananaTieneAsignacion, "Paso 9: mañana ya tenía la asignación antes de copiar");
        Assert.assertTrue(asignacionManana.contains(ruta) && asignacionManana.contains(placa),
                "Paso 10: la asignación no se copió a mañana: " + asignacionManana);
    }
}
