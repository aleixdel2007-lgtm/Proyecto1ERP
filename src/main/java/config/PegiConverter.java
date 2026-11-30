package config;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import model.catalogo.Pegi;

@Converter
public class PegiConverter implements AttributeConverter<Pegi, Integer> {

    @Override
    public Integer convertToDatabaseColumn(Pegi pegi) {
        return pegi == null ? null : pegi.getEdad();
    }

    @Override
    public Pegi convertToEntityAttribute(Integer edad) {
        return edad == null ? null : Pegi.desdeEdad(edad);
    }
}
