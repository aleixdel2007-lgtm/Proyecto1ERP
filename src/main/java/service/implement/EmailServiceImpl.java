package service.implement;

import lombok.extern.slf4j.Slf4j;
import model.seguridad.Cliente;
import model.seguridad.Empleado;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.MessageSource;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import service.interfaces.EmailService;

import java.util.Locale;

@Service
@Slf4j
public class EmailServiceImpl implements EmailService {

    @Autowired
    private JavaMailSender mailSender;

    @Autowired
    private MessageSource messageSource;

    @Override
    public void enviarCuentaActivada(Cliente cliente) {

        Locale idioma = cliente.getIdiomaPreferencia().toLocale();

        SimpleMailMessage mensaje = new SimpleMailMessage();
        mensaje.setFrom("no-reply@luduserp.cat");
        mensaje.setTo(cliente.getEmail());
        mensaje.setSubject(texto("correo.activada.asunto", idioma));
        mensaje.setText(texto("correo.activada.cuerpo", idioma, cliente.getNombre()));

        try {
            mailSender.send(mensaje);
        } catch (MailException e) {
            log.warn("No se pudo enviar el correo a {}: {}", cliente.getEmail(), e.getMessage());
        }
    }

    @Override
    public void enviarAvisoStockBajo(Empleado gestor, String titulo, long quedan) {

        Locale idioma = gestor.getIdiomaPreferencia().toLocale();

        SimpleMailMessage mensaje = new SimpleMailMessage();
        mensaje.setFrom("no-reply@luduserp.cat");
        mensaje.setTo(gestor.getEmail());
        mensaje.setSubject(texto("correo.stockBajo.asunto", idioma, titulo, quedan));
        mensaje.setText(texto("correo.stockBajo.cuerpo", idioma, titulo, quedan));

        try {
            mailSender.send(mensaje);
        } catch (MailException e) {
            log.warn("No se pudo enviar el correo a {}: {}", gestor.getEmail(), e.getMessage());
        }
    }

    // Los saltos de linea van como \n dentro del .properties
    private String texto(String clave, Locale idioma, Object... args) {
        return messageSource.getMessage(clave, args, clave, idioma);
    }
}
