package bo.rutikal.atdd.alan;

import bo.rutikal.atdd.base.PruebaAceptacionBase;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebElement;
import org.testng.Assert;
import org.testng.annotations.Test;

/****************************************/
// Historia de usuario: Como responsable de la plataforma quiero que cada administrador
//   de organización gestione solo las rutas de su alcance y que sus cambios queden
//   auditados, para que ninguna organización altere las líneas de otra.
//
// Caso de prueba (TestLink): RU-12 · Restringir la edición de rutas fuera del alcance (v3)
// Requerimiento: RF-O06 – Ver, crear, editar o eliminar rutas, paradas y horarios solo
//   dentro de sus alcances. RNF-13 – Autorización por rol y alcance: llamar a la API con
//   un usuario sin permiso responde 403. RNF-33 – Trazabilidad de cambios: los cambios
//   del catálogo quedan auditados con el usuario, la fecha, la entidad y los cambios.
// Flujo: F4 · Plataforma y accesos (panel web y API)
//
// Pre-condiciones:
//   - Cuenta de administrador de organización con alcance solo sobre su organización
//     (RUTIKAL_ADMORG_*) y cuenta de super administrador (RUTIKAL_ADMIN_*).
//   - ID de una línea de otra organización (RUTIKAL_RUTA_OTRA_ORG).
//   - Un horario de una línea de su organización (RUTIKAL_HORARIO_ORG_A).
//   - El token del administrador y el endpoint PUT /rutas/{id} de la documentación
//     OpenAPI (http://localhost:8000/docs/api). La prueba hace la llamada que se haría
//     con Postman.
//
// Paso 1. Iniciar sesión con el administrador de organización. -> El panel muestra solo
//         las secciones permitidas para su rol.
// Paso 2. Ir a Líneas. -> Solo aparecen las líneas dentro de sus alcances.
// Paso 3. Ir a Horarios, editar el horario de una de sus líneas y guardar. -> El panel
//         confirma que el cambio se guardó.
// Paso 4. Con el token del administrador, mandar un PUT al endpoint para editar líneas
//         con el ID de la línea de la otra organización. -> La API responde 403.
// Paso 5. Cerrar sesión e iniciar sesión con el super administrador. -> El panel muestra
//         las secciones del super administrador.
// Paso 6. Ir a Auditoría. -> Aparece el cambio de horario con el usuario administrador,
//         la fecha, el horario afectado y el cambio realizado.
// Paso 7. Ir a Líneas y abrir la línea de la otra organización. -> La línea no tiene
//         ningún cambio.
/****************************************/
// Ejecutar: mvn clean test -Dtest=RU12RestringirRutasFueraDeAlcanceTest
// Solo en el entorno local (cambia la frecuencia de un horario de prueba).

public class RU12RestringirRutasFueraDeAlcanceTest extends PruebaAceptacionBase {

    private static final List<String> SOLO_SUPER_ADMIN =
            List.of("/admin/organizaciones", "/admin/usuarios", "/admin/roles", "/admin/auditoria");

    private final HttpClient http = HttpClient.newHttpClient();
    private String api;

    private long seccionesDeSuperAdmin() {
        espera.until(d -> d.findElements(By.xpath("//a[contains(@href,'/admin/')]"))
                .stream().anyMatch(WebElement::isDisplayed));
        return SOLO_SUPER_ADMIN.stream()
                .filter(ruta -> !driver.findElements(By.cssSelector("a[href^='" + ruta + "']")).isEmpty())
                .count();
    }

    private HttpResponse<String> llamar(String metodo, String ruta, String cuerpo, String token) throws Exception {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(URI.create(api + ruta))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .method(metodo, cuerpo == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(cuerpo));
        if (token != null) {
            peticion.header("Authorization", "Bearer " + token);
        }
        return http.send(peticion.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String campo(String json, String nombre) {
        Matcher m = Pattern.compile("\"" + nombre + "\"\\s*:\\s*(\"((?:[^\"\\\\]|\\\\.)*)\"|null)").matcher(json);
        return m.find() ? m.group(2) : null;
    }

    private void cerrarSesion() {
        driver.manage().deleteAllCookies();
        ((JavascriptExecutor) driver).executeScript("window.localStorage.clear(); window.sessionStorage.clear();");
    }

    @Test
    public void elAdministradorSoloGestionaSuAlcanceYQuedaAuditado() throws Exception {

        /********** 1. Preparación de la prueba **********/
        api = config("api.url", "API_URL", "http://localhost:8000/api/v1");
        String correoAdmOrg = requerido("admorg.correo", "RUTIKAL_ADMORG_CORREO");
        String claveAdmOrg = requerido("admorg.clave", "RUTIKAL_ADMORG_CLAVE");
        String rutaAjena = requerido("ruta.otra.org", "RUTIKAL_RUTA_OTRA_ORG");
        String horario = requerido("horario.org.a", "RUTIKAL_HORARIO_ORG_A");
        String intento = "ATDD intento " + System.currentTimeMillis();
        String nombreIdaAntes = campo(llamar("GET", "/rutas/" + rutaAjena, null, null).body(), "nombre_ida");

        /********** 2. Lógica de la prueba **********/
        // Paso 1: sesión del administrador de organización.
        iniciarSesionComo("admorg");
        abrir("/admin");
        long seccionesAjenas = seccionesDeSuperAdmin();

        // Paso 2: Líneas.
        abrir("/admin/rutas");
        visible(By.cssSelector("a[href^='/admin/rutas/'][title='Editar línea']"));
        List<String> lineasListadas = driver.findElements(By.cssSelector("a[href^='/admin/rutas/'][title='Editar línea']"))
                .stream().map(enlace -> enlace.getAttribute("href").replaceAll(".*/admin/rutas/(\\d+).*", "$1")).toList();

        // Paso 3: editar el horario de una de sus líneas.
        abrir("/admin/horarios");
        clicable(By.cssSelector("button[aria-label='Editar " + horario + "']")).click();
        WebElement frecuencia = visible(By.id("horario-frecuencia"));
        String frecuenciaAntes = frecuencia.getAttribute("value");
        String frecuenciaNueva = "15".equals(frecuenciaAntes) ? "20" : "15";
        frecuencia.sendKeys(Keys.chord(Keys.CONTROL, "a"), frecuenciaNueva);
        clicable(boton("Guardar cambios")).click();
        String confirmacion = visible(conTexto("Horario actualizado")).getText();

        // Paso 4: PUT a la línea de otra organización con el token del administrador.
        String loginJson = llamar("POST", "/auth/login",
                "{\"correo\":\"" + correoAdmOrg + "\",\"password\":\"" + claveAdmOrg + "\"}", null).body();
        String token = campo(loginJson, "access_token");
        HttpResponse<String> respuestaPut = llamar("PUT", "/rutas/" + rutaAjena,
                "{\"nombre_ida\":\"" + intento + "\"}", token);

        // Paso 5: cerrar sesión y entrar como super administrador.
        cerrarSesion();
        iniciarSesionComo("admin");
        abrir("/admin");
        long seccionesSuperAdmin = seccionesDeSuperAdmin();

        // Paso 6: Auditoría.
        abrir("/admin/auditoria");
        WebElement evento = visible(By.xpath(
                "(//button[contains(., '" + horario + "') or .//*[contains(., '" + horario + "')]])[1]"));
        String textoEvento = evento.getText();

        // Paso 7: abrir la línea de la otra organización.
        abrir("/admin/rutas/" + rutaAjena);
        visible(By.xpath("//input | //h1"));
        boolean lineaConIntento = driver.getPageSource().contains(intento);
        String nombreIdaDespues = campo(llamar("GET", "/rutas/" + rutaAjena, null, null).body(), "nombre_ida");

        /********** 3. Verificación del resultado esperado (Assert) **********/
        Assert.assertEquals(seccionesAjenas, 0L, "Paso 1: el administrador de organización ve secciones del super administrador");
        Assert.assertFalse(lineasListadas.isEmpty(), "Paso 2: no aparece ninguna línea de su alcance");
        Assert.assertFalse(lineasListadas.contains(rutaAjena),
                "Paso 2: aparece la línea " + rutaAjena + " de otra organización");
        Assert.assertTrue(confirmacion.contains("Horario actualizado"), "Paso 3: el panel no confirmó el cambio");
        Assert.assertEquals(respuestaPut.statusCode(), 403,
                "Paso 4: la API no respondió 403 al editar una línea ajena: " + respuestaPut.body());
        Assert.assertEquals(seccionesSuperAdmin, (long) SOLO_SUPER_ADMIN.size(),
                "Paso 5: el super administrador no ve todas sus secciones");
        Assert.assertTrue(textoEvento.contains("ATDD Admin Org A"),
                "Paso 6: el evento no muestra al administrador que hizo el cambio: " + textoEvento);
        Assert.assertTrue(textoEvento.contains(frecuenciaNueva),
                "Paso 6: el evento no muestra el cambio de frecuencia a " + frecuenciaNueva + ": " + textoEvento);
        Assert.assertFalse(lineaConIntento, "Paso 7: la línea ajena muestra el cambio rechazado");
        Assert.assertEquals(nombreIdaDespues, nombreIdaAntes, "Paso 7: la línea ajena cambió");
    }
}
