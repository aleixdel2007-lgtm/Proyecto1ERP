package controller;

import exception.email.EmailDuplicadoException;
import exception.empleado.EmpleadoConReferenciasException;
import exception.imagen.ImagenInvalidaException;
import exception.nif.NifDuplicadoException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import model.seguridad.Departamento;
import model.seguridad.Empleado;
import model.seguridad.Rol;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.MessageSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import service.interfaces.EmpleadoService;
import service.interfaces.ImportacionCsvService;
import service.interfaces.ImportacionCsvService.Informe;

@Controller
public class ControllerEmpleado {

    @Autowired
    private EmpleadoService empleadoService;

    @Autowired
    private ImportacionCsvService importacionCsvService;

    @Autowired
    private MessageSource messageSource;

    // Roles asignables a un empleado, disponibles en todas las vistas de este controlador
    @ModelAttribute("rolesDisponibles")
    public Rol[] rolesDisponibles() {
        return new Rol[]{Rol.GESTOR_PRODUCTOS, Rol.GESTOR_CLIENTES, Rol.GESTOR_INVENTARIO, Rol.ADMIN};
    }

    // Listado filtrable por texto, departamento y rol
    @GetMapping("/empleados")
    public String listarEmpleados(
            @RequestParam(required = false) String texto,
            @RequestParam(required = false) Long departamentoId,
            @RequestParam(required = false) Rol rol,
            @RequestParam(defaultValue = "0") int pagina,
            Model model) {

        // Cada filtro vacio (null) se ignora en el servicio
        List<Empleado> lista = empleadoService.listarEmpleados(texto, departamentoId, rol);
        model.addAttribute("empleados", lista);
        model.addAttribute("fotos", empleadoService.listarImagenesPerfil(lista));
        model.addAttribute("departamentos", empleadoService.listarDepartamentos());

        // Filtros y pagina de vuelta, para que sigan marcados
        model.addAttribute("texto", texto);
        model.addAttribute("departamentoId", departamentoId);
        model.addAttribute("rol", rol);
        model.addAttribute("pagina", Math.max(0, pagina));

        return "empleados/listado";
    }

    @GetMapping("/empleados/nuevo")
    public String nuevoEmpleado(Model model) {

        Empleado empleado = new Empleado();
        model.addAttribute("empleado", empleado);

        List<Departamento> departamentos = empleadoService.listarDepartamentos();
        model.addAttribute("departamentos", departamentos);

        return "empleados/formularioNuevoEmp";
    }

    @GetMapping("/empleados/editar/{id}")
    public String editarEmpleado(@PathVariable Long id, Model model) {

        Empleado empleado = empleadoService.buscarEmpleadoXId(id);
        model.addAttribute("empleado", empleado);

        List<Departamento> departamentos = empleadoService.listarDepartamentos();
        model.addAttribute("departamentos", departamentos);
        model.addAttribute("imagenEmpleado", empleadoService.buscarImagenPerfil(id));

        return "empleados/formularioEditarEmp";
    }

    // Sirve para crear y para editar: sin id es un empleado nuevo
    @PostMapping("/empleados/guardar")
    public String guardarEmpleado(
            @ModelAttribute("empleado") Empleado empleado,
            @RequestParam(required = false) Long departamentoId,
            @RequestParam(required = false) String password,
            @RequestParam(value = "foto", required = false) MultipartFile foto,
            Model model,
            RedirectAttributes flash,
            Locale locale) {

        Empleado guardado;

        try {
            // Se guarda primero la ficha: la foto necesita el id del empleado
            guardado = empleadoService.guardarEmpleado(empleado, departamentoId, password);

        } catch (EmailDuplicadoException | NifDuplicadoException | IllegalArgumentException e) {

            // Se vuelve al formulario con el error, el que corresponda segun sea alta o edicion
            model.addAttribute("error", traducir(e, locale));
            model.addAttribute("departamentos", empleadoService.listarDepartamentos());

            if (empleado.getId() == null) {
                return "empleados/formularioNuevoEmp";
            }

            model.addAttribute("imagenEmpleado", empleadoService.buscarImagenPerfil(empleado.getId()));

            return "empleados/formularioEditarEmp";
        }

        // La foto es opcional y se guarda aparte: si falla, el empleado ya esta guardado
        if (foto != null && !foto.isEmpty()) {

            try {
                empleadoService.guardarImagenPerfil(guardado.getId(), foto);

            } catch (ImagenInvalidaException e) {
                flash.addFlashAttribute("error",
                        "Empleado guardado, pero la foto no: " + e.getMessage());
                return "redirect:/empleados";
            }
        }

        flash.addFlashAttribute("mensaje", messageSource.getMessage("empleados.ok.guardado", null, locale));

        return "redirect:/empleados";
    }

    @GetMapping("/empleados/importar/plantilla")
    public ResponseEntity<byte[]> plantillaEmpleados() {

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"empleados.csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(importacionCsvService.plantillaEmpleados().getBytes(StandardCharsets.UTF_8));
    }

    @PostMapping("/empleados/importar")
    public String importarEmpleados(
            @RequestParam(value = "archivo", required = false) MultipartFile archivo,
            @RequestParam(value = "proceso", required = false) String proceso,
            Model model,
            RedirectAttributes flash,
            Locale locale) {

        Informe informe;

        try {
            informe = importacionCsvService.importarEmpleados(archivo, proceso);

        } catch (DataIntegrityViolationException e) {
            flash.addFlashAttribute("error",
                    messageSource.getMessage("importacion.error.noProcesado", null, locale));
            return "redirect:/empleados";
        }

        model.addAttribute("informe", informe);
        model.addAttribute("seccion", "empleados");
        model.addAttribute("volver", "/empleados");

        return "importacion/informe";
    }

    @PostMapping("/empleados/eliminar/{id}")
    public String eliminarEmpleado(@PathVariable Long id, RedirectAttributes flash,
            Locale locale) {

        try {
            empleadoService.eliminarEmpleado(id);

        } catch (EmpleadoConReferenciasException e) {
            // No se borra un empleado que aparece en otros registros
            flash.addFlashAttribute("error", traducir(e, locale));
            return "redirect:/empleados";
        }

        flash.addFlashAttribute("mensaje", messageSource.getMessage("empleados.ok.eliminado", null, locale));

        return "redirect:/empleados";
    }

    // El mensaje de la excepcion es una clave i18n: se traduce al idioma del usuario
    private String traducir(RuntimeException e, Locale locale) {
        return messageSource.getMessage(e.getMessage(), null, e.getMessage(), locale);
    }
}
