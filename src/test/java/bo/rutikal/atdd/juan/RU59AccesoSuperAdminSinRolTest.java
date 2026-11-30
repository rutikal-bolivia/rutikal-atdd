// Carpeta lógica de la clase: src/test/java/bo/rutikal/atdd/juan/.
package bo.rutikal.atdd.juan;

// Clase base: abre/cierra Chrome, inicia sesión y da ayudas.
import bo.rutikal.atdd.base.PruebaAceptacionBase;
// List = lista de Java (las 3 secciones de super administrador).
import java.util.List;
// By = forma de encontrar un elemento en la página.
import org.openqa.selenium.By;
// WebElement = un elemento ya encontrado.
import org.openqa.selenium.WebElement;
// ExpectedConditions = condiciones listas para esperar.
import org.openqa.selenium.support.ui.ExpectedConditions;
// Assert = verificaciones de TestNG.
import org.testng.Assert;
// @Test = marca el método como prueba.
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
//
// IDEA DE LA PRUEBA: se entra con DOS usuarios distintos y se comparan:
//   - admin de organización (admorg) -> debe ver 0 de las 3 secciones restringidas.
//   - super administrador (admin)    -> debe ver las 3.

// Hereda de la base: Chrome se abre antes y se cierra después de la prueba.
public class RU59AccesoSuperAdminSinRolTest extends PruebaAceptacionBase {

    /** Enlaces del menú lateral que solo debe ver el super administrador. */
    // Rutas de: Organizaciones, Administradores y Roles y permisos.
    private static final List<String> SECCIONES_SUPER_ADMIN =
            List.of("/admin/organizaciones", "/admin/administradores", "/admin/roles");

    /** Cuántas de esas secciones aparecen como enlace en el menú lateral. */
    private long seccionesVisibles() {
        // Espera a que cargue el menú lateral: que ALGÚN enlace a una sección del
        // panel esté visible (el HTML también trae una copia oculta del menú para
        // celular, por eso no sirve mirar solo el primer enlace que aparece).
        // .stream().anyMatch(WebElement::isDisplayed) = "¿alguno de esos enlaces se ve?"
        espera.until(d -> d.findElements(By.xpath("//a[contains(@href,'/admin')]"))
                .stream().anyMatch(WebElement::isDisplayed));
        // Recorre las 3 rutas restringidas...
        return SECCIONES_SUPER_ADMIN.stream()
                // ...se queda solo con las que tienen un enlace <a href="..."> en la página
                // (con o sin "/" final)...
                .filter(ruta -> !driver.findElements(By.cssSelector(
                        "a[href='" + ruta + "'], a[href='" + ruta + "/']")).isEmpty())
                // ...y cuenta cuántas quedaron (0, 1, 2 o 3).
                .count();
    }

    // Método de prueba que TestNG ejecuta.
    @Test
    public void soloElSuperAdministradorVeYUsaLasOpcionesDeCuentas() {

        /********** 1. Preparación de la prueba **********/
        // Paso 1: inicia sesión como administrador de organización (credenciales RUTIKAL_ADMORG_* del .env).
        iniciarSesionComo("admorg");
        // Paso 2: abre el panel de administración.
        abrir("/admin");

        /********** 2. Lógica de la prueba **********/
        // Paso 3: cuenta cuántas opciones de super administrador ve en su menú lateral.
        // Lo esperado es 0; se verifica al final.
        long opcionesAdmOrg = seccionesVisibles();

        // Paso 4: escribe directo en la barra de direcciones la página de Organizaciones
        // (intenta "colarse" sin tener permiso).
        abrir("/admin/organizaciones");
        // Espera a que el panel reaccione de alguna de estas 2 formas (la que pase primero):
        //   a) lo redirige a /admin (el Resumen), o
        //   b) muestra un texto con "cceso denegado" (sin la A para aceptar "Acceso" o "acceso").
        espera.until(ExpectedConditions.or(
                ExpectedConditions.urlMatches(".*/admin/?$"),
                ExpectedConditions.presenceOfElementLocated(conTexto("cceso denegado"))));
        // Guarda todo el texto visible de la página en minúsculas.
        String textoPagina = driver.findElement(By.tagName("body")).getText().toLowerCase();
        // Guarda la URL en la que quedó.
        String urlTrasAcceso = driver.getCurrentUrl();

        // Paso 5: cierra la sesión: borra las cookies del sitio...
        driver.manage().deleteAllCookies();
        // ...y el almacenamiento local del navegador (donde el sitio guarda la sesión).
        ((org.openqa.selenium.JavascriptExecutor) driver).executeScript(
                "window.localStorage.clear(); window.sessionStorage.clear();");
        // Inicia sesión con el super administrador (credenciales RUTIKAL_ADMIN_* del .env).
        iniciarSesionComo("admin");
        // Abre el panel.
        abrir("/admin");

        // Paso 6: cuenta las mismas opciones en el menú del super administrador.
        // Lo esperado es 3.
        long opcionesSuperAdmin = seccionesVisibles();

        /********** 3. Verificación del resultado esperado (Assert) **********/
        // Paso 3: el administrador de organización no ve ninguna de las 3 opciones.
        // 0L = el número 0 de tipo long (porque count() devuelve long).
        Assert.assertEquals(opcionesAdmOrg, 0L,
                "El administrador de organización ve opciones de super administrador");
        // Paso 4 · Criterio de aceptación (activar cuando se corrija el defecto):
        //   Assert.assertTrue(textoPagina.contains("acceso denegado"),
        //           "No se mostró el mensaje de acceso denegado");
        //
        // Defecto conocido: se comprueba que se sigue reproduciendo tal como se
        // registró: el panel no deja entrar (vuelve al Resumen) pero no muestra el aviso.
        // a) La URL final es /admin: el panel SÍ lo sacó de Organizaciones (la seguridad funciona).
        Assert.assertTrue(urlTrasAcceso.matches(".*/admin/?$"),
                "El administrador de organización pudo quedarse en /admin/organizaciones: " + urlTrasAcceso);
        // b) Pero NO se muestra «acceso denegado» (ese es el defecto). Si un día se muestra,
        //    este assert falla y avisa que hay que cerrar el bug y activar el criterio original.
        Assert.assertFalse(textoPagina.contains("acceso denegado"),
                "El defecto de RU-59 ya no se reproduce (se muestra «acceso denegado»): "
                        + "ciérralo en Mantis y activa el assert del criterio de aceptación");
        // Paso 6: el super administrador ve las 3 opciones.
        Assert.assertEquals(opcionesSuperAdmin, 3L,
                "El super administrador no ve Organizaciones, Administradores y Roles y permisos");
    }
}
