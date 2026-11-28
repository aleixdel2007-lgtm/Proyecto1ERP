package test;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import model.aprovisionamiento.EstadoCompra;
import model.catalogo.TipoImagen;
import model.inventario.EstadoClave;
import model.seguridad.Idioma;
import model.seguridad.Rol;
import model.ventas.EstadoPedido;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class TraduccionesTest {

    private record EnumTraducido(String prefijo, Class<?> clase) {
    }

    private static final String BASE = "es";
    private static final List<String> IDIOMAS = List.of(BASE, "en", "ca");

    private static final Path I18N = Path.of("src", "main", "resources", "i18n");
    private static final Path PLANTILLAS = Path.of("src", "main", "resources", "templates");
    private static final Path FUENTES = Path.of("src", "main", "java");

    private static final Pattern PARAMETRO = Pattern.compile("\\{(\\d)\\}");
    private static final Pattern CLAVE_PLANTILLA =
            Pattern.compile("#\\{([a-zA-Z][A-Za-z0-9_]*(?:\\.[A-Za-z0-9_]+)+)[}(]");
    private static final Pattern CLAVE_JAVA =
            Pattern.compile("\"([a-z][A-Za-z0-9]*(?:\\.[A-Za-z0-9_]+)+)\"");

    private static final List<EnumTraducido> ENUMS_TRADUCIDOS = List.of(
            new EnumTraducido("rol", Rol.class),
            new EnumTraducido("estadoClave", EstadoClave.class),
            new EnumTraducido("estadoCompra", EstadoCompra.class),
            new EnumTraducido("estadoPedido", EstadoPedido.class),
            new EnumTraducido("tipoImagen", TipoImagen.class),
            new EnumTraducido("idioma", Idioma.class));

    private static final Map<String, Map<String, String>> TEXTOS = new LinkedHashMap<>();
    private static final Map<String, List<String>> REPETIDAS = new LinkedHashMap<>();

    @BeforeAll
    static void leerLosTresFicheros() throws IOException {

        assertThat(I18N)
                .as("los tests se ejecutan desde la raiz del proyecto, donde esta src/main/resources/i18n")
                .isDirectory();

        for (String idioma : IDIOMAS) {

            Map<String, String> textos = new LinkedHashMap<>();
            List<String> repetidas = new ArrayList<>();

            for (String linea : Files.readAllLines(fichero(idioma), StandardCharsets.UTF_8)) {

                String limpia = linea.strip();

                if (limpia.isEmpty() || limpia.startsWith("#") || limpia.startsWith("!")) {
                    continue;
                }

                int igual = limpia.indexOf('=');

                if (igual <= 0) {
                    continue;
                }

                String clave = limpia.substring(0, igual).strip();

                if (textos.put(clave, limpia.substring(igual + 1)) != null) {
                    repetidas.add(clave);
                }
            }

            TEXTOS.put(idioma, textos);
            REPETIDAS.put(idioma, repetidas);
        }
    }

    @Test
    void lasTresListasDeClavesSonIdenticas() {

        Set<String> base = TEXTOS.get(BASE).keySet();

        for (String idioma : IDIOMAS) {

            if (idioma.equals(BASE)) {
                continue;
            }

            Set<String> otro = TEXTOS.get(idioma).keySet();

            assertThat(sobran(base, otro))
                    .as("claves de " + BASE + " que faltan en " + idioma)
                    .isEmpty();

            assertThat(sobran(otro, base))
                    .as("claves de " + idioma + " que no existen en " + BASE)
                    .isEmpty();
        }
    }

    @Test
    void ningunFicheroRepiteUnaClave() {

        for (String idioma : IDIOMAS) {
            assertThat(REPETIDAS.get(idioma))
                    .as("claves repetidas en textos_" + idioma + ".properties")
                    .isEmpty();
        }
    }

    @Test
    void cadaClaveLlevaLosMismosParametrosEnLosTresIdiomas() {

        List<String> descuadres = new ArrayList<>();

        TEXTOS.get(BASE).forEach((clave, valor) -> {

            Set<String> enBase = parametros(valor);

            for (String idioma : IDIOMAS) {

                String texto = TEXTOS.get(idioma).get(clave);

                if (texto != null && !parametros(texto).equals(enBase)) {
                    descuadres.add(clave + ": " + BASE + " usa " + enBase
                            + " y " + idioma + " usa " + parametros(texto));
                }
            }
        });

        assertThat(descuadres).isEmpty();
    }

    @Test
    void enCatalanLosApostrofosVanDobladosSiLaClaveLlevaParametros() {

        List<String> sinDoblar = new ArrayList<>();

        TEXTOS.get("ca").forEach((clave, valor) -> {

            if (!parametros(valor).isEmpty() && valor.replace("''", "").contains("'")) {
                sinDoblar.add(clave);
            }
        });

        assertThat(sinDoblar)
                .as("MessageFormat se come el apostrofo simple cuando el mensaje lleva parametros")
                .isEmpty();
    }

    @Test
    void todaClaveUsadaEnLasPlantillasExiste() throws IOException {

        assertThat(noDefinidas(buscar(PLANTILLAS, ".html", CLAVE_PLANTILLA)))
                .as("claves #{...} de las plantillas que no estan en textos_" + BASE + ".properties")
                .isEmpty();
    }

    @Test
    void todaClaveUsadaEnElJavaExiste() throws IOException {

        Set<String> prefijos = prefijosConocidos();
        Set<String> candidatas = new TreeSet<>();

        for (String literal : buscar(FUENTES, ".java", CLAVE_JAVA)) {

            if (prefijos.contains(literal.substring(0, literal.indexOf('.')))) {
                candidatas.add(literal);
            }
        }

        assertThat(noDefinidas(candidatas))
                .as("literales con prefijo de traduccion que no estan en textos_" + BASE + ".properties")
                .isEmpty();
    }

    @Test
    void cadaValorDeLosEnumsTraducidosTieneSuClave() {

        List<String> faltan = new ArrayList<>();

        for (EnumTraducido traducido : ENUMS_TRADUCIDOS) {

            for (Object constante : traducido.clase().getEnumConstants()) {

                String clave = traducido.prefijo() + "." + ((Enum<?>) constante).name();

                for (String idioma : IDIOMAS) {

                    if (!TEXTOS.get(idioma).containsKey(clave)) {
                        faltan.add(clave + " en " + idioma);
                    }
                }
            }
        }

        assertThat(faltan)
                .as("las plantillas construyen estas claves concatenando el valor del enum")
                .isEmpty();
    }

    @Test
    void losTresFicherosSonUtf8ValidoYSinBom() throws IOException {

        for (String idioma : IDIOMAS) {

            byte[] bytes = Files.readAllBytes(fichero(idioma));

            CharsetDecoder decodificador = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT);

            assertThatCode(() -> decodificador.decode(ByteBuffer.wrap(bytes)))
                    .as("textos_" + idioma + ".properties tiene bytes que no son UTF-8")
                    .doesNotThrowAnyException();

            assertThat(empiezaPorBom(bytes))
                    .as("textos_" + idioma + ".properties empieza por BOM y acabaria dentro de la primera clave")
                    .isFalse();
        }
    }

    private static Path fichero(String idioma) {
        return I18N.resolve("textos_" + idioma + ".properties");
    }

    private static Set<String> parametros(String valor) {

        Set<String> encontrados = new TreeSet<>();
        Matcher buscador = PARAMETRO.matcher(valor);

        while (buscador.find()) {
            encontrados.add(buscador.group(1));
        }
        return encontrados;
    }

    private static Set<String> sobran(Set<String> unas, Set<String> otras) {

        Set<String> diferencia = new TreeSet<>(unas);
        diferencia.removeAll(otras);

        return diferencia;
    }

    private static Set<String> noDefinidas(Set<String> claves) {
        return sobran(claves, TEXTOS.get(BASE).keySet());
    }

    private static Set<String> prefijosConocidos() {

        Set<String> prefijos = new TreeSet<>();

        for (String clave : TEXTOS.get(BASE).keySet()) {

            int punto = clave.indexOf('.');

            if (punto > 0) {
                prefijos.add(clave.substring(0, punto));
            }
        }
        return prefijos;
    }

    private static Set<String> buscar(Path raiz, String extension, Pattern patron) throws IOException {

        assertThat(raiz).isDirectory();

        Set<String> encontradas = new TreeSet<>();

        try (Stream<Path> ficheros = Files.walk(raiz)) {

            List<Path> candidatos = ficheros.filter(Files::isRegularFile)
                    .filter(fichero -> fichero.getFileName().toString().endsWith(extension))
                    .toList();

            for (Path fichero : candidatos) {

                Matcher buscador = patron.matcher(Files.readString(fichero, StandardCharsets.UTF_8));

                while (buscador.find()) {
                    encontradas.add(buscador.group(1));
                }
            }
        }
        return encontradas;
    }

    private static boolean empiezaPorBom(byte[] bytes) {

        return bytes.length >= 3 && (bytes[0] & 0xFF) == 0xEF
                && (bytes[1] & 0xFF) == 0xBB && (bytes[2] & 0xFF) == 0xBF;
    }
}
