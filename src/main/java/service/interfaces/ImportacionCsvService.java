package service.interfaces;

import java.util.List;
import org.springframework.web.multipart.MultipartFile;

public interface ImportacionCsvService {

    int MAXIMO_FILAS = 1000;

    String CABECERA_EMPLEADOS = "email;nombre;apellidos;rol;departamento;cargo;nif;iban;fechaContratacion;idioma;activo;password";

    String CABECERA_COLABORADORES = "email;nombre;apellidos;pais;idioma;activo;password";

    Informe importarEmpleados(MultipartFile archivo, String proceso);

    Informe importarColaboradores(MultipartFile archivo, String proceso);

    String plantillaEmpleados();

    String plantillaColaboradores();

    record Rechazo(int linea, String campo, String valor, String motivo) {

    }

    record Informe(int leidas, int creados, List<Rechazo> rechazos) {

        public boolean isProcesado() {
            return rechazos.isEmpty();
        }
    }
}
