package controller;

import exception.imagen.ImagenInvalidaException;
import exception.usuario.UsuarioNoEncontradoException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import java.time.LocalDate;
import java.util.Locale;
import model.seguridad.Cliente;
import model.seguridad.Idioma;
import model.seguridad.Paises;
import model.seguridad.Usuario;
import org.springframework.context.MessageSource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import service.interfaces.UsuarioService;

@Controller
@RequiredArgsConstructor
public class ControllerPerfil {

    private final UsuarioService usuarioService;
    private final MessageSource messageSource;
    private final LocaleResolver localeResolver;

    @GetMapping("/user/profile")
    public String profile(Authentication authentication, Model model) {

        Usuario usuario;

        try {
            usuario = usuarioService.buscarUsuarioXEmail(authentication.getName());

        } catch (UsuarioNoEncontradoException e) {
            // La sesion es de un usuario que ya no existe: a iniciar sesion de nuevo
            return "redirect:/login";
        }

        model.addAttribute("usuario", usuario);
        // Solo los clientes tienen los datos extra del perfil
        model.addAttribute("cliente", usuario instanceof Cliente c ? c : null);
        model.addAttribute("imagen", usuarioService.buscarImagenPerfil(usuario.getId()));
        model.addAttribute("idiomas", Idioma.values());
        model.addAttribute("paises", Paises.values());
        return "clients/configuracionUsuario";
    }

    @GetMapping("/user/changePassword")
    public String changePasswordForm() {
        return "clients/cambiarPassword";
    }


    // Guarda los datos personales; cada bloque del perfil tiene su propio aviso
    @PostMapping("/user/profile")
    public String guardarPerfil(Authentication authentication,
            @RequestParam String nombre,
            @RequestParam(required = false) String apellidos,
            @RequestParam(required = false) String telefono,
            @RequestParam(required = false) String direccion,
            @RequestParam(required = false) String ciudad,
            @RequestParam(required = false) String pais,
            @RequestParam Idioma idioma,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaNacimiento,
            RedirectAttributes flash, Locale locale,
            HttpServletRequest request, HttpServletResponse response) {

        // El usuario sale de la sesion: nadie puede editar el perfil de otro cambiando un id
        Usuario usuario = usuarioService.buscarUsuarioXEmail(authentication.getName());

        try {
            usuarioService.guardarDatosPersonales(usuario.getId(), nombre, apellidos,
                    telefono, direccion, ciudad, pais, fechaNacimiento, idioma);

        } catch (IllegalArgumentException e) {
            flash.addFlashAttribute("errorDatos", traducir(e.getMessage(), locale));
            return "redirect:/user/profile";
        }

        localeResolver.setLocale(request, response, idioma.toLocale());

        flash.addFlashAttribute("okDatos", traducir("perfil.ok.datos", idioma.toLocale()));

        return "redirect:/user/profile";
    }

    @PostMapping("/user/profile/imagen")
    public String cambiarImagen(Authentication authentication,
            @RequestParam("imagen") MultipartFile archivo,
            @RequestParam(value = "textoAlternativo", required = false) String textoAlternativo,
            RedirectAttributes flash, Locale locale) {

        // El usuario sale de la sesion, igual que al guardar los datos
        Usuario usuario = usuarioService.buscarUsuarioXEmail(authentication.getName());

        try {
            // El servicio lanza ImagenInvalidaException si la imagen no es valida
            usuarioService.guardarImagenPerfil(usuario.getId(), archivo, textoAlternativo);
        } catch (ImagenInvalidaException e) {
            flash.addFlashAttribute("errorImagen", traducir(e.getMessage(), locale));
            return "redirect:/user/profile";
        }

        flash.addFlashAttribute("okImagen", traducir("perfil.ok.imagen", locale));

        return "redirect:/user/profile";
    }

    // Convierte una clave i18n al idioma del usuario; si no existe devuelve la propia clave
    private String traducir(String clave, Locale locale) {
        return messageSource.getMessage(clave, null, clave, locale);
    }
}
