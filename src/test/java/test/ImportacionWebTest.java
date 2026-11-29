package test;

import config.ProgresoImportacion;
import config.ProgresoImportacion.Progreso;
import controller.ControllerEmpleado;
import controller.ControllerImportacion;
import dao.ImagenUsuarioDao;
import dao.UsuarioDao;
import java.util.List;
import java.util.Locale;
import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import service.interfaces.ClienteService;
import service.interfaces.EmpleadoService;
import service.interfaces.ImportacionCsvService;
import service.interfaces.ImportacionCsvService.Informe;
import service.interfaces.ImportacionCsvService.Rechazo;
import service.interfaces.UsuarioService;
import service.interfaces.VideojuegoService;

@WebMvcTest({ControllerEmpleado.class, ControllerImportacion.class})
@ContextConfiguration(classes = AplicacionDeTest.class)
class ImportacionWebTest {

    private static final Locale CASTELLANO = Locale.of("es");

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private EmpleadoService empleadoService;

    @MockitoBean
    private ImportacionCsvService importacionCsvService;

    @MockitoBean
    private ProgresoImportacion progresoImportacion;

    @MockitoBean
    private UsuarioService usuarioService;

    @MockitoBean
    private ClienteService clienteService;

    @MockitoBean
    private VideojuegoService videojuegoService;

    @MockitoBean
    private UsuarioDao usuarioDao;

    @MockitoBean
    private ImagenUsuarioDao imagenUsuarioDao;

    @Test
    @WithMockUser(roles = "ADMIN")
    void elInformeExplicaPorQueSeHaRechazadoCadaFila() {

        given(importacionCsvService.importarEmpleados(any(), any())).willReturn(new Informe(2, 0,
                List.of(new Rechazo(3, "departamento", "Marketing", "empleados.error.departamentoNoExiste"))));

        assertThat(mvc.post().uri("/empleados/importar").locale(CASTELLANO).with(csrf()))
                .hasStatusOk()
                .hasViewName("importacion/informe")
                .bodyText()
                .contains("No se ha podido procesar el fichero")
                .contains("Se han leído 2 filas")
                .contains("departamento", "Marketing", "El departamento no existe")
                .doesNotContain("??");
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void elInformeDiceCuantasCuentasSeHanCreado() {

        given(importacionCsvService.importarEmpleados(any(), any())).willReturn(new Informe(2, 2, List.of()));

        assertThat(mvc.post().uri("/empleados/importar").locale(CASTELLANO).with(csrf()))
                .hasStatusOk()
                .hasViewName("importacion/informe")
                .bodyText()
                .contains("se han creado 2 cuentas")
                .doesNotContain("Filas rechazadas")
                .doesNotContain("??");
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void laPlantillaSeDescargaComoUnCsv() {

        given(importacionCsvService.plantillaEmpleados())
                .willReturn(ImportacionCsvService.CABECERA_EMPLEADOS + "\r\n");

        assertThat(mvc.get().uri("/empleados/importar/plantilla"))
                .hasStatusOk()
                .headers().hasValue("Content-Disposition", "attachment; filename=\"empleados.csv\"");
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void elAvanceSaleEnJsonConSuFaseTraducida() {

        given(progresoImportacion.consultar("p-9"))
                .willReturn(new Progreso(40, "importacion.fase.creando"));

        assertThat(mvc.get().uri("/admin/importar/progreso?proceso=p-9").locale(CASTELLANO))
                .hasStatusOk()
                .bodyText()
                .contains("\"porcentaje\":40")
                .contains("Creando las cuentas");
    }

    @Test
    @WithMockUser(roles = "GESTOR_CLIENTES")
    void importarEmpleadosEsCosaDelAdministrador() {

        assertThat(mvc.post().uri("/empleados/importar").with(csrf()))
                .hasStatus(403);
    }
}
