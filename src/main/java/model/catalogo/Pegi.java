package model.catalogo;

public enum Pegi {
    PEGI_3(3),
    PEGI_7(7),
    PEGI_12(12),
    PEGI_16(16),
    PEGI_18(18);

    private final int edad;

    Pegi(int edad) {
        this.edad = edad;
    }

    public int getEdad() {
        return edad;
    }

    public static Pegi desdeEdad(int edad) {
        for (Pegi pegi : values()) {
            if (pegi.edad == edad) {
                return pegi;
            }
        }
        return null;
    }

    public static Pegi desdeNombre(String nombre) {
        for (Pegi pegi : values()) {
            if (pegi.name().equals(nombre)) {
                return pegi;
            }
        }
        return null;
    }
}
