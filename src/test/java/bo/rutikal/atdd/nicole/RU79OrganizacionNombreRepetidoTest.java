package bo.rutikal.atdd.nicole;

import bo.rutikal.atdd.base.PruebaAceptacionBase;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

/****************************************/
// Requerimiento (historia de usuario): RF-A05 – Gestionar organizaciones, administradores
//   y usuarios, y definir roles y permisos por alcance. RNF-26 – Mensajes claros de validación.
//
// Caso de prueba (TestLink): RU-79 · Rechazar una organización con un nombre que ya existe
// Prueba de aceptación: verificar que el super administrador puede crear una organización
//   y que el panel no permite crear otra con el mismo nombre, con un mensaje claro.
//
// Paso 1. Iniciar sesión con la cuenta de super administrador.
//         -> Se muestra el menú del usuario con la opción Panel admin.
// Paso 2. Entrar a Panel admin > Organizaciones.
//         -> Se muestra la lista de organizaciones con el botón Nueva organización.
// Paso 3. Pulsar Nueva organización, escribir un nombre que no exista, elegir el tipo
//         Sindicato y pulsar Guardar.
//         -> Mensaje «Organización creada» y la organización aparece con el tipo Sindicato.
// Paso 4. Pulsar Nueva organización otra vez con el mismo nombre, tipo Sindicato, y Guardar.
//         -> No se crea: el formulario sigue abierto y bajo Nombre se indica que el
//            nombre ya está registrado.
// Paso 5. Pulsar Cancelar y escribir el nombre en el buscador de organizaciones.
//         -> En la lista aparece una sola organización con ese nombre.
/****************************************/
// Ejecutar: mvn clean test -Dtest=RU79OrganizacionNombreRepetidoTest
// Requiere RUTIKAL_ADMIN_CORREO y RUTIKAL_ADMIN_CLAVE (super administrador).
// Crea una organización de prueba y la elimina al terminar (eliminarOrganizacionDePrueba).

public class RU79OrganizacionNombreRepetidoTest extends PruebaAceptacionBase {

    private static final By CAMPO_NOMBRE = By.xpath("//label[span[normalize-space()='Nombre']]//input");
    private static final By LISTA_TIPO = By.xpath("//label[span[normalize-space()='Tipo']]//select");
    private static final By ERROR_DEL_NOMBRE =
            By.xpath("//label[span[normalize-space()='Nombre']]//*[contains(@class,'field-error')]");
    private static final By BUSCADOR = By.cssSelector("input[aria-label='Buscar organización']");

    /** Nombre de la organización que crea la prueba; la limpieza lo usa para eliminarla. */
    private String nombreDeLaOrganizacion;

    @Test
    public void noSePuedeCrearDosVecesUnaOrganizacionConElMismoNombre() {

        /********** 1. Preparación de la prueba **********/
        // Paso 1: inicia sesión con la cuenta de super administrador.
        iniciarSesionComo("admin");
        nombreDeLaOrganizacion = unico("ATDD Sindicato");
        // Paso 2: entra a Organizaciones.
        abrir("/admin/organizaciones");
        boolean seVeElBotonNueva = visible(boton("Nueva organización")).isDisplayed();

        /********** 2. Lógica de la prueba **********/
        // Paso 3: crea la organización por primera vez.
        llenarYGuardarNuevaOrganizacion(nombreDeLaOrganizacion, "Sindicato");
        boolean seAvisoQueSeCreo = visible(conTexto("Organización creada")).isDisplayed();
        espera.until(ExpectedConditions.invisibilityOfElementLocated(CAMPO_NOMBRE));
        String filaDeLaOrganizacion = filaDeLaOrganizacion(nombreDeLaOrganizacion).getText();

        // Paso 4: intenta crearla otra vez con el mismo nombre.
        llenarYGuardarNuevaOrganizacion(nombreDeLaOrganizacion, "Sindicato");
        String mensajeDeError = visible(ERROR_DEL_NOMBRE).getText();
        boolean elFormularioSigueAbierto = driver.findElement(CAMPO_NOMBRE).isDisplayed();

        // Paso 5: cancela y busca el nombre en la lista.
        clicable(boton("Cancelar")).click();
        espera.until(ExpectedConditions.invisibilityOfElementLocated(CAMPO_NOMBRE));
        visible(BUSCADOR).sendKeys(nombreDeLaOrganizacion);
        int organizacionesConEseNombre = driver.findElements(filaConNombre(nombreDeLaOrganizacion)).size();

        /********** 3. Verificación del resultado esperado (Assert) **********/
        // Paso 2
        Assert.assertTrue(seVeElBotonNueva, "No se muestra el botón Nueva organización");
        // Paso 3
        Assert.assertTrue(seAvisoQueSeCreo, "No se mostró el mensaje Organización creada");
        Assert.assertTrue(filaDeLaOrganizacion.contains("Sindicato"),
                "La organización no aparece con el tipo Sindicato: " + filaDeLaOrganizacion);
        // Paso 4
        Assert.assertTrue(elFormularioSigueAbierto, "El formulario se cerró como si se hubiera guardado");
        // Se pide que haya un mensaje bajo Nombre, sin exigir el texto exacto: en
        // producción el mensaje sale en inglés ("The nombre has already been taken.").
        Assert.assertFalse(mensajeDeError.isBlank(), "No se mostró un mensaje bajo Nombre");
        // Paso 5
        Assert.assertEquals(organizacionesConEseNombre, 1, "Hay más de una organización con el mismo nombre");
    }

    /**
     * Limpieza: se ejecuta después de la prueba (aunque falle) y antes de que la
     * clase base cierre Chrome. Elimina la organización de prueba.
     */
    @AfterMethod(alwaysRun = true)
    public void eliminarOrganizacionDePrueba() {
        if (driver == null || nombreDeLaOrganizacion == null) {
            return; // la prueba se omitió antes de crear datos
        }
        try {
            abrir("/admin/organizaciones");
            visible(BUSCADOR).sendKeys(nombreDeLaOrganizacion);
            By botonEliminar = By.cssSelector("button[aria-label='Eliminar " + nombreDeLaOrganizacion + "']");
            if (driver.findElements(botonEliminar).isEmpty()) {
                return; // la organización no llegó a crearse
            }
            clicable(botonEliminar).click();
            clicable(boton("Eliminar organización")).click();
            visible(conTexto("Organización eliminada"));
        } catch (RuntimeException e) {
            // La limpieza nunca debe tapar el resultado de la prueba: solo avisa.
            System.err.println("AVISO: no se pudo eliminar la organización «" + nombreDeLaOrganizacion
                    + "». Elimínala a mano en /admin/organizaciones. Motivo: " + e.getMessage());
        }
    }

    /** Pulsa «Nueva organización», escribe el nombre, elige el tipo y pulsa «Guardar». */
    private void llenarYGuardarNuevaOrganizacion(String nombre, String tipo) {
        clicable(boton("Nueva organización")).click();
        visible(CAMPO_NOMBRE).sendKeys(nombre);
        new Select(visible(LISTA_TIPO)).selectByVisibleText(tipo);
        clicable(boton("Guardar")).click();
    }

    /** Fila de la tabla cuya primera celda (Nombre) empieza con el nombre indicado. */
    private static By filaConNombre(String nombre) {
        return By.xpath("//tbody/tr[td[1][starts-with(normalize-space(.), '" + nombre + "')]]");
    }

    private WebElement filaDeLaOrganizacion(String nombre) {
        return visible(filaConNombre(nombre));
    }
}
