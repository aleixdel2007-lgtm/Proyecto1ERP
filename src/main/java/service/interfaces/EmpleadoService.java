package service.interfaces;

import java.util.List;
import java.util.Map;
import model.seguridad.Departamento;
import model.seguridad.Empleado;
import model.seguridad.ImagenUsuario;
import model.seguridad.Rol;
import org.springframework.web.multipart.MultipartFile;

public interface EmpleadoService {
    List<Empleado> listarEmpleados(String texto, Long departamentoId, Rol rol);
    Empleado buscarEmpleadoXId(Long id);
    Empleado guardarEmpleado(Empleado empleado,Long departamentoId,String password);
    void validarEmpleado(Empleado empleado);
    Departamento buscarDepartamentoXNombre(String nombre);
    void eliminarEmpleado(Long id);
    List<Departamento> listarDepartamentos();
    ImagenUsuario buscarImagenPerfil(Long empleadoId);
    Map<Long, String> listarImagenesPerfil(List<Empleado> empleados);
    void guardarImagenPerfil(Long empleadoId, MultipartFile archivo);
}
