package test;

import config.ProgresoImportacion;
import java.nio.charset.StandardCharsets;
import model.seguridad.Colaborador;
import model.seguridad.Departamento;
import model.seguridad.Empleado;
import model.seguridad.Idioma;
import model.seguridad.Rol;
import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.never;
import static org.mockito.BDDMockito.times;
import static org.mockito.BDDMockito.verify;
import static org.mockito.BDDMockito.willThrow;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import service.implement.ImportacionCsvServiceImpl;
import service.interfaces.ColaboradorService;
import service.interfaces.EmpleadoService;
import service.interfaces.ImportacionCsvService;
import service.interfaces.ImportacionCsvService.Informe;

@ExtendWith(MockitoExtension.class)
class ImportacionTest {

    @Mock
    private EmpleadoService empleadoService;

    @Mock
    private ColaboradorService colaboradorService;

    @Mock
    private ProgresoImportacion progresoImportacion;

    @InjectMocks
    private ImportacionCsvServiceImpl importacion;

    @Test
    void unDepartamentoQueNoExisteTumbaElFicheroEntero() {

        given(empleadoService.buscarDepartamentoXNombre("Producto")).willReturn(departamento());
        given(empleadoService.buscarDepartamentoXNombre("Marketing"))
                .willThrow(new IllegalArgumentException("empleados.error.departamentoNoExiste"));

        Informe informe = importacion.importarEmpleados(csvDeEmpleados(
                "ana@luduserp.cat;Ana;Puig;GESTOR_PRODUCTOS;Producto;Gestora;;;2026-01-15;ES;true;Ludus2026",
                "luis@luduserp.cat;Luis;Mas;GESTOR_CLIENTES;Marketing;Gestor;;;2026-01-15;ES;true;Ludus2026"), null);

        assertThat(informe.isProcesado()).isFalse();
        assertThat(informe.creados()).isZero();
        assertThat(informe.leidas()).isEqualTo(2);
        assertThat(informe.rechazos()).hasSize(1);

        assertThat(informe.rechazos().get(0).linea()).isEqualTo(3);
        assertThat(informe.rechazos().get(0).campo()).isEqualTo("departamento");
        assertThat(informe.rechazos().get(0).valor()).isEqualTo("Marketing");
        assertThat(informe.rechazos().get(0).motivo()).isEqualTo("empleados.error.departamentoNoExiste");

        verify(empleadoService, never()).guardarEmpleado(any(), anyLong(), anyString());
    }

    @Test
    void elFicheroCorrectoCreaUnaCuentaPorFila() {

        given(empleadoService.buscarDepartamentoXNombre("Producto")).willReturn(departamento());

        Informe informe = importacion.importarEmpleados(csvDeEmpleados(
                "ana@luduserp.cat;Ana;Puig;GESTOR_PRODUCTOS;Producto;Gestora;;;2026-01-15;ES;true;Ludus2026",
                "luis@luduserp.cat;Luis;Mas;GESTOR_CLIENTES;Producto;Gestor;;;2026-01-15;EN;false;Ludus2026"), null);

        assertThat(informe.isProcesado()).isTrue();
        assertThat(informe.creados()).isEqualTo(2);
        assertThat(informe.rechazos()).isEmpty();

        verify(empleadoService, times(2)).guardarEmpleado(any(), eq(7L), eq("Ludus2026"));
    }

    @Test
    void cadaFilaLlevaSuIdiomaSuEstadoYSusDatosCifrables() {

        given(empleadoService.buscarDepartamentoXNombre("Producto")).willReturn(departamento());

        importacion.importarEmpleados(csvDeEmpleados(
                "ana@luduserp.cat;Ana;Puig;ADMIN;Producto;Directora;12345678Z;ES9121000418450200051332;2026-01-15;CA;false;Ludus2026"), null);

        ArgumentCaptor<Empleado> capturado = ArgumentCaptor.forClass(Empleado.class);
        verify(empleadoService).guardarEmpleado(capturado.capture(), eq(7L), eq("Ludus2026"));

        Empleado empleado = capturado.getValue();

        assertThat(empleado.getEmail()).isEqualTo("ana@luduserp.cat");
        assertThat(empleado.getRol()).isEqualTo(Rol.ADMIN);
        assertThat(empleado.getCargo()).isEqualTo("Directora");
        assertThat(empleado.getNif()).isEqualTo("12345678Z");
        assertThat(empleado.getIban()).isEqualTo("ES9121000418450200051332");
        assertThat(empleado.getFechaContratacion()).hasToString("2026-01-15");
        assertThat(empleado.getIdiomaPreferencia()).isEqualTo(Idioma.CA);
        assertThat(empleado.isActivo()).isFalse();
    }

    @Test
    void unaFilaSinContrasenaSeRechaza() {

        Informe informe = importacion.importarEmpleados(csvDeEmpleados(
                "ana@luduserp.cat;Ana;Puig;GESTOR_PRODUCTOS;Producto;Gestora;;;2026-01-15;ES;true;"), null);

        assertThat(informe.isProcesado()).isFalse();
        assertThat(informe.rechazos().get(0).campo()).isEqualTo("password");
        assertThat(informe.rechazos().get(0).motivo()).isEqualTo("empleados.error.passwordObligatoria");
    }

    @Test
    void elCorreoRepetidoDentroDelFicheroSeDetecta() {

        given(empleadoService.buscarDepartamentoXNombre("Producto")).willReturn(departamento());

        Informe informe = importacion.importarEmpleados(csvDeEmpleados(
                "ana@luduserp.cat;Ana;Puig;GESTOR_PRODUCTOS;Producto;Gestora;;;2026-01-15;ES;true;Ludus2026",
                "ANA@luduserp.cat;Ana;Mas;GESTOR_CLIENTES;Producto;Gestora;;;2026-01-15;ES;true;Ludus2026"), null);

        assertThat(informe.rechazos()).hasSize(1);
        assertThat(informe.rechazos().get(0).linea()).isEqualTo(3);
        assertThat(informe.rechazos().get(0).motivo()).isEqualTo("importacion.error.emailRepetido");
    }

    @Test
    void unRolQueNoEsDeEmpleadoSeRechazaConLaReglaDelServicio() {

        given(empleadoService.buscarDepartamentoXNombre("Producto")).willReturn(departamento());
        willThrow(new IllegalArgumentException("empleados.error.rolInvalido"))
                .given(empleadoService).validarEmpleado(any());

        Informe informe = importacion.importarEmpleados(csvDeEmpleados(
                "ana@luduserp.cat;Ana;Puig;CLIENTE;Producto;Gestora;;;2026-01-15;ES;true;Ludus2026"), null);

        assertThat(informe.rechazos()).hasSize(1);
        assertThat(informe.rechazos().get(0).campo()).isEqualTo("rol");
        assertThat(informe.rechazos().get(0).motivo()).isEqualTo("empleados.error.rolInvalido");
    }

    @Test
    void unaCabeceraQueNoEsLaDeLaPlantillaNoSeLee() {

        MockMultipartFile fichero = new MockMultipartFile("archivo", "empleados.csv", "text/csv",
                "correo;nombre\nana@luduserp.cat;Ana\n".getBytes(StandardCharsets.UTF_8));

        Informe informe = importacion.importarEmpleados(fichero, null);

        assertThat(informe.isProcesado()).isFalse();
        assertThat(informe.creados()).isZero();
        assertThat(informe.rechazos().get(0).linea()).isZero();
        assertThat(informe.rechazos().get(0).motivo()).isEqualTo("importacion.error.cabeceraInvalida");
    }

    @Test
    void lasPlantillasBajanSoloConLaCabeceraYSinNingunaCuentaDeEjemplo() {

        assertThat(importacion.plantillaEmpleados().lines()).hasSize(1);
        assertThat(importacion.plantillaColaboradores().lines()).hasSize(1);
    }

    @Test
    void laPlantillaSolaCuadraDeCabeceraPeroNoTraeFilas() {

        Informe informe = importacion.importarEmpleados(fichero(importacion.plantillaEmpleados()), null);

        assertThat(informe.isProcesado()).isFalse();
        assertThat(informe.rechazos().get(0).motivo()).isEqualTo("importacion.error.ficheroVacio");
    }

    @Test
    void laPlantillaDeEmpleadosConUnaFilaDebajoSeImporta() {

        given(empleadoService.buscarDepartamentoXNombre("Producto")).willReturn(departamento());

        Informe informe = importacion.importarEmpleados(fichero(importacion.plantillaEmpleados()
                + "ana@luduserp.cat;Ana;Puig;GESTOR_PRODUCTOS;Producto;Gestora;;;2026-01-15;ES;true;Ludus2026\r\n"), null);

        assertThat(informe.isProcesado()).isTrue();
        assertThat(informe.creados()).isEqualTo(1);
    }

    @Test
    void laPlantillaDeColaboradoresConUnaFilaDebajoSeImporta() {

        Informe informe = importacion.importarColaboradores(fichero(importacion.plantillaColaboradores()
                + "jordi@example.com;Jordi;Bastida;Andorra;CA;true;Ludus2026\r\n"), null);

        assertThat(informe.isProcesado()).isTrue();
        assertThat(informe.creados()).isEqualTo(1);
    }

    @Test
    void elColaboradorNaceConSuRolSinLlevarloEnElFichero() {

        MockMultipartFile fichero = new MockMultipartFile("archivo", "colaboradores.csv", "text/csv",
                (ImportacionCsvService.CABECERA_COLABORADORES + "\n"
                + "jordi@example.com;Jordi;Bastida;Andorra;CA;true;Ludus2026\n")
                        .getBytes(StandardCharsets.UTF_8));

        Informe informe = importacion.importarColaboradores(fichero, null);

        assertThat(informe.isProcesado()).isTrue();

        ArgumentCaptor<Colaborador> capturado = ArgumentCaptor.forClass(Colaborador.class);
        verify(colaboradorService).guardarColaborador(capturado.capture(), eq("Ludus2026"));

        Colaborador colaborador = capturado.getValue();

        assertThat(colaborador.getRol()).isEqualTo(Rol.COLABORADOR);
        assertThat(colaborador.getPais()).isEqualTo("Andorra");
        assertThat(colaborador.getIdiomaPreferencia()).isEqualTo(Idioma.CA);
    }

    private Departamento departamento() {

        Departamento departamento = new Departamento();

        departamento.setId(7L);
        departamento.setNombre("Producto");

        return departamento;
    }

    @Test
    void laImportacionVaInformandoDeSuAvance() {

        given(empleadoService.buscarDepartamentoXNombre("Producto")).willReturn(departamento());

        importacion.importarEmpleados(csvDeEmpleados(
                "ana@luduserp.cat;Ana;Puig;GESTOR_PRODUCTOS;Producto;Gestora;;;2026-01-15;ES;true;Ludus2026"), "p-1");

        verify(progresoImportacion).iniciar("p-1", 2, "importacion.fase.comprobando");
        verify(progresoImportacion).avanzar("p-1", 1, "importacion.fase.comprobando");
        verify(progresoImportacion).avanzar("p-1", 2, "importacion.fase.creando");
        verify(progresoImportacion).terminar("p-1");
    }

    @Test
    void elAvanceSeCuentaEnPorcentajeYSeOlvidaAlTerminar() {

        ProgresoImportacion progresos = new ProgresoImportacion();

        progresos.iniciar("p-2", 8, "importacion.fase.comprobando");

        assertThat(progresos.consultar("p-2").porcentaje()).isZero();

        progresos.avanzar("p-2", 6, "importacion.fase.creando");

        assertThat(progresos.consultar("p-2").porcentaje()).isEqualTo(75);
        assertThat(progresos.consultar("p-2").fase()).isEqualTo("importacion.fase.creando");

        progresos.terminar("p-2");

        assertThat(progresos.consultar("p-2")).isNull();
    }

    private MockMultipartFile fichero(String texto) {
        return new MockMultipartFile("archivo", "importacion.csv", "text/csv",
                texto.getBytes(StandardCharsets.UTF_8));
    }

    private MockMultipartFile csvDeEmpleados(String... filas) {

        StringBuilder texto = new StringBuilder(ImportacionCsvService.CABECERA_EMPLEADOS).append('\n');

        for (String fila : filas) {
            texto.append(fila).append('\n');
        }

        return new MockMultipartFile("archivo", "empleados.csv", "text/csv",
                texto.toString().getBytes(StandardCharsets.UTF_8));
    }
}
