package bo.rutikal.atdd.nicole;

import bo.rutikal.atdd.base.PruebaAceptacionBase;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

/****************************************/
// Requerimiento (historia de usuario): RF-O01 – Enviar o reenviar la invitación; el
//   código se muestra una sola vez en el panel. RNF-16 – Invitaciones seguras.
//
// Caso de prueba (TestLink): RU-78 · Reenviar la invitación de un conductor y no volver
//   a mostrar el código
// Prueba de aceptación: verificar que al reenviar la invitación de un conductor con la
//   invitación pendiente, el panel genera un código nuevo de 8 caracteres, distinto del
//   anterior, que vence a los 7 días, y que no se vuelve a mostrar al recargar.
//
// Paso 1. Iniciar sesión con la cuenta de administrador.
//         -> Se muestra el menú del usuario con la opción Panel admin.
// Paso 2. Entrar a Conductores y registrar un conductor de prueba.
//         -> El panel muestra «Invitación emitida» con el código. Anotar ese código.
// Paso 3. Pulsar Listo y buscar al conductor en la lista.
//         -> Aparece con Invitación pendiente, su fecha de vencimiento y el botón
//            Reenviar invitación. El código ya no se muestra.
// Paso 4. Pulsar Reenviar invitación.
//         -> Se muestra un código nuevo de 8 caracteres, distinto del anterior, que
//            vence dentro de 7 días.
// Paso 5. Pulsar Listo y recargar la página.
//         -> El código nuevo ya no se muestra; el conductor sigue en Invitación
//            pendiente con la opción Reenviar invitación.
/****************************************/
// Ejecutar: mvn clean test -Dtest=RU78ReenviarInvitacionConductorTest
// Requiere RUTIKAL_ADMIN_CORREO y RUTIKAL_ADMIN_CLAVE (super administrador o admin de organización).
// Crea un conductor de prueba y lo elimina al terminar (eliminarConductorDePrueba).

public class RU78ReenviarInvitacionConductorTest extends PruebaAceptacionBase {

    private static final String APELLIDO = "Prueba";

    /** Código grande que muestra la ventana «Invitación emitida». */
    private static final By CODIGO_DE_INVITACION =
            By.xpath("//*[contains(@class,'font-mono') and contains(@class,'text-2xl')]");

    /** Texto «Vence dd/mm/aaaa, hh:mm» que aparece justo debajo del código. */
    private static final By VENCIMIENTO_DEL_CODIGO =
            By.xpath("//*[contains(@class,'font-mono') and contains(@class,'text-2xl')]/following-sibling::div[1]");

    /** Botón «Reenviar invitación» buscado DENTRO de una fila (por eso empieza con "."). */
    private static final By BOTON_REENVIAR_EN_LA_FILA =
            By.xpath(".//button[contains(normalize-space(.),'Reenviar invitación')]");

    /** Nombre del conductor que crea la prueba; la limpieza lo usa para eliminarlo. */
    private String nombreDelConductor;

    @Test
    public void alReenviarLaInvitacionSeEmiteUnCodigoNuevoQueSeMuestraUnaSolaVez() {

        /********** 1. Preparación de la prueba **********/
        // Datos únicos para poder repetir la prueba sin chocar con registros anteriores.
        String sufijo = String.valueOf(System.currentTimeMillis());
        String correo = "conductor.reenvio." + sufijo + "@example.com";
        // Paso 1: inicia sesión con la cuenta de administrador.
        iniciarSesionComo("admin");
        nombreDelConductor = "ATDD" + sufijo;
        // Paso 2: registra un conductor de prueba y anota el primer código.
        abrir("/admin/conductores");
        registrarConductor(nombreDelConductor, correo);
        String primerCodigo = leerCodigoDeLaInvitacion();
        cerrarVentanaDeLaInvitacion();

        /********** 2. Lógica de la prueba **********/
        // Paso 3: busca la fila del conductor en la lista.
        String filaAntesDeReenviar = filaDelConductor(correo).getText();
        boolean primerCodigoSeVe = paginaMuestraElTexto(primerCodigo);

        // Paso 4: pulsa «Reenviar invitación» en la fila del conductor.
        filaDelConductor(correo).findElement(BOTON_REENVIAR_EN_LA_FILA).click();
        String codigoNuevo = leerCodigoDeLaInvitacion();
        String vencimientoDelCodigoNuevo = visible(VENCIMIENTO_DEL_CODIGO).getText();

        // Paso 5: cierra la ventana y recarga la página.
        cerrarVentanaDeLaInvitacion();
        driver.navigate().refresh();
        String filaDespuesDeRecargar = filaDelConductor(correo).getText();
        boolean codigoNuevoSeVe = paginaMuestraElTexto(codigoNuevo);
        boolean sigueElBotonReenviar = !filaDelConductor(correo).findElements(BOTON_REENVIAR_EN_LA_FILA).isEmpty();

        /********** 3. Verificación del resultado esperado (Assert) **********/
        // Paso 2: el registro mostró un código.
        Assert.assertFalse(primerCodigo.isEmpty(), "No se mostró el código al registrar al conductor");
        // Paso 3: el conductor está pendiente, con vencimiento, y el código ya no se ve.
        Assert.assertTrue(filaAntesDeReenviar.contains("Invitación pendiente"),
                "El conductor no está en Invitación pendiente: " + filaAntesDeReenviar);
        Assert.assertTrue(filaAntesDeReenviar.contains("Vence"), "No se muestra la fecha de vencimiento");
        Assert.assertFalse(primerCodigoSeVe, "El primer código se sigue mostrando en la lista");
        // Paso 4: código nuevo, de 8 caracteres, distinto, y vence en 7 días.
        Assert.assertEquals(codigoNuevo.length(), 8, "El código nuevo no tiene 8 caracteres: " + codigoNuevo);
        Assert.assertNotEquals(codigoNuevo, primerCodigo, "Al reenviar se mostró el mismo código");
        Assert.assertTrue(vencimientoDelCodigoNuevo.contains(fechaDentroDeSieteDias()),
                "El código nuevo no vence dentro de 7 días: " + vencimientoDelCodigoNuevo);
        // Paso 5: tras recargar, el código nuevo no aparece y se puede volver a reenviar.
        Assert.assertFalse(codigoNuevoSeVe, "El código nuevo se sigue mostrando después de recargar");
        Assert.assertTrue(filaDespuesDeRecargar.contains("Invitación pendiente"),
                "Tras recargar el conductor ya no está en Invitación pendiente");
        Assert.assertTrue(sigueElBotonReenviar, "Tras recargar ya no está la opción Reenviar invitación");
    }

    /**
     * Limpieza: se ejecuta después de la prueba (aunque falle) y antes de que la
     * clase base cierre Chrome. Elimina al conductor de prueba.
     */
    @AfterMethod(alwaysRun = true)
    public void eliminarConductorDePrueba() {
        if (driver == null || nombreDelConductor == null) {
            return; // la prueba se omitió antes de crear datos
        }
        try {
            abrir("/admin/conductores");
            visible(By.tagName("table"));
            By botonEliminar = By.cssSelector(
                    "button[aria-label='Eliminar a " + nombreDelConductor + " " + APELLIDO + "']");
            if (driver.findElements(botonEliminar).isEmpty()) {
                return; // el conductor no llegó a crearse
            }
            clicable(botonEliminar).click();
            clicable(boton("Eliminar conductor")).click();
            visible(conTexto("Conductor eliminado"));
        } catch (RuntimeException e) {
            // La limpieza nunca debe tapar el resultado de la prueba: solo avisa.
            System.err.println("AVISO: no se pudo eliminar al conductor «" + nombreDelConductor
                    + "». Elimínalo a mano en /admin/conductores. Motivo: " + e.getMessage());
        }
    }

    /** Llena el formulario «Registrar conductor» y lo envía. */
    private void registrarConductor(String nombre, String correo) {
        clicable(boton("Registrar conductor")).click();
        campoDelFormulario("Nombre").sendKeys(nombre);
        campoDelFormulario("Apellido").sendKeys(APELLIDO);
        campoDelFormulario("Correo").sendKeys(correo);
        elegirPrimeraOrganizacionSiSePide();
        clicable(boton("Registrar y enviar invitación")).click();
    }

    /** Campo <input> dentro de la etiqueta del formulario que tiene ese texto. */
    private WebElement campoDelFormulario(String etiqueta) {
        return visible(By.xpath("//label[span[normalize-space()='" + etiqueta + "']]//input"));
    }

    /**
     * El super administrador debe elegir la organización del conductor; el
     * administrador de organización no ve ese campo. Si aparece, elige la primera.
     */
    private void elegirPrimeraOrganizacionSiSePide() {
        By listaDeOrganizaciones = By.xpath("//label[span[normalize-space()='Organización']]//select");
        if (driver.findElements(listaDeOrganizaciones).isEmpty()) {
            return;
        }
        espera.until(d -> new Select(d.findElement(listaDeOrganizaciones)).getOptions().size() > 1);
        new Select(visible(listaDeOrganizaciones)).selectByIndex(1);
    }

    /** Espera la ventana «Invitación emitida» y devuelve el código que muestra. */
    private String leerCodigoDeLaInvitacion() {
        visible(conTexto("Invitación emitida"));
        return visible(CODIGO_DE_INVITACION).getText().trim();
    }

    /** Pulsa «Listo» y espera a que se cierre la ventana del código. */
    private void cerrarVentanaDeLaInvitacion() {
        clicable(boton("Listo")).click();
        espera.until(ExpectedConditions.invisibilityOfElementLocated(conTexto("Invitación emitida")));
    }

    /** Fila de la tabla de conductores que contiene el correo indicado. */
    private WebElement filaDelConductor(String correo) {
        return visible(By.xpath("//tr[.//*[contains(normalize-space(.),'" + correo + "')]]"));
    }

    /** true si el texto visible de la página contiene el texto indicado. */
    private boolean paginaMuestraElTexto(String texto) {
        return driver.findElement(By.tagName("body")).getText().contains(texto);
    }

    /** Fecha de hoy + 7 días en La Paz, con el formato del panel (dd/MM/aaaa). */
    private static String fechaDentroDeSieteDias() {
        return LocalDate.now(ZoneId.of("America/La_Paz")).plusDays(7)
                .format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }
}
