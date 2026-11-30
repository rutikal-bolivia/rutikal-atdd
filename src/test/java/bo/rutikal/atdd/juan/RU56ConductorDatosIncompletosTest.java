// Carpeta lógica de la clase: src/test/java/bo/rutikal/atdd/juan/.
package bo.rutikal.atdd.juan;

// Clase base: abre/cierra Chrome, inicia sesión y da ayudas (abrir, visible, clicable, boton...).
import bo.rutikal.atdd.base.PruebaAceptacionBase;
// By = forma de encontrar un elemento en la página.
import org.openqa.selenium.By;
// WebElement = un elemento ya encontrado (campo, botón, fila de tabla...).
import org.openqa.selenium.WebElement;
// ExpectedConditions = condiciones listas para esperar.
import org.openqa.selenium.support.ui.ExpectedConditions;
// Select = ayuda de Selenium para manejar listas desplegables <select>.
import org.openqa.selenium.support.ui.Select;
// Assert = verificaciones de TestNG.
import org.testng.Assert;
// @AfterMethod = método que se ejecuta DESPUÉS de cada prueba (aquí, para borrar datos).
import org.testng.annotations.AfterMethod;
// @Test = marca el método como prueba.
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
//
// ORDEN EN QUE TestNG EJECUTA ESTA CLASE:
//   1) @BeforeMethod abrirNavegador()      (de la clase base: abre Chrome)
//   2) @Test rechazaNombreVacio...()       (la prueba)
//   3) @AfterMethod borrarConductorDePrueba() (de esta clase: borra el conductor creado)
//   4) @AfterMethod cerrarNavegador()      (de la clase base: cierra Chrome)

// Hereda de la base: Chrome se abre antes y se cierra después de la prueba.
public class RU56ConductorDatosIncompletosTest extends PruebaAceptacionBase {

    /** Nombre completo del conductor que crea la prueba; la limpieza lo usa para borrarlo. */
    // Empieza en null (= "todavía no se creó nada"). Se llena durante la prueba.
    private String conductorCreado;

    /**
     * Limpieza: se ejecuta después de la prueba (aunque falle) y ANTES de que la
     * clase base cierre Chrome. Borra el conductor de prueba para no dejar datos
     * falsos en producción, igual que en la ejecución manual de TestLink.
     */
    // alwaysRun = true -> se ejecuta incluso si la prueba falló.
    @AfterMethod(alwaysRun = true)
    public void borrarConductorDePrueba() {
        // Si la prueba se omitió o falló antes de crear datos, no hay nada que borrar.
        if (driver == null || conductorCreado == null) {
            // Sale del método sin hacer nada.
            return;
        }
        // try/catch: si borrar falla, se captura el error en vez de romper todo.
        try {
            // Intenta borrar el conductor desde el panel.
            eliminarConductor();
        } catch (RuntimeException e) {
            // La limpieza nunca debe tapar el resultado de la prueba: solo avisa.
            // System.err = consola de errores; el mensaje dice qué borrar a mano.
            System.err.println("AVISO: no se pudo borrar el conductor «" + conductorCreado
                    + "». Elimínalo a mano en /admin/conductores. Motivo: " + e.getMessage());
        }
    }

    // Pasos para borrar el conductor desde la lista del panel.
    private void eliminarConductor() {
        // Abre la lista de conductores.
        abrir("/admin/conductores");
        // Botón de papelera de la fila, identificado por su aria-label.
        // Ej.: <button aria-label="Eliminar a ATDD1732912345678 Prueba">
        By eliminar = By.cssSelector("button[aria-label='Eliminar a " + conductorCreado + "']");
        // Espera a que cargue la lista (la tabla).
        visible(By.tagName("table"));
        // findElements devuelve una lista; si está vacía, el conductor no existe.
        if (driver.findElements(eliminar).isEmpty()) {
            // Si el conductor no llegó a crearse, termina.
            return;
        }
        // Pulsa la papelera.
        clicable(eliminar).click();
        // Confirma en el diálogo pulsando «Eliminar conductor».
        clicable(boton("Eliminar conductor")).click();
        // Espera el aviso «Conductor eliminado» (confirma que se borró).
        visible(conTexto("Conductor eliminado"));
    }

    /** Campo <input> dentro del <label> cuya etiqueta visible es la indicada. */
    private WebElement campo(String etiqueta) {
        // XPath: un <label> que tenga un <span> con el texto indicado (ej. "Nombre"),
        // y dentro de ese label, el <input>. Así se encuentra el campo por su etiqueta visible.
        return visible(By.xpath("//label[span[normalize-space()='" + etiqueta + "']]//input"));
    }

    /** Mensaje de error (span.field-error) que el panel muestra bajo ese campo. */
    private By errorDe(String etiqueta) {
        // Igual que campo(), pero busca el elemento con clase "field-error" (el texto rojo).
        return By.xpath("//label[span[normalize-space()='" + etiqueta + "']]//*[contains(@class,'field-error')]");
    }

    // Método de prueba que TestNG ejecuta.
    @Test
    public void rechazaNombreVacioYCorreoInvalidoYAceptaDatosCorrectos() {

        /********** 1. Preparación de la prueba **********/
        // Datos únicos para poder repetir la prueba sin chocar con registros anteriores.
        // currentTimeMillis() = milisegundos desde 1970: un número distinto en cada ejecución.
        String sufijo = String.valueOf(System.currentTimeMillis());
        // Nombre del conductor de prueba, ej. "ATDD1732912345678".
        String nombre = "ATDD" + sufijo;
        // Correo válido y único. @example.com es un dominio reservado para pruebas:
        // nunca le llega un correo a una persona real.
        String correoValido = "conductor.prueba." + sufijo + "@example.com";
        // Pasos 1 y 2: inicia sesión con las credenciales de "admin" (leídas del .env).
        iniciarSesionComo("admin");
        // Recién con la sesión iniciada se anota el nombre para la limpieza
        // ("<nombre> <apellido>", igual que el aria-label del botón Eliminar).
        // Si faltan las credenciales, la prueba se omite antes y no hay nada que borrar.
        conductorCreado = nombre + " Prueba";
        // Entra a la página de Conductores.
        abrir("/admin/conductores");
        // Paso 3: pulsa «Registrar conductor» para abrir el formulario.
        clicable(boton("Registrar conductor")).click();
        // Verifica que el campo Nombre esté vacío (= el formulario abrió en blanco).
        Assert.assertEquals(campo("Nombre").getAttribute("value"), "", "El formulario no abrió vacío");

        /********** 2. Lógica de la prueba **********/
        // Paso 4: deja el nombre vacío (no se toca) y llena apellido, correo y organización.
        // sendKeys = escribe el texto en el campo, como si se tecleara.
        campo("Apellido").sendKeys("Prueba");
        campo("Correo").sendKeys(correoValido);
        // La organización solo aparece para el super administrador (alcance global).
        // Se busca el <select> DENTRO del formulario (bajo la etiqueta «Organización»),
        // no el filtro de la parte de arriba de la página.
        By selectOrganizacion = By.xpath("//label[span[normalize-space()='Organización']]//select");
        // Solo si la lista desplegable existe (si es admin de organización, no aparece).
        if (!driver.findElements(selectOrganizacion).isEmpty()) {
            // Espera a que se carguen las organizaciones (más de la opción «Elegir…»).
            espera.until(d -> new Select(d.findElement(selectOrganizacion)).getOptions().size() > 1);
            // Elige la primera organización real (índice 1; el 0 es «Elegir…»).
            new Select(visible(selectOrganizacion)).selectByIndex(1);
        }
        // Pulsa el botón de enviar el formulario.
        clicable(boton("Registrar y enviar invitación")).click();
        // Resultado del paso 4: espera el mensaje de error bajo «Nombre» y guarda su texto.
        String errorNombre = visible(errorDe("Nombre")).getText();

        // Paso 5: escribe el nombre...
        campo("Nombre").sendKeys(nombre);
        // ...toma el campo Correo...
        WebElement correo = campo("Correo");
        // ...lo borra...
        correo.clear();
        // ...y escribe un correo SIN arroba (inválido a propósito).
        correo.sendKeys("conductor.prueba");
        // Vuelve a enviar el formulario.
        clicable(boton("Registrar y enviar invitación")).click();
        // Resultado del paso 5: espera el error bajo «Correo» y guarda su texto.
        String errorCorreo = visible(errorDe("Correo")).getText();

        // Paso 6: borra el correo inválido...
        correo.clear();
        // ...escribe el correo válido...
        correo.sendKeys(correoValido);
        // ...y vuelve a enviar. Ahora todos los datos son correctos.
        clicable(boton("Registrar y enviar invitación")).click();
        // Espera el modal (ventana emergente) «Invitación emitida».
        visible(conTexto("Invitación emitida"));
        // Lee el código de invitación (se muestra con letra monoespaciada, clase .font-mono).
        // trim() quita espacios sobrantes.
        String codigo = visible(By.cssSelector(".font-mono")).getText().trim();

        // Paso 7: cierra el modal pulsando «Listo».
        clicable(boton("Listo")).click();
        // Espera a que el modal desaparezca.
        espera.until(ExpectedConditions.invisibilityOfElementLocated(conTexto("Invitación emitida")));
        // Busca la fila <tr> de la tabla que contiene el correo del conductor nuevo.
        WebElement fila = visible(By.xpath("//tr[.//*[contains(normalize-space(.),'" + correoValido + "')]]"));

        /********** 3. Verificación del resultado esperado (Assert) **********/
        // Paso 4: hubo un mensaje de error en el nombre (isBlank = vacío o solo espacios).
        Assert.assertFalse(errorNombre.isBlank(), "No se marcó el nombre como obligatorio");
        // Paso 5: hubo un mensaje de error en el correo sin arroba.
        Assert.assertFalse(errorCorreo.isBlank(), "No se avisó que el correo no es válido");
        // Paso 6: el registro correcto mostró un código de invitación (no vacío).
        Assert.assertFalse(codigo.isEmpty(), "No se mostró el código de invitación");
        // Paso 7: la fila del conductor nuevo dice «Invitación pendiente».
        Assert.assertTrue(fila.getText().contains("Invitación pendiente"),
                "El conductor nuevo no aparece con el estado Invitación pendiente: " + fila.getText());
    }
}
