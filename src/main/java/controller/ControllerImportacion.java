package controller;

import config.ProgresoImportacion;
import config.ProgresoImportacion.Progreso;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.MessageSource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class ControllerImportacion {

    @Autowired
    private ProgresoImportacion progresoImportacion;

    @Autowired
    private MessageSource messageSource;

    @GetMapping("/admin/importar/progreso")
    public ResponseEntity<Map<String, Object>> progreso(@RequestParam String proceso, Locale locale) {

        Progreso progreso = progresoImportacion.consultar(proceso);

        if (progreso == null) {
            return ResponseEntity.ok(Map.of());
        }

        return ResponseEntity.ok(Map.of(
                "porcentaje", progreso.porcentaje(),
                "fase", messageSource.getMessage(progreso.fase(), null, progreso.fase(), locale)));
    }
}
