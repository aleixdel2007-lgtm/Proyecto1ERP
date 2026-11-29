package config;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
public class ProgresoImportacion {

    private static final int MAXIMO_PROCESOS = 32;

    private static final long CADUCIDAD = 300000;

    public record Progreso(int porcentaje, String fase) {

    }

    private record Cuenta(int hechas, int total, String fase, long sello) {

    }

    private final Map<String, Cuenta> procesos = new ConcurrentHashMap<>();

    public void iniciar(String proceso, int total, String fase) {

        if (proceso == null || proceso.isBlank()) {
            return;
        }

        descartarLosAbandonados();

        procesos.put(proceso, new Cuenta(0, total, fase, System.currentTimeMillis()));
    }

    public void avanzar(String proceso, int hechas, String fase) {

        if (proceso == null || proceso.isBlank()) {
            return;
        }

        Cuenta cuenta = procesos.get(proceso);

        if (cuenta != null) {
            procesos.put(proceso, new Cuenta(hechas, cuenta.total(), fase, cuenta.sello()));
        }
    }

    public void terminar(String proceso) {

        if (proceso != null) {
            procesos.remove(proceso);
        }
    }

    public Progreso consultar(String proceso) {

        Cuenta cuenta = procesos.get(proceso);

        if (cuenta == null) {
            return null;
        }

        if (cuenta.total() == 0) {
            return new Progreso(0, cuenta.fase());
        }

        return new Progreso((int) (cuenta.hechas() * 100L / cuenta.total()), cuenta.fase());
    }

    private void descartarLosAbandonados() {

        if (procesos.size() < MAXIMO_PROCESOS) {
            return;
        }

        long limite = System.currentTimeMillis() - CADUCIDAD;

        procesos.values().removeIf(cuenta -> cuenta.sello() < limite);
    }
}
