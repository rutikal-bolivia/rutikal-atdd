package bo.rutikal.atdd.base;

import io.github.bonigarcia.wdm.WebDriverManager;
import java.net.MalformedURLException;
import java.net.URL;
import java.time.Duration;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.SkipException;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;

/**
 * Base común de las pruebas de aceptación de Rutikal.
 *
 * Abre un Chrome limpio antes de cada prueba y lo cierra al terminar, y ofrece
 * ayudas para localizar elementos por su texto, escribir en campos de React e
 * iniciar sesión en el panel. La URL y las credenciales se leen de
 * propiedades (-Dbase.url=...) o variables de entorno: nunca van en el código.
 */
@org.testng.annotations.Listeners(CapturaAlFallar.class)
public abstract class PruebaAceptacionBase {

    protected WebDriver driver;
    protected WebDriverWait espera;
    protected String baseUrl;
    /** Milisegundos de pausa tras cada acción (modo lento para ver la prueba en pantalla). */
    protected long pausaMs;

    @BeforeMethod(alwaysRun = true)
    public void abrirNavegador() throws MalformedURLException {
        baseUrl = config("base.url", "BASE_URL", "http://localhost:3000").replaceAll("/+$", "");

        ChromeOptions opciones = new ChromeOptions();
        opciones.addArguments("--window-size=1366,900", "--lang=es-BO");
        boolean sinVentana = Boolean.parseBoolean(config("headless", "HEADLESS", "false"));
        if (sinVentana) {
            opciones.addArguments("--headless=new");
        }
        // Modo lento: con ventana, por defecto 1,5 s entre acciones para poder
        // seguir la prueba con la vista. Se cambia con -Dpausa.ms=... o PAUSA_MS
        // en el .env (0 = velocidad normal). Sin ventana no tiene sentido pausar.
        pausaMs = Long.parseLong(config("pausa.ms", "PAUSA_MS", sinVentana ? "0" : "1500"));
        configurarNavegador(opciones);

        String remoto = config("remote.url", "REMOTE_URL", "");
        if (remoto.isEmpty()) {
            WebDriverManager.chromedriver().setup();
            driver = new ChromeDriver(opciones);
        } else {
            driver = new RemoteWebDriver(new URL(remoto), opciones);
        }
        // Espera máxima de cada paso. Producción a veces responde lento, por eso 30 s:
        // si el elemento aparece antes, la prueba sigue de inmediato.
        espera = new WebDriverWait(driver, Duration.ofSeconds(30));
    }

    @AfterMethod(alwaysRun = true)
    public void cerrarNavegador() {
        if (driver != null) {
            driver.quit();
        }
    }

    /**
     * Guarda una captura de la pantalla en target/capturas/ con el sitio tal como
     * quedó al fallar (sirve como evidencia). La llama {@link CapturaAlFallar}
     * en el instante del fallo, antes de la limpieza de datos y del cierre de Chrome.
     */
    void guardarCaptura() {
        if (driver == null) {
            return;
        }
        try {
            java.nio.file.Path carpeta = java.nio.file.Path.of("target", "capturas");
            java.nio.file.Files.createDirectories(carpeta);
            java.nio.file.Path archivo = carpeta.resolve(
                    getClass().getSimpleName() + "-" + System.currentTimeMillis() + ".png");
            byte[] png = ((org.openqa.selenium.TakesScreenshot) driver)
                    .getScreenshotAs(org.openqa.selenium.OutputType.BYTES);
            java.nio.file.Files.write(archivo, png);
            System.out.println("  -> Captura del fallo: " + archivo.toAbsolutePath()
                    + " (URL: " + driver.getCurrentUrl() + ")");
        } catch (Exception e) {
            System.err.println("AVISO: no se pudo guardar la captura: " + e.getMessage());
        }
    }

    /** Punto de extensión: una prueba puede ajustar Chrome (celular, red, descargas). */
    protected void configurarNavegador(ChromeOptions opciones) {
    }

    /** Abre una ruta del sitio, por ejemplo abrir("/lineas"). */
    protected void abrir(String ruta) {
        System.out.println("  -> Abriendo " + baseUrl + ruta);
        driver.get(baseUrl + ruta);
        pausar();
    }

    /** Espera a que el elemento se vea, lo resalta y hace la pausa del modo lento. */
    protected WebElement visible(By localizador) {
        WebElement elemento = espera.until(ExpectedConditions.visibilityOfElementLocated(localizador));
        resaltar(elemento);
        return elemento;
    }

    /** Espera a que el elemento se pueda pulsar, lo resalta y hace la pausa del modo lento. */
    protected WebElement clicable(By localizador) {
        WebElement elemento = espera.until(ExpectedConditions.elementToBeClickable(localizador));
        resaltar(elemento);
        return elemento;
    }

    /**
     * Modo lento: dibuja un borde naranja alrededor del elemento que la prueba
     * va a usar y espera {@code pausaMs}, para que se vea qué hace cada paso.
     * No cambia el resultado de la prueba: solo la hace visible.
     */
    protected void resaltar(WebElement elemento) {
        if (pausaMs <= 0) {
            return;
        }
        try {
            ((JavascriptExecutor) driver).executeScript(
                    "arguments[0].scrollIntoView({block:'center'});"
                            + "arguments[0].style.outline='3px solid #f97316';"
                            + "arguments[0].style.outlineOffset='2px';",
                    elemento);
        } catch (RuntimeException ignorada) {
            // Si el elemento cambió justo en ese momento, solo se omite el resaltado.
        }
        pausar();
    }

    /** Detiene la prueba {@code pausaMs} milisegundos (0 = no espera). */
    protected void pausar() {
        if (pausaMs <= 0) {
            return;
        }
        try {
            Thread.sleep(pausaMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Botón cuyo texto visible contiene el indicado, por ejemplo boton("Guardar"). */
    protected static By boton(String texto) {
        return By.xpath("//button[contains(normalize-space(.), " + literal(texto) + ")]");
    }

    /** Elemento cuyo texto propio contiene el indicado (mensajes, avisos, títulos). */
    protected static By conTexto(String texto) {
        return By.xpath("//*[contains(normalize-space(text()), " + literal(texto) + ")]");
    }

    /** Escribe en un campo controlado por React (útil en los campos de fecha). */
    protected void escribirValor(WebElement campo, String valor) {
        ((JavascriptExecutor) driver).executeScript(
                "const asignar = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set;"
                        + "asignar.call(arguments[0], arguments[1]);"
                        + "arguments[0].dispatchEvent(new Event('input', { bubbles: true }));",
                campo, valor);
    }

    /** Inicia sesión en el panel y espera a salir de la pantalla de login. */
    protected void iniciarSesion(String correo, String contrasena) {
        abrir("/login");
        visible(By.id("login-email")).sendKeys(correo);
        driver.findElement(By.id("login-password")).sendKeys(contrasena);
        driver.findElement(By.cssSelector("button[type='submit']")).click();
        // La sesión queda iniciada cuando el sitio muestra «Bienvenido, ...» o sale
        // de /login. En producción el salto al panel a veces tarda más de 15 s, así
        // que aquí se espera hasta 45 s. Después, cada prueba abre la página que necesita.
        new WebDriverWait(driver, Duration.ofSeconds(45)).until(d ->
                !d.getCurrentUrl().contains("/login")
                        || !d.findElements(conTexto("Bienvenido")).isEmpty());
    }

    /**
     * Inicia sesión con una cuenta de prueba del entorno local. El perfil es
     * "admin", "operador" o "admorg": lee RUTIKAL_ADMIN_CORREO y
     * RUTIKAL_ADMIN_CLAVE (o -Dadmin.correo / -Dadmin.clave), etc.
     */
    protected void iniciarSesionComo(String perfil) {
        String variable = "RUTIKAL_" + perfil.toUpperCase();
        iniciarSesion(requerido(perfil + ".correo", variable + "_CORREO"),
                requerido(perfil + ".clave", variable + "_CLAVE"));
    }

    /** Texto único para los datos que crea una prueba, p. ej. unico("ATDD Org"). */
    protected static String unico(String prefijo) {
        return prefijo + " " + System.currentTimeMillis();
    }

    /**
     * Lee -Dpropiedad; si no está, la variable de entorno; si tampoco, el archivo
     * .env de la carpeta del proyecto; y si no aparece en ningún lado, el valor por defecto.
     */
    protected static String config(String propiedad, String variable, String porDefecto) {
        String valor = System.getProperty(propiedad);
        if (valor == null || valor.isBlank()) {
            valor = System.getenv(variable);
        }
        if (valor == null || valor.isBlank()) {
            valor = ARCHIVO_ENV.get(variable);
        }
        return valor == null || valor.isBlank() ? porDefecto : valor.trim();
    }

    /** Variables del archivo .env (está en .gitignore: nunca se sube a GitHub). */
    private static final java.util.Map<String, String> ARCHIVO_ENV = leerArchivoEnv();

    /** Lee líneas CLAVE=valor del .env; ignora líneas vacías, comentarios (#) y comillas. */
    private static java.util.Map<String, String> leerArchivoEnv() {
        java.util.Map<String, String> valores = new java.util.HashMap<>();
        java.nio.file.Path ruta = java.nio.file.Path.of(".env");
        if (!java.nio.file.Files.exists(ruta)) {
            return valores;
        }
        try {
            for (String linea : java.nio.file.Files.readAllLines(ruta, java.nio.charset.StandardCharsets.UTF_8)) {
                linea = linea.strip().replaceFirst("^export\\s+", "");
                int igual = linea.indexOf('=');
                if (linea.isEmpty() || linea.startsWith("#") || igual < 1) {
                    continue;
                }
                String valor = linea.substring(igual + 1).strip().replaceAll("^[\"']|[\"']$", "");
                valores.put(linea.substring(0, igual).strip(), valor);
            }
        } catch (java.io.IOException e) {
            System.err.println("AVISO: no se pudo leer .env: " + e.getMessage());
        }
        return valores;
    }

    /** Dato que no puede ir en el código (credenciales, datos personales). Si falta, la prueba se omite. */
    protected static String requerido(String propiedad, String variable) {
        String valor = config(propiedad, variable, "");
        if (valor.isEmpty()) {
            throw new SkipException("Falta -D" + propiedad + " (o la variable de entorno " + variable + ")");
        }
        return valor;
    }

    private static String literal(String texto) {
        if (!texto.contains("'")) {
            return "'" + texto + "'";
        }
        return "concat('" + texto.replace("'", "', \"'\", '") + "')";
    }
}
