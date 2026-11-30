package controller;

import exception.imagen.ImagenInvalidaException;
import exception.precio.PrecioDescuentoInvalidoException;
import exception.precio.PrecioInvalidoException;
import exception.videojuego.ProveedorObligatorioException;
import exception.videojuego.VideojuegoConReferenciasException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import model.catalogo.Categoria;
import model.catalogo.ImagenVideojuego;
import model.catalogo.Plataforma;
import model.catalogo.TipoImagen;
import model.catalogo.Videojuego;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import service.interfaces.VideojuegoService;

@Controller
public class ControllerVideojuego {

    @Autowired
    private VideojuegoService videojuegoService;

    @Autowired
    private MessageSource messageSource;

    // Dos tablas: juegos propios y juegos de colaboradores, cada una con su paginacion
    @GetMapping("/catalogo/videojuegos")
    public String listarVideojuegos(
            @RequestParam(required = false) String texto,
            @RequestParam(required = false) Long categoriaId,
            @RequestParam(required = false) Long plataformaId,
            @RequestParam(required = false) BigDecimal precioMin,
            @RequestParam(required = false) BigDecimal precioMax,
            @RequestParam(required = false) Boolean activo,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "0") int paginaColaborador,
            Model model) {

        // Propios: los del distribuidor. Colaboradores: los que suben los estudios
        List<Videojuego> propios = videojuegoService.listarVideojuegosPropios(
                texto, categoriaId, plataformaId, precioMin, precioMax, activo);

        List<Videojuego> deColaboradores = videojuegoService.listarVideojuegosDeColaboradores(
                texto, categoriaId, plataformaId, precioMin, precioMax, activo);

        model.addAttribute("videojuegos", propios);
        model.addAttribute("portadas", videojuegoService.listarPortadas(propios));
        model.addAttribute("juegosColaboradores", deColaboradores);
        model.addAttribute("portadasColaboradores", videojuegoService.listarPortadas(deColaboradores));
        model.addAttribute("categorias", videojuegoService.listarCategorias());
        model.addAttribute("plataformas", videojuegoService.listarPlataformas());

        // Filtros y paginas de vuelta, para que sigan marcados
        model.addAttribute("texto", texto);
        model.addAttribute("categoriaId", categoriaId);
        model.addAttribute("plataformaId", plataformaId);
        model.addAttribute("precioMin", precioMin);
        model.addAttribute("precioMax", precioMax);
        model.addAttribute("activo", activo);
        model.addAttribute("pagina", Math.max(0, pagina));
        model.addAttribute("paginaColaborador", Math.max(0, paginaColaborador));

        return "catalogo/videojuegos";
    }

    @GetMapping("/catalogo/videojuegos/nuevo")
    public String nuevoVideojuego(Model model) {

        model.addAttribute("videojuego", new Videojuego());
        // Formulario en blanco: sin proveedor, categorias ni plataformas marcadas
        cargarCatalogos(model, null, new HashSet<>(), new HashSet<>());

        return "catalogo/videojuego";
    }

    @GetMapping("/catalogo/videojuegos/editar/{id}")
    public String editarVideojuego(@PathVariable Long id, Model model) {

        Videojuego videojuego = videojuegoService.buscarVideojuegoXId(id);
        model.addAttribute("videojuego", videojuego);

        // Lo marcado es lo que tiene guardado el juego
        cargarCatalogos(model, idDelProveedor(videojuego),
                idsDeCategorias(videojuego), idsDePlataformas(videojuego));
        cargarImagenes(model, id);

        return "catalogo/videojuego";
    }

    // Sirve para crear y para editar: sin id es un juego nuevo
    @PostMapping("/catalogo/videojuegos/guardar")
    public String guardarVideojuego(
            @ModelAttribute("videojuego") Videojuego videojuego,
            @RequestParam(required = false) Long proveedorId,
            @RequestParam(required = false) List<Long> categoriaIds,
            @RequestParam(required = false) List<Long> plataformaIds,
            Model model,
            RedirectAttributes flash,
            Locale locale) {

        try {
            // El servicio valida proveedor y precios, y relaciona las categorias y plataformas por id
            videojuegoService.guardarVideojuego(videojuego, proveedorId, categoriaIds, plataformaIds);

        } catch (ProveedorObligatorioException | PrecioInvalidoException
                | PrecioDescuentoInvalidoException | IllegalArgumentException e) {

            // Se vuelve al formulario con el error y con lo que el usuario acababa de marcar
            model.addAttribute("error", traducir(e, locale));
            cargarCatalogos(model, proveedorId, conjuntoDe(categoriaIds), conjuntoDe(plataformaIds));

            return "catalogo/videojuego";
        }

        flash.addFlashAttribute("mensaje", messageSource.getMessage("videojuegos.ok.guardado", null, locale));

        return "redirect:/catalogo/videojuegos";
    }

    @PostMapping("/catalogo/videojuegos/eliminar/{id}")
    public String eliminarVideojuego(@PathVariable Long id, RedirectAttributes flash,
            Locale locale) {

        try {
            videojuegoService.eliminarVideojuego(id);

        } catch (VideojuegoConReferenciasException e) {
            // No se borra un juego que ya aparece en pedidos u otros registros
            flash.addFlashAttribute("error", traducir(e, locale));
            return "redirect:/catalogo/videojuegos";
        }

        flash.addFlashAttribute("mensaje", messageSource.getMessage("videojuegos.ok.eliminado", null, locale));

        return "redirect:/catalogo/videojuegos";
    }

    // Reutiliza la ficha de la tienda para ver el juego antes de publicarlo
    @GetMapping("/catalogo/videojuegos/{id}/vista-previa")
    public String vistaPreviaVideojuego(@PathVariable Long id, Model model) {

        model.addAttribute("videojuego", videojuegoService.buscarVideojuegoXId(id));
        model.addAttribute("vistaPrevia", true);
        cargarImagenes(model, id);

        return "client/ficha";
    }

    @PostMapping("/catalogo/videojuegos/{id}/imagenes")
    public String guardarImagen(@PathVariable Long id,
                                @RequestParam("archivo") MultipartFile archivo,
                                @RequestParam("tipo") TipoImagen tipo,
                                @RequestParam(value = "textoAlternativo", required = false) String textoAlternativo,
                                RedirectAttributes flash, Locale locale) {

        try {
            videojuegoService.guardarImagen(id, archivo, tipo, textoAlternativo);
            flash.addFlashAttribute("mensaje", messageSource.getMessage("videojuegos.ok.imagenAnadida", null, locale));

        } catch (ImagenInvalidaException | IllegalArgumentException e) {
            flash.addFlashAttribute("error", traducir(e, locale));
        }

        return "redirect:/catalogo/videojuegos/editar/" + id;
    }

    @PostMapping("/catalogo/videojuegos/{id}/imagenes/{imagenId}/eliminar")
    public String eliminarImagen(@PathVariable Long id, @PathVariable Long imagenId,
                                 RedirectAttributes flash, Locale locale) {

        videojuegoService.eliminarImagen(id, imagenId);
        flash.addFlashAttribute("mensaje", messageSource.getMessage("videojuegos.ok.imagenEliminada", null, locale));

        return "redirect:/catalogo/videojuegos/editar/" + id;
    }

    // El mensaje de la excepcion es una clave i18n: se traduce al idioma del usuario
    private String traducir(RuntimeException e, Locale locale) {
        return messageSource.getMessage(e.getMessage(), null, e.getMessage(), locale);
    }

    // Reparte las imagenes del juego por tipo: una portada, un banner y varias capturas
    private void cargarImagenes(Model model, Long id) {

        ImagenVideojuego portada = null;
        ImagenVideojuego banner = null;
        List<ImagenVideojuego> capturas = new ArrayList<>();

        for (ImagenVideojuego imagen : videojuegoService.listarImagenes(id)) {

            if (imagen.getTipo() == TipoImagen.PORTADA && portada == null) {
                portada = imagen;

            } else if (imagen.getTipo() == TipoImagen.BANNER && banner == null) {
                banner = imagen;

            } else if (imagen.getTipo() == TipoImagen.CAPTURA) {
                capturas.add(imagen);
            }
        }

        model.addAttribute("portada", portada);
        model.addAttribute("banner", banner);
        model.addAttribute("capturas", capturas);
    }

    // Lo que necesita el formulario: las listas a elegir y los ids ya marcados
    private void cargarCatalogos(Model model, Long proveedorId,
                                 Set<Long> categoriasMarcadas, Set<Long> plataformasMarcadas) {

        model.addAttribute("proveedores", videojuegoService.listarProveedoresActivos());
        model.addAttribute("categorias", videojuegoService.listarCategorias());
        model.addAttribute("plataformas", videojuegoService.listarPlataformas());
        model.addAttribute("pegis", videojuegoService.listarPegis());

        model.addAttribute("proveedorId", proveedorId);
        model.addAttribute("categoriasMarcadas", categoriasMarcadas);
        model.addAttribute("plataformasMarcadas", plataformasMarcadas);
    }

    private Long idDelProveedor(Videojuego videojuego) {
        return videojuego.getProveedor() == null ? null : videojuego.getProveedor().getId();
    }

    private Set<Long> idsDeCategorias(Videojuego videojuego) {

        Set<Long> ids = new HashSet<>();

        for (Categoria categoria : videojuego.getCategorias()) {
            ids.add(categoria.getId());
        }
        return ids;
    }

    private Set<Long> idsDePlataformas(Videojuego videojuego) {

        Set<Long> ids = new HashSet<>();

        for (Plataforma plataforma : videojuego.getPlataformas()) {
            ids.add(plataforma.getId());
        }
        return ids;
    }

    private Set<Long> conjuntoDe(List<Long> ids) {
        return ids == null ? new HashSet<>() : new HashSet<>(ids);
    }
}
