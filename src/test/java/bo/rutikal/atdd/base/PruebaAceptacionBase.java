// Carpeta lógica de la clase: src/test/java/bo/rutikal/atdd/base/.
package bo.rutikal.atdd.base;

// WebDriverManager descarga automáticamente el chromedriver que corresponde a tu Chrome.
import io.github.bonigarcia.wdm.WebDriverManager;
// Error que puede lanzar new URL(...) si la dirección está mal escrita.
import java.net.MalformedURLException;
// URL = dirección web (se usa solo para Selenium remoto).
import java.net.URL;
// Duration = cantidad de tiempo (ej. 30 segundos).
import java.time.Duration;
// By = forma de encontrar un elemento en la página.
import org.openqa.selenium.By;
// JavascriptExecutor = permite ejecutar JavaScript dentro de la página.
import org.openqa.selenium.JavascriptExecutor;
// WebDriver = el "control remoto" del navegador (abrir páginas, buscar elementos...).
import org.openqa.selenium.WebDriver;
// WebElement = un elemento encontrado en la página.
import org.openqa.selenium.WebElement;
// ChromeDriver = WebDriver específico para Google Chrome.
import org.openqa.selenium.chrome.ChromeDriver;
// ChromeOptions = opciones con las que se abre Chrome (tamaño, idioma, sin ventana...).
import org.openqa.selenium.chrome.ChromeOptions;
// RemoteWebDriver = WebDriver que maneja un Chrome en otra máquina (Selenium Grid).
import org.openqa.selenium.remote.RemoteWebDriver;
// ExpectedConditions = condiciones listas para esperar.
import org.openqa.selenium.support.ui.ExpectedConditions;
// WebDriverWait = "espera inteligente": revisa una condición hasta que se cumpla o se acabe el tiempo.
import org.openqa.selenium.support.ui.WebDriverWait;
// SkipException = excepción de TestNG que marca la prueba como OMITIDA (no como fallida).
import org.testng.SkipException;
// @AfterMethod = se ejecuta después de cada prueba.
import org.testng.annotations.AfterMethod;
// @BeforeMethod = se ejecuta antes de cada prueba.
import org.testng.annotations.BeforeMethod;

/**
 * Base común de las pruebas de aceptación de Rutikal.
 *
 * Abre un Chrome limpio antes de cada prueba y lo cierra al terminar, y ofrece
 * ayudas para localizar elementos por su texto, escribir en campos de React e
 * iniciar sesión en el panel. La URL y las credenciales se leen de
 * propiedades (-Dbase.url=...) o variables de entorno: nunca van en el código.
 *
 * Todas las pruebas (RU50, RU51, ...) hacen "extends PruebaAceptacionBase",
 * así heredan estos métodos y no tienen que repetirlos.
 */
// Registra el listener que guarda una captura de pantalla cuando una prueba falla.
@org.testng.annotations.Listeners(CapturaAlFallar.class)
// "abstract" = no se ejecuta sola; solo sirve como base para otras clases.
public abstract class PruebaAceptacionBase {

    // El navegador que maneja la prueba. "protected" = las clases hijas pueden usarlo.
    protected WebDriver driver;
    // Espera estándar de 30 s que usan visible(), clicable() y las pruebas.
    protected WebDriverWait espera;
    // Dirección del sitio, ej. "https://rutikalbolivia.com" o "http://localhost:3000".
    protected String baseUrl;
    /** Milisegundos de pausa tras cada acción (modo lento para ver la prueba en pantalla). */
    protected long pausaMs;

    // Se ejecuta ANTES de cada @Test. alwaysRun = true: siempre, aunque haya grupos/filtros.
    @BeforeMethod(alwaysRun = true)
    public void abrirNavegador() throws MalformedURLException {
        // Lee la URL del sitio (-Dbase.url, BASE_URL o .env); si no hay, usa localhost:3000.
        // replaceAll("/+$", "") quita las barras "/" del final para no tener "//" al armar rutas.
        baseUrl = config("base.url", "BASE_URL", "http://localhost:3000").replaceAll("/+$", "");

        // Crea las opciones de Chrome.
        ChromeOptions opciones = new ChromeOptions();
        // Ventana de 1366x900 (laptop común) e idioma español de Bolivia.
        opciones.addArguments("--window-size=1366,900", "--lang=es-BO");
        // ¿Correr sin ventana? (-Dheadless=true). Por defecto "false" = se ve la ventana.
        boolean sinVentana = Boolean.parseBoolean(config("headless", "HEADLESS", "false"));
        // Si se pidió sin ventana...
        if (sinVentana) {
            // ...Chrome corre en segundo plano (útil en servidores o para ir más rápido).
            opciones.addArguments("--headless=new");
        }
        // Modo lento: con ventana, por defecto 1,5 s entre acciones para poder
        // seguir la prueba con la vista. Se cambia con -Dpausa.ms=... o PAUSA_MS
        // en el .env (0 = velocidad normal). Sin ventana no tiene sentido pausar.
        pausaMs = Long.parseLong(config("pausa.ms", "PAUSA_MS", sinVentana ? "0" : "1500"));
        // Deja que la prueba hija ajuste Chrome (RU51 lo convierte en celular aquí).
        configurarNavegador(opciones);

        // ¿Se usa un Chrome remoto? (-Dremote.url=...). Por defecto vacío = Chrome local.
        String remoto = config("remote.url", "REMOTE_URL", "");
        // Si no hay remoto...
        if (remoto.isEmpty()) {
            // ...descarga/configura el chromedriver correcto...
            WebDriverManager.chromedriver().setup();
            // ...y abre Chrome en esta computadora.
            driver = new ChromeDriver(opciones);
        } else {
            // Si hay remoto, se conecta al Chrome de esa dirección.
            driver = new RemoteWebDriver(new URL(remoto), opciones);
        }
        // Espera máxima de cada paso. Producción a veces responde lento, por eso 30 s:
        // si el elemento aparece antes, la prueba sigue de inmediato.
        espera = new WebDriverWait(driver, Duration.ofSeconds(30));
    }

    // Se ejecuta DESPUÉS de cada @Test (aunque falle).
    @AfterMethod(alwaysRun = true)
    public void cerrarNavegador() {
        // Si Chrome llegó a abrirse...
        if (driver != null) {
            // ...lo cierra por completo (todas las ventanas y el proceso).
            driver.quit();
        }
    }

    /**
     * Guarda una captura de la pantalla en target/capturas/ con el sitio tal como
     * quedó al fallar (sirve como evidencia). La llama {@link CapturaAlFallar}
     * en el instante del fallo, antes de la limpieza de datos y del cierre de Chrome.
     */
    void guardarCaptura() {
        // Si no hay navegador, no hay nada que capturar.
        if (driver == null) {
            return;
        }
        try {
            // Carpeta destino: target/capturas.
            java.nio.file.Path carpeta = java.nio.file.Path.of("target", "capturas");
            // La crea si no existe.
            java.nio.file.Files.createDirectories(carpeta);
            // Nombre del archivo: <NombreDeLaClase>-<hora en ms>.png, ej. RU51SitioDesdeCelularTest-1732912345678.png
            java.nio.file.Path archivo = carpeta.resolve(
                    getClass().getSimpleName() + "-" + System.currentTimeMillis() + ".png");
            // Le pide a Chrome la captura de pantalla como bytes de imagen PNG.
            byte[] png = ((org.openqa.selenium.TakesScreenshot) driver)
                    .getScreenshotAs(org.openqa.selenium.OutputType.BYTES);
            // Escribe la imagen en el archivo.
            java.nio.file.Files.write(archivo, png);
            // Muestra en consola dónde quedó la captura y en qué URL estaba la prueba.
            System.out.println("  -> Captura del fallo: " + archivo.toAbsolutePath()
                    + " (URL: " + driver.getCurrentUrl() + ")");
        } catch (Exception e) {
            // Si no se pudo guardar, solo avisa (no cambia el resultado de la prueba).
            System.err.println("AVISO: no se pudo guardar la captura: " + e.getMessage());
        }
    }

    /** Punto de extensión: una prueba puede ajustar Chrome (celular, red, descargas). */
    // Vacío a propósito. Una clase hija lo sobrescribe con @Override si necesita algo especial.
    protected void configurarNavegador(ChromeOptions opciones) {
    }

    /** Abre una ruta del sitio, por ejemplo abrir("/lineas"). */
    protected void abrir(String ruta) {
        // Imprime en consola qué página se está abriendo (sirve para seguir la prueba).
        System.out.println("  -> Abriendo " + baseUrl + ruta);
        // Navega a la dirección completa, ej. https://rutikalbolivia.com/lineas.
        driver.get(baseUrl + ruta);
        // Pausa del modo lento.
        pausar();
    }

    /** Espera a que el elemento se vea, lo resalta y hace la pausa del modo lento. */
    protected WebElement visible(By localizador) {
        // Espera hasta 30 s a que el elemento exista Y se vea en pantalla. Si no, lanza error (la prueba falla).
        WebElement elemento = espera.until(ExpectedConditions.visibilityOfElementLocated(localizador));
        // Le dibuja un borde naranja y hace la pausa del modo lento.
        resaltar(elemento);
        // Devuelve el elemento para usarlo (leer texto, hacer clic, escribir...).
        return elemento;
    }

    /** Espera a que el elemento se pueda pulsar, lo resalta y hace la pausa del modo lento. */
    protected WebElement clicable(By localizador) {
        // Espera hasta 30 s a que el elemento se vea y esté habilitado para hacer clic.
        WebElement elemento = espera.until(ExpectedConditions.elementToBeClickable(localizador));
        // Borde naranja + pausa.
        resaltar(elemento);
        // Devuelve el elemento (normalmente se le hace .click() enseguida).
        return elemento;
    }

    /**
     * Modo lento: dibuja un borde naranja alrededor del elemento que la prueba
     * va a usar y espera {@code pausaMs}, para que se vea qué hace cada paso.
     * No cambia el resultado de la prueba: solo la hace visible.
     */
    protected void resaltar(WebElement elemento) {
        // Si no hay modo lento (pausa 0), no hace nada.
        if (pausaMs <= 0) {
            return;
        }
        try {
            // Ejecuta JavaScript sobre el elemento (arguments[0]):
            ((JavascriptExecutor) driver).executeScript(
                    // lo lleva al centro de la pantalla,
                    "arguments[0].scrollIntoView({block:'center'});"
                            // le pone un borde naranja de 3 px,
                            + "arguments[0].style.outline='3px solid #f97316';"
                            // separado 2 px del elemento.
                            + "arguments[0].style.outlineOffset='2px';",
                    elemento);
        } catch (RuntimeException ignorada) {
            // Si el elemento cambió justo en ese momento, solo se omite el resaltado.
        }
        // Pausa del modo lento.
        pausar();
    }

    /** Detiene la prueba {@code pausaMs} milisegundos (0 = no espera). */
    protected void pausar() {
        // Sin modo lento, no espera.
        if (pausaMs <= 0) {
            return;
        }
        try {
            // Duerme el hilo de la prueba esa cantidad de milisegundos.
            Thread.sleep(pausaMs);
        } catch (InterruptedException e) {
            // Si alguien interrumpe la espera, se respeta la interrupción (buena práctica en Java).
            Thread.currentThread().interrupt();
        }
    }

    /** Botón cuyo texto visible contiene el indicado, por ejemplo boton("Guardar"). */
    protected static By boton(String texto) {
        // XPath: cualquier <button> cuyo texto (sin espacios sobrantes) CONTENGA el texto dado.
        return By.xpath("//button[contains(normalize-space(.), " + literal(texto) + ")]");
    }

    /** Elemento cuyo texto propio contiene el indicado (mensajes, avisos, títulos). */
    protected static By conTexto(String texto) {
        // XPath: cualquier elemento (*) cuyo texto propio contenga el texto dado.
        return By.xpath("//*[contains(normalize-space(text()), " + literal(texto) + ")]");
    }

    /** Escribe en un campo controlado por React (útil en los campos de fecha). */
    protected void escribirValor(WebElement campo, String valor) {
        // React guarda el valor de los campos en su propio estado. Si se cambia el
        // valor "a la fuerza", React no se entera. Este JavaScript:
        ((JavascriptExecutor) driver).executeScript(
                // 1) toma el "setter" original del valor de un <input>,
                "const asignar = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set;"
                        // 2) asigna el valor nuevo (arguments[1]) al campo (arguments[0]),
                        + "asignar.call(arguments[0], arguments[1]);"
                        // 3) dispara el evento "input" para que React se entere del cambio.
                        + "arguments[0].dispatchEvent(new Event('input', { bubbles: true }));",
                campo, valor);
    }

    /** Inicia sesión en el panel y espera a salir de la pantalla de login. */
    protected void iniciarSesion(String correo, String contrasena) {
        // Abre la página de login.
        abrir("/login");
        // Espera el campo de correo (id="login-email") y escribe el correo.
        visible(By.id("login-email")).sendKeys(correo);
        // Escribe la contraseña en su campo (id="login-password").
        driver.findElement(By.id("login-password")).sendKeys(contrasena);
        // Pulsa el botón de enviar del formulario.
        driver.findElement(By.cssSelector("button[type='submit']")).click();
        // La sesión queda iniciada cuando el sitio muestra «Bienvenido, ...» o sale
        // de /login. En producción el salto al panel a veces tarda más de 15 s, así
        // que aquí se espera hasta 45 s. Después, cada prueba abre la página que necesita.
        new WebDriverWait(driver, Duration.ofSeconds(45)).until(d ->
                // La URL ya no contiene /login...
                !d.getCurrentUrl().contains("/login")
                        // ...o aparece un texto con "Bienvenido".
                        || !d.findElements(conTexto("Bienvenido")).isEmpty());
    }

    /**
     * Inicia sesión con una cuenta de prueba del entorno local. El perfil es
     * "admin", "operador" o "admorg": lee RUTIKAL_ADMIN_CORREO y
     * RUTIKAL_ADMIN_CLAVE (o -Dadmin.correo / -Dadmin.clave), etc.
     */
    protected void iniciarSesionComo(String perfil) {
        // Arma el prefijo de las variables, ej. "admin" -> "RUTIKAL_ADMIN".
        String variable = "RUTIKAL_" + perfil.toUpperCase();
        // Lee correo y clave (si falta alguno, requerido() OMITE la prueba) e inicia sesión.
        iniciarSesion(requerido(perfil + ".correo", variable + "_CORREO"),
                requerido(perfil + ".clave", variable + "_CLAVE"));
    }

    /** Texto único para los datos que crea una prueba, p. ej. unico("ATDD Org"). */
    protected static String unico(String prefijo) {
        // Agrega la hora en milisegundos, ej. "ATDD Org 1732912345678": nunca se repite.
        return prefijo + " " + System.currentTimeMillis();
    }

    /**
     * Lee -Dpropiedad; si no está, la variable de entorno; si tampoco, el archivo
     * .env de la carpeta del proyecto; y si no aparece en ningún lado, el valor por defecto.
     */
    protected static String config(String propiedad, String variable, String porDefecto) {
        // 1) Busca la propiedad -D de Maven (ej. -Dbase.url=...).
        String valor = System.getProperty(propiedad);
        // 2) Si no está, busca la variable de entorno del sistema.
        if (valor == null || valor.isBlank()) {
            valor = System.getenv(variable);
        }
        // 3) Si tampoco, busca en el archivo .env.
        if (valor == null || valor.isBlank()) {
            valor = ARCHIVO_ENV.get(variable);
        }
        // 4) Si no se encontró en ningún lado, devuelve el valor por defecto; si sí, sin espacios.
        return valor == null || valor.isBlank() ? porDefecto : valor.trim();
    }

    /** Variables del archivo .env (está en .gitignore: nunca se sube a GitHub). */
    // Se lee UNA sola vez cuando se carga la clase y se guarda en este mapa.
    private static final java.util.Map<String, String> ARCHIVO_ENV = leerArchivoEnv();

    /** Lee líneas CLAVE=valor del .env; ignora líneas vacías, comentarios (#) y comillas. */
    private static java.util.Map<String, String> leerArchivoEnv() {
        // Mapa vacío donde se guardarán los pares CLAVE -> valor.
        java.util.Map<String, String> valores = new java.util.HashMap<>();
        // Ruta del archivo .env (en la carpeta donde se ejecuta Maven, junto al pom.xml).
        java.nio.file.Path ruta = java.nio.file.Path.of(".env");
        // Si no existe el .env, devuelve el mapa vacío.
        if (!java.nio.file.Files.exists(ruta)) {
            return valores;
        }
        try {
            // Recorre el archivo línea por línea.
            for (String linea : java.nio.file.Files.readAllLines(ruta, java.nio.charset.StandardCharsets.UTF_8)) {
                // Quita espacios y un "export " opcional al inicio (formato de Linux/Mac).
                linea = linea.strip().replaceFirst("^export\\s+", "");
                // Posición del "=" que separa la clave del valor.
                int igual = linea.indexOf('=');
                // Salta líneas vacías, comentarios (#) o sin "=" válido.
                if (linea.isEmpty() || linea.startsWith("#") || igual < 1) {
                    continue;
                }
                // Lo que está después del "=", sin espacios ni comillas al inicio/final.
                String valor = linea.substring(igual + 1).strip().replaceAll("^[\"']|[\"']$", "");
                // Guarda: clave (lo de antes del "=") -> valor.
                valores.put(linea.substring(0, igual).strip(), valor);
            }
        } catch (java.io.IOException e) {
            // Si no se pudo leer el archivo, solo avisa.
            System.err.println("AVISO: no se pudo leer .env: " + e.getMessage());
        }
        // Devuelve todas las variables leídas.
        return valores;
    }

    /** Dato que no puede ir en el código (credenciales, datos personales). Si falta, la prueba se omite. */
    protected static String requerido(String propiedad, String variable) {
        // Lo busca igual que config(), con "" como valor por defecto.
        String valor = config(propiedad, variable, "");
        // Si no se encontró...
        if (valor.isEmpty()) {
            // ...la prueba se marca como OMITIDA (skipped) indicando qué variable falta.
            throw new SkipException("Falta -D" + propiedad + " (o la variable de entorno " + variable + ")");
        }
        // Si se encontró, lo devuelve.
        return valor;
    }

    // Prepara un texto para usarlo dentro de un XPath (entre comillas).
    private static String literal(String texto) {
        // Si el texto no tiene apóstrofo ('), basta con rodearlo de comillas simples: 'Guardar'.
        if (!texto.contains("'")) {
            return "'" + texto + "'";
        }
        // Si tiene apóstrofo, XPath no permite escaparlo, así que se arma con concat():
        // ej. "Don't" -> concat('Don', "'", 't').
        return "concat('" + texto.replace("'", "', \"'\", '") + "')";
    }
}
