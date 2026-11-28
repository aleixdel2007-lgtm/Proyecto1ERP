package service.interfaces;

import model.seguridad.Cliente;
import model.seguridad.Empleado;

public interface EmailService {

    void enviarCuentaActivada(Cliente cliente);

    void enviarAvisoStockBajo(Empleado gestor, String titulo, long quedan);
}
