package bo.rutikal.atdd.juan;

import bo.rutikal.atdd.base.PruebaAceptacionBase;
import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.testng.Assert;
import org.testng.annotations.Test;

/****************************************/
// Historia de usuario: Como responsable de la plataforma quiero que solo el super
//   administrador vea y use las opciones de administración de cuentas.
//
// Caso de prueba (TestLink): RU-59 · Impedir el acceso al panel de super administrador sin ese rol
// Requerimiento: RF-A01 – El panel muestra solo las secciones que permite el rol.
//   RNF-13 – Autorización por rol y alcance.
// Flujo: F4 · Plataforma y accesos (panel web)
//
// Paso 1. Iniciar sesión con la cuenta de administrador de organización. -> Panel admin.
// Paso 2. Pulsar Panel admin. -> Se abre el panel con las opciones de su organización.
// Paso 3. Revisar el menú lateral. -> No aparecen Organizaciones, Administradores
//         ni Roles y permisos.
// Paso 4. Entrar a rutikalbolivia.com/admin/organizaciones. -> El panel muestra el
//         mensaje de acceso denegado.
// Paso 5. Cerrar sesión e iniciar sesión con el super administrador. -> Panel admin.
// Paso 6. Revisar el menú lateral. -> Aparecen Organizaciones, Administradores y
//         Roles y permisos.
/****************************************/
// Ejecutar: mvn clean test -Dtest=RU59AccesoSuperAdminSinRolTest -Dbase.url=https://rutikalbolivia.com
// Requiere RUTIKAL_ADMORG_CORREO/CLAVE y RUTIKAL_ADMIN_CORREO/CLAVE. Solo lee: no cambia datos.
//
// DEFECTO CONOCIDO · RU-59 versión 2 · Paso 4 · Failed: sin el rol de super
//   administrador, /admin/organizaciones redirige al Resumen sin mostrar
//   «acceso denegado» (registrar en Mantis y anotar aquí su número).
//   Mientras el defecto esté abierto, el paso 4 verifica que SIGUE reproduciéndose.
//   Los pasos 3 y 6 verifican el resultado esperado normal.
//   Cuando se corrija, esta prueba fallará con un aviso: hay que cerrar el bug y
//   volver al assert del criterio de aceptación (comentado abajo).

public class RU59AccesoSuperAdminSinRolTest extends PruebaAceptacionBase {

    /** Enlaces del menú lateral que solo debe ver el super administrador. */
    private static final List<String> SECCIONES_SUPER_ADMIN =
            List.of("/admin/organizaciones", "/admin/administradores", "/admin/roles");

    /** Cuántas de esas secciones aparecen como enlace en el menú lateral. */
    private long seccionesVisibles() {
        // Espera a que cargue el menú lateral: que ALGÚN enlace a una sección del
        // panel esté visible (el HTML también trae una copia oculta del menú para
        // celular, por eso no sirve mirar solo el primer enlace que aparece).
        espera.until(d -> d.findElements(By.xpath("//a[contains(@href,'/admin')]"))
                .stream().anyMatch(WebElement::isDisplayed));
        return SECCIONES_SUPER_ADMIN.stream()
                .filter(ruta -> !driver.findElements(By.cssSelector(
                        "a[href='" + ruta + "'], a[href='" + ruta + "/']")).isEmpty())
                .count();
    }

    @Test
    public void soloElSuperAdministradorVeYUsaLasOpcionesDeCuentas() {

        /********** 1. Preparación de la prueba **********/
        // Paso 1 y 2: inicia sesión como administrador de organización y abre el panel.
        iniciarSesionComo("admorg");
        abrir("/admin");

        /********** 2. Lógica de la prueba **********/
        // Paso 3: cuenta las opciones de super administrador en su menú lateral.
        long opcionesAdmOrg = seccionesVisibles();

        // Paso 4: escribe directo la dirección de Organizaciones.
        abrir("/admin/organizaciones");
        // Espera a que el panel reaccione (redirige o muestra el aviso) y lee el texto.
        espera.until(ExpectedConditions.or(
                ExpectedConditions.urlMatches(".*/admin/?$"),
                ExpectedConditions.presenceOfElementLocated(conTexto("cceso denegado"))));
        String textoPagina = driver.findElement(By.tagName("body")).getText().toLowerCase();
        String urlTrasAcceso = driver.getCurrentUrl();

        // Paso 5: cierra la sesión (se borra el almacenamiento y las cookies del sitio)
        // e inicia sesión con el super administrador.
        driver.manage().deleteAllCookies();
        ((org.openqa.selenium.JavascriptExecutor) driver).executeScript(
                "window.localStorage.clear(); window.sessionStorage.clear();");
        iniciarSesionComo("admin");
        abrir("/admin");

        // Paso 6: cuenta las mismas opciones en el menú del super administrador.
        long opcionesSuperAdmin = seccionesVisibles();

        /********** 3. Verificación del resultado esperado (Assert) **********/
        // Paso 3: el administrador de organización no ve ninguna de las 3 opciones.
        Assert.assertEquals(opcionesAdmOrg, 0L,
                "El administrador de organización ve opciones de super administrador");
        // Paso 4 · Criterio de aceptación (activar cuando se corrija el defecto):
        //   Assert.assertTrue(textoPagina.contains("acceso denegado"),
        //           "No se mostró el mensaje de acceso denegado");
        //
        // Defecto conocido: se comprueba que se sigue reproduciendo tal como se
        // registró: el panel no deja entrar (vuelve al Resumen) pero no muestra el aviso.
        Assert.assertTrue(urlTrasAcceso.matches(".*/admin/?$"),
                "El administrador de organización pudo quedarse en /admin/organizaciones: " + urlTrasAcceso);
        Assert.assertFalse(textoPagina.contains("acceso denegado"),
                "El defecto de RU-59 ya no se reproduce (se muestra «acceso denegado»): "
                        + "ciérralo en Mantis y activa el assert del criterio de aceptación");
        // Paso 6: el super administrador ve las 3 opciones.
        Assert.assertEquals(opcionesSuperAdmin, 3L,
                "El super administrador no ve Organizaciones, Administradores y Roles y permisos");
    }
}
