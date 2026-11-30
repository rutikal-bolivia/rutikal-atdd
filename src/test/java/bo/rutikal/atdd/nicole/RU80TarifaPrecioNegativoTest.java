package bo.rutikal.atdd.nicole;

import bo.rutikal.atdd.base.PruebaAceptacionBase;
import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.Assert;
import org.testng.annotations.Test;

/****************************************/
// Requerimiento (historia de usuario): RF-A04 – Gestionar horarios por día de la semana
//   y tarifas por tipo de pasajero. RNF-26 – Mensajes claros de validación.
//
// Caso de prueba (TestLink): RU-80 · Rechazar una tarifa con precio negativo sin cambiar
//   la tarifa vigente
// Prueba de aceptación: verificar que el panel no guarda una tarifa con precio negativo o
//   vacío, que muestra un mensaje en el campo Precio y que la tarifa conserva su precio.
//
// Paso 1. Iniciar sesión con la cuenta de super administrador.
//         -> Se muestra el menú del usuario con la opción Panel admin.
// Paso 2. Entrar a Panel admin > Tarifas y elegir la vista Listado.
//         -> Lista de tarifas con su precio en Bs. Anotar el precio de la tarifa.
// Paso 3. Pulsar Editar en la tarifa Universitaria (solo con tarjeta).
//         -> Se abre el editor de la tarifa con su precio actual.
// Paso 4. Borrar el precio, escribir -1 y pulsar Guardar cambios.
//         -> No guarda: el editor sigue abierto y bajo el precio hay un mensaje de validación.
// Paso 5. Borrar el precio, dejarlo vacío y pulsar Guardar cambios.
//         -> No guarda y bajo el precio pide indicar el precio en bolivianos.
// Paso 6. Pulsar Cancelar y revisar la tarifa en el listado.
//         -> La tarifa mantiene el precio anotado en el paso 2.
/****************************************/
// Ejecutar: mvn clean test -Dtest=RU80TarifaPrecioNegativoTest
// Requiere RUTIKAL_ADMIN_CORREO y RUTIKAL_ADMIN_CLAVE (super administrador).
// No cambia datos: los precios inválidos no se guardan y al final se pulsa Cancelar.

public class RU80TarifaPrecioNegativoTest extends PruebaAceptacionBase {

    /** Tarifa vigente que se intenta modificar (PumaKatari, Estudiante). */
    private static final String TARIFA = "Universitaria (solo con tarjeta)";

    private static final By BOTON_EDITAR_TARIFA = By.cssSelector("button[aria-label='Editar " + TARIFA + "']");
    private static final By FILA_DE_LA_TARIFA = By.xpath("//tr[.//button[@aria-label='Editar " + TARIFA + "']]");
    private static final By CAMPO_PRECIO = By.cssSelector("#tarifa-editor-form input[inputmode='decimal']");
    private static final By BOTON_GUARDAR_CAMBIOS = By.cssSelector("button[type='submit'][form='tarifa-editor-form']");
    private static final By ERROR_DEL_PRECIO = By.cssSelector("#tarifa-editor-form .field-error");

    @Test
    public void elPanelNoGuardaUnPrecioNegativoNiVacio() {

        /********** 1. Preparación de la prueba **********/
        // Paso 1: inicia sesión con la cuenta de super administrador.
        iniciarSesionComo("admin");
        // Paso 2: entra a Tarifas, elige la vista «Listado» y anota el precio actual.
        abrir("/admin/tarifas");
        clicable(boton("Listado")).click();
        String precioAntes = precioDeLaTarifaEnElListado();

        /********** 2. Lógica de la prueba **********/
        // Paso 3: abre el editor de la tarifa.
        clicable(BOTON_EDITAR_TARIFA).click();
        String precioEnElEditor = visible(CAMPO_PRECIO).getAttribute("value");

        // Paso 4: escribe -1 y trata de guardar.
        escribirPrecioYGuardar("-1");
        String errorConPrecioNegativo = visible(ERROR_DEL_PRECIO).getText();
        boolean editorAbiertoTrasNegativo = driver.findElement(CAMPO_PRECIO).isDisplayed();

        // Paso 5: deja el precio vacío y trata de guardar.
        escribirPrecioYGuardar("");
        espera.until(ExpectedConditions.textToBePresentInElementLocated(ERROR_DEL_PRECIO, "Indica el precio"));
        String errorConPrecioVacio = visible(ERROR_DEL_PRECIO).getText();

        // Paso 6: cancela y vuelve a leer el precio en el listado.
        clicable(boton("Cancelar")).click();
        espera.until(ExpectedConditions.invisibilityOfElementLocated(CAMPO_PRECIO));
        String precioDespues = precioDeLaTarifaEnElListado();

        /********** 3. Verificación del resultado esperado (Assert) **********/
        // Paso 2 y 3: el editor abrió con el mismo precio del listado ("2.60" y "Bs 2,60").
        Assert.assertTrue(precioAntes.contains(precioEnElEditor.replace('.', ',')),
                "El editor no abrió con el precio actual: " + precioEnElEditor + " / " + precioAntes);
        // Paso 4: no guardó y mostró un mensaje bajo el precio.
        Assert.assertTrue(editorAbiertoTrasNegativo, "El editor se cerró: el precio -1 parece guardado");
        Assert.assertFalse(errorConPrecioNegativo.isBlank(), "No se mostró un mensaje con el precio -1");
        // Paso 5: pide indicar el precio en bolivianos.
        Assert.assertTrue(errorConPrecioVacio.contains("bolivianos"),
                "El mensaje con precio vacío no pide el precio en bolivianos: " + errorConPrecioVacio);
        // Paso 6: la tarifa conserva su precio.
        Assert.assertEquals(precioDespues, precioAntes, "La tarifa cambió de precio");
    }

    /** Lee el precio («Bs 2,60») de la fila de la tarifa en la vista Listado. */
    private String precioDeLaTarifaEnElListado() {
        // Se cambian los espacios "no separables" del precio por espacios normales.
        String fila = visible(FILA_DE_LA_TARIFA).getText().replace(' ', ' ').replace(' ', ' ');
        return fila.replaceAll("(?s).*?(Bs\\s*\\d+,\\d{2}).*", "$1");
    }

    /** Borra el precio del editor, escribe el valor indicado y pulsa «Guardar cambios». */
    private void escribirPrecioYGuardar(String precio) {
        WebElement campo = visible(CAMPO_PRECIO);
        borrarTodoElTexto(campo);
        campo.sendKeys(precio);
        clicable(BOTON_GUARDAR_CAMBIOS).click();
    }

    /**
     * Selecciona todo el texto del campo y lo borra, como lo haría una persona.
     * En Mac se selecciona con Cmd+A y en Windows/Linux con Ctrl+A.
     */
    private static void borrarTodoElTexto(WebElement campo) {
        boolean esMac = System.getProperty("os.name").toLowerCase().contains("mac");
        Keys teclaDeComando = esMac ? Keys.COMMAND : Keys.CONTROL;
        campo.sendKeys(Keys.chord(teclaDeComando, "a"), Keys.BACK_SPACE);
    }
}
