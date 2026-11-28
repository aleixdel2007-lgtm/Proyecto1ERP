package model.seguridad;

import java.util.Locale;

public enum Idioma {

    ES, EN, CA;

    public Locale toLocale() {
        return Locale.forLanguageTag(name().toLowerCase(Locale.ROOT));
    }
}
