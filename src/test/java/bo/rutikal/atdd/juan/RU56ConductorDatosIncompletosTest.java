package bo.rutikal.atdd.juan;

import bo.rutikal.atdd.base.PruebaAceptacionBase;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

/****************************************/
// Historia de usuario: Como administrador quiero que el panel no registre a un
//   conductor con datos incompletos o inválidos, para no emitir invitaciones erróneas.
//
// Caso de prueba (TestLink): RU-56 · Rechazar el registro de un conductor con datos incompletos
// Requerimiento: RF-O01 – Registrar y gestionar los conductores de su organización.
// Flujo: F2 · Conductores y flota (panel web)
//
// Paso 1. Iniciar sesión con la cuenta de administrador. -> Menú con Panel admin.
// Paso 2. Pulsar Panel admin y entrar a Conductores. -> Lista de conductores.
// Paso 3. Pulsar Registrar conductor. -> Se abre el formulario vacío.
// Paso 4. Dejar vacío el nombre, llenar apellido, correo y organización, y pulsar
//         Registrar y enviar invitación. -> No se envía y marca el nombre como obligatorio.
// Paso 5. Escribir el nombre, cambiar el correo por conductor.prueba (sin arroba) y
//         pulsar Registrar. -> No se envía y dice que el correo no es válido.
// Paso 6. Corregir el correo y pulsar Registrar. -> Se registra y muestra el código.
// Paso 7. Cerrar el mensaje del código y revisar la lista. -> El conductor nuevo
//         aparece con el estado Invitación pendiente.
/****************************************/
// Ejecutar: mvn clean test -Dtest=RU56ConductorDatosIncompletosTest
// Requiere RUTIKAL_ADMIN_CORREO y RUTIKAL_ADMIN_CLAVE (super administrador o admin de organización).
// Crea un conductor de prueba y lo elimina al terminar (borrarConductorDePrueba).

public class RU56ConductorDatosIncompletosTest extends PruebaAceptacionBase {

    /** Nombre completo del conductor que crea la prueba; la limpieza lo usa para borrarlo. */
    private String conductorCreado;

    /**
     * Limpieza: se ejecuta después de la prueba (aunque falle) y ANTES de que la
     * clase base cierre Chrome. Borra el conductor de prueba para no dejar datos
     * falsos en producción, igual que en la ejecución manual de TestLink.
     */
    @AfterMethod(alwaysRun = true)
    public void borrarConductorDePrueba() {
        // Si la prueba se omitió o falló antes de crear datos, no hay nada que borrar.
        if (driver == null || conductorCreado == null) {
            return;
        }
        try {
            eliminarConductor();
        } catch (RuntimeException e) {
            // La limpieza nunca debe tapar el resultado de la prueba: solo avisa.
            System.err.println("AVISO: no se pudo borrar el conductor «" + conductorCreado
                    + "». Elimínalo a mano en /admin/conductores. Motivo: " + e.getMessage());
        }
    }

    private void eliminarConductor() {
        abrir("/admin/conductores");
        // Botón de papelera de la fila, identificado por su aria-label.
        By eliminar = By.cssSelector("button[aria-label='Eliminar a " + conductorCreado + "']");
        // Espera a que cargue la lista; si el conductor no llegó a crearse, termina.
        visible(By.tagName("table"));
        if (driver.findElements(eliminar).isEmpty()) {
            return;
        }
        clicable(eliminar).click();
        // Confirma en el diálogo y espera el aviso «Conductor eliminado».
        clicable(boton("Eliminar conductor")).click();
        visible(conTexto("Conductor eliminado"));
    }

    /** Campo <input> dentro del <label> cuya etiqueta visible es la indicada. */
    private WebElement campo(String etiqueta) {
        return visible(By.xpath("//label[span[normalize-space()='" + etiqueta + "']]//input"));
    }

    /** Mensaje de error (span.field-error) que el panel muestra bajo ese campo. */
    private By errorDe(String etiqueta) {
        return By.xpath("//label[span[normalize-space()='" + etiqueta + "']]//*[contains(@class,'field-error')]");
    }

    @Test
    public void rechazaNombreVacioYCorreoInvalidoYAceptaDatosCorrectos() {

        /********** 1. Preparación de la prueba **********/
        // Datos únicos para poder repetir la prueba sin chocar con registros anteriores.
        String sufijo = String.valueOf(System.currentTimeMillis());
        String nombre = "ATDD" + sufijo;
        String correoValido = "conductor.prueba." + sufijo + "@example.com";
        // Pasos 1 y 2: inicia sesión y entra a Conductores.
        iniciarSesionComo("admin");
        // Recién con la sesión iniciada se anota el nombre para la limpieza
        // ("<nombre> <apellido>", igual que el aria-label del botón Eliminar).
        // Si faltan las credenciales, la prueba se omite antes y no hay nada que borrar.
        conductorCreado = nombre + " Prueba";
        abrir("/admin/conductores");
        // Paso 3: abre el formulario vacío.
        clicable(boton("Registrar conductor")).click();
        Assert.assertEquals(campo("Nombre").getAttribute("value"), "", "El formulario no abrió vacío");

        /********** 2. Lógica de la prueba **********/
        // Paso 4: deja el nombre vacío y llena apellido, correo y organización.
        campo("Apellido").sendKeys("Prueba");
        campo("Correo").sendKeys(correoValido);
        // La organización solo aparece para el super administrador (alcance global).
        // Se busca el <select> DENTRO del formulario (bajo la etiqueta «Organización»),
        // no el filtro de la parte de arriba de la página.
        By selectOrganizacion = By.xpath("//label[span[normalize-space()='Organización']]//select");
        if (!driver.findElements(selectOrganizacion).isEmpty()) {
            // Espera a que se carguen las organizaciones (más de la opción «Elegir…»)
            // y elige la primera organización real (índice 1).
            espera.until(d -> new Select(d.findElement(selectOrganizacion)).getOptions().size() > 1);
            new Select(visible(selectOrganizacion)).selectByIndex(1);
        }
        clicable(boton("Registrar y enviar invitación")).click();
        // Resultado del paso 4: aparece el error bajo «Nombre».
        String errorNombre = visible(errorDe("Nombre")).getText();

        // Paso 5: escribe el nombre y cambia el correo por uno sin arroba.
        campo("Nombre").sendKeys(nombre);
        WebElement correo = campo("Correo");
        correo.clear();
        correo.sendKeys("conductor.prueba");
        clicable(boton("Registrar y enviar invitación")).click();
        // Resultado del paso 5: aparece el error bajo «Correo».
        String errorCorreo = visible(errorDe("Correo")).getText();

        // Paso 6: corrige el correo y vuelve a enviar.
        correo.clear();
        correo.sendKeys(correoValido);
        clicable(boton("Registrar y enviar invitación")).click();
        // Espera el modal «Invitación emitida» y lee el código (texto en fuente mono).
        visible(conTexto("Invitación emitida"));
        String codigo = visible(By.cssSelector(".font-mono")).getText().trim();

        // Paso 7: cierra el mensaje con «Listo» y busca la fila del correo nuevo.
        clicable(boton("Listo")).click();
        espera.until(ExpectedConditions.invisibilityOfElementLocated(conTexto("Invitación emitida")));
        WebElement fila = visible(By.xpath("//tr[.//*[contains(normalize-space(.),'" + correoValido + "')]]"));

        /********** 3. Verificación del resultado esperado (Assert) **********/
        // Paso 4: el nombre quedó marcado como obligatorio.
        Assert.assertFalse(errorNombre.isBlank(), "No se marcó el nombre como obligatorio");
        // Paso 5: el correo sin arroba se rechazó con un mensaje.
        Assert.assertFalse(errorCorreo.isBlank(), "No se avisó que el correo no es válido");
        // Paso 6: el registro correcto mostró un código de invitación.
        Assert.assertFalse(codigo.isEmpty(), "No se mostró el código de invitación");
        // Paso 7: el conductor nuevo figura con el estado «Invitación pendiente».
        Assert.assertTrue(fila.getText().contains("Invitación pendiente"),
                "El conductor nuevo no aparece con el estado Invitación pendiente: " + fila.getText());
    }
}
