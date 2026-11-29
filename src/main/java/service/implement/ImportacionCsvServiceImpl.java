package service.implement;

import com.opencsv.CSVParserBuilder;
import com.opencsv.CSVReader;
import com.opencsv.CSVReaderBuilder;
import com.opencsv.exceptions.CsvValidationException;
import config.ProgresoImportacion;
import exception.email.EmailDuplicadoException;
import exception.importacion.CampoInvalidoException;
import exception.nif.NifDuplicadoException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import model.seguridad.Colaborador;
import model.seguridad.Departamento;
import model.seguridad.Empleado;
import model.seguridad.Idioma;
import model.seguridad.Rol;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import service.interfaces.ColaboradorService;
import service.interfaces.EmpleadoService;
import service.interfaces.ImportacionCsvService;

@Service
public class ImportacionCsvServiceImpl implements ImportacionCsvService {

    private static final String FASE_COMPROBANDO = "importacion.fase.comprobando";

    private static final String FASE_CREANDO = "importacion.fase.creando";

    @Autowired
    private EmpleadoService empleadoService;

    @Autowired
    private ColaboradorService colaboradorService;

    @Autowired
    private ProgresoImportacion progresoImportacion;

    private record AltaEmpleado(Empleado empleado, Long departamentoId, String password) {

    }

    private record AltaColaborador(Colaborador colaborador, String password) {

    }

    @Override
    @Transactional
    public Informe importarEmpleados(MultipartFile archivo, String proceso) {

        List<String[]> filas;

        try {
            filas = leerFilas(archivo, CABECERA_EMPLEADOS);

        } catch (IllegalArgumentException e) {
            return informeDelFichero(e.getMessage());
        }

        List<Rechazo> rechazos = new ArrayList<>();
        List<AltaEmpleado> altas = new ArrayList<>();
        Set<String> emails = new HashSet<>();
        Set<String> nifs = new HashSet<>();

        progresoImportacion.iniciar(proceso, filas.size() * 2, FASE_COMPROBANDO);

        try {
            for (int i = 0; i < filas.size(); i++) {

                try {
                    altas.add(altaDeEmpleado(filas.get(i), emails, nifs));

                } catch (CampoInvalidoException e) {
                    rechazos.add(new Rechazo(i + 2, e.getCampo(), e.getValor(), e.getMessage()));
                }

                progresoImportacion.avanzar(proceso, i + 1, FASE_COMPROBANDO);
            }

            if (!rechazos.isEmpty()) {
                return new Informe(filas.size(), 0, rechazos);
            }

            for (int i = 0; i < altas.size(); i++) {

                AltaEmpleado alta = altas.get(i);

                empleadoService.guardarEmpleado(alta.empleado(), alta.departamentoId(), alta.password());
                progresoImportacion.avanzar(proceso, filas.size() + i + 1, FASE_CREANDO);
            }

        } finally {
            progresoImportacion.terminar(proceso);
        }

        return new Informe(filas.size(), altas.size(), rechazos);
    }

    @Override
    @Transactional
    public Informe importarColaboradores(MultipartFile archivo, String proceso) {

        List<String[]> filas;

        try {
            filas = leerFilas(archivo, CABECERA_COLABORADORES);

        } catch (IllegalArgumentException e) {
            return informeDelFichero(e.getMessage());
        }

        List<Rechazo> rechazos = new ArrayList<>();
        List<AltaColaborador> altas = new ArrayList<>();
        Set<String> emails = new HashSet<>();

        progresoImportacion.iniciar(proceso, filas.size() * 2, FASE_COMPROBANDO);

        try {
            for (int i = 0; i < filas.size(); i++) {

                try {
                    altas.add(altaDeColaborador(filas.get(i), emails));

                } catch (CampoInvalidoException e) {
                    rechazos.add(new Rechazo(i + 2, e.getCampo(), e.getValor(), e.getMessage()));
                }

                progresoImportacion.avanzar(proceso, i + 1, FASE_COMPROBANDO);
            }

            if (!rechazos.isEmpty()) {
                return new Informe(filas.size(), 0, rechazos);
            }

            for (int i = 0; i < altas.size(); i++) {

                AltaColaborador alta = altas.get(i);

                colaboradorService.guardarColaborador(alta.colaborador(), alta.password());
                progresoImportacion.avanzar(proceso, filas.size() + i + 1, FASE_CREANDO);
            }

        } finally {
            progresoImportacion.terminar(proceso);
        }

        return new Informe(filas.size(), altas.size(), rechazos);
    }

    @Override
    public String plantillaEmpleados() {
        return "\ufeff" + CABECERA_EMPLEADOS + "\r\n";
    }

    @Override
    public String plantillaColaboradores() {
        return "\ufeff" + CABECERA_COLABORADORES + "\r\n";
    }

    private AltaEmpleado altaDeEmpleado(String[] fila, Set<String> emails, Set<String> nifs) {

        Empleado empleado = new Empleado();

        empleado.setEmail(obligatorio(fila, 0, "email", "importacion.error.emailObligatorio"));
        empleado.setNombre(obligatorio(fila, 1, "nombre", "importacion.error.nombreObligatorio"));
        empleado.setApellidos(celda(fila, 2));
        empleado.setRol(rolDe(celda(fila, 3)));
        empleado.setCargo(celda(fila, 5));
        empleado.setNif(celda(fila, 6));
        empleado.setIban(celda(fila, 7));
        empleado.setFechaContratacion(fechaDe(celda(fila, 8)));
        empleado.setIdiomaPreferencia(idiomaDe(celda(fila, 9)));
        empleado.setActivo(activoDe(celda(fila, 10)));

        String password = obligatorio(fila, 11, "password", "empleados.error.passwordObligatoria");
        Departamento departamento = departamentoDe(celda(fila, 4));

        unicoEnElFichero(emails, empleado.getEmail().toLowerCase(Locale.ROOT),
                "email", empleado.getEmail(), "importacion.error.emailRepetido");

        if (empleado.getNif() != null) {
            unicoEnElFichero(nifs, empleado.getNif().toUpperCase(Locale.ROOT),
                    "nif", empleado.getNif(), "importacion.error.nifRepetido");
        }

        try {
            empleadoService.validarEmpleado(empleado);

        } catch (EmailDuplicadoException e) {
            throw new CampoInvalidoException("email", empleado.getEmail(), e.getMessage());

        } catch (NifDuplicadoException e) {
            throw new CampoInvalidoException("nif", empleado.getNif(), e.getMessage());

        } catch (IllegalArgumentException e) {
            throw new CampoInvalidoException("rol", celda(fila, 3), e.getMessage());
        }

        return new AltaEmpleado(empleado, departamento.getId(), password);
    }

    private AltaColaborador altaDeColaborador(String[] fila, Set<String> emails) {

        Colaborador colaborador = new Colaborador();

        colaborador.setEmail(obligatorio(fila, 0, "email", "importacion.error.emailObligatorio"));
        colaborador.setNombre(obligatorio(fila, 1, "nombre", "importacion.error.nombreObligatorio"));
        colaborador.setApellidos(celda(fila, 2));
        colaborador.setPais(celda(fila, 3));
        colaborador.setIdiomaPreferencia(idiomaDe(celda(fila, 4)));
        colaborador.setActivo(activoDe(celda(fila, 5)));

        String password = obligatorio(fila, 6, "password", "colaboradores.error.passwordObligatoria");

        unicoEnElFichero(emails, colaborador.getEmail().toLowerCase(Locale.ROOT),
                "email", colaborador.getEmail(), "importacion.error.emailRepetido");

        try {
            colaboradorService.validarColaborador(colaborador);

        } catch (EmailDuplicadoException e) {
            throw new CampoInvalidoException("email", colaborador.getEmail(), e.getMessage());
        }

        return new AltaColaborador(colaborador, password);
    }

    private List<String[]> leerFilas(MultipartFile archivo, String cabecera) {

        if (archivo == null || archivo.isEmpty()) {
            throw new IllegalArgumentException("importacion.error.ficheroObligatorio");
        }

        List<String[]> filas = new ArrayList<>();

        try (Reader lector = new InputStreamReader(archivo.getInputStream(), StandardCharsets.UTF_8);
                CSVReader csv = new CSVReaderBuilder(lector)
                        .withCSVParser(new CSVParserBuilder().withSeparator(';').build())
                        .build()) {

            String[] primera = csv.readNext();

            if (primera == null) {
                throw new IllegalArgumentException("importacion.error.ficheroVacio");
            }

            if (!cabecera.equalsIgnoreCase(cabeceraDe(primera))) {
                throw new IllegalArgumentException("importacion.error.cabeceraInvalida");
            }

            String[] fila;

            while ((fila = csv.readNext()) != null) {

                if (filaVacia(fila)) {
                    continue;
                }

                if (filas.size() == MAXIMO_FILAS) {
                    throw new IllegalArgumentException("importacion.error.demasiadasFilas");
                }
                filas.add(fila);
            }

        } catch (IOException | CsvValidationException e) {
            throw new IllegalArgumentException("importacion.error.ficheroIlegible");
        }

        if (filas.isEmpty()) {
            throw new IllegalArgumentException("importacion.error.ficheroVacio");
        }
        return filas;
    }

    private String cabeceraDe(String[] fila) {

        StringBuilder texto = new StringBuilder();

        for (int i = 0; i < fila.length; i++) {

            if (i > 0) {
                texto.append(';');
            }
            texto.append(fila[i].replace("\ufeff", "").trim());
        }
        return texto.toString();
    }

    private boolean filaVacia(String[] fila) {

        for (String celda : fila) {

            if (!celda.trim().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private String celda(String[] fila, int columna) {

        if (columna >= fila.length) {
            return null;
        }

        String valor = fila[columna].trim();

        return valor.isEmpty() ? null : valor;
    }

    private String obligatorio(String[] fila, int columna, String campo, String clave) {

        String valor = celda(fila, columna);

        if (valor == null) {
            throw new CampoInvalidoException(campo, "", clave);
        }
        return valor;
    }

    private Rol rolDe(String valor) {

        if (valor == null) {
            throw new CampoInvalidoException("rol", "", "importacion.error.rolObligatorio");
        }

        try {
            return Rol.valueOf(valor.toUpperCase(Locale.ROOT));

        } catch (IllegalArgumentException e) {
            throw new CampoInvalidoException("rol", valor, "importacion.error.rolDesconocido");
        }
    }

    private Idioma idiomaDe(String valor) {

        if (valor == null) {
            return Idioma.ES;
        }

        try {
            return Idioma.valueOf(valor.toUpperCase(Locale.ROOT));

        } catch (IllegalArgumentException e) {
            throw new CampoInvalidoException("idioma", valor, "importacion.error.idiomaDesconocido");
        }
    }

    private LocalDate fechaDe(String valor) {

        if (valor == null) {
            return null;
        }

        try {
            return LocalDate.parse(valor);

        } catch (DateTimeParseException e) {
            throw new CampoInvalidoException("fechaContratacion", valor, "importacion.error.fechaInvalida");
        }
    }

    private boolean activoDe(String valor) {

        if (valor == null) {
            return true;
        }

        String texto = valor.toLowerCase(Locale.ROOT);

        if (texto.equals("true") || texto.equals("1") || texto.equals("si") || texto.equals("s\u00ed")) {
            return true;
        }

        if (texto.equals("false") || texto.equals("0") || texto.equals("no")) {
            return false;
        }

        throw new CampoInvalidoException("activo", valor, "importacion.error.activoInvalido");
    }

    private Departamento departamentoDe(String nombre) {

        try {
            return empleadoService.buscarDepartamentoXNombre(nombre);

        } catch (IllegalArgumentException e) {
            throw new CampoInvalidoException("departamento", nombre == null ? "" : nombre, e.getMessage());
        }
    }

    private void unicoEnElFichero(Set<String> vistos, String clave, String campo, String valor, String motivo) {

        if (!vistos.add(clave)) {
            throw new CampoInvalidoException(campo, valor, motivo);
        }
    }

    private Informe informeDelFichero(String motivo) {
        return new Informe(0, 0, List.of(new Rechazo(0, "", "", motivo)));
    }
}
