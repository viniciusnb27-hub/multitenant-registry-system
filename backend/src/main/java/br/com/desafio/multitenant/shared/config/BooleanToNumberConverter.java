package br.com.desafio.multitenant.shared.config;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.math.BigDecimal;

@Converter
public class BooleanToNumberConverter implements AttributeConverter<Boolean, BigDecimal> {

    @Override
    public BigDecimal convertToDatabaseColumn(Boolean value) {
        if (value == null) {
            return null;
        }
        return value ? BigDecimal.ONE : BigDecimal.ZERO;
    }

    @Override
    public Boolean convertToEntityAttribute(BigDecimal value) {
        if (value == null) {
            return null;
        }
        return value.signum() != 0;
    }
}
