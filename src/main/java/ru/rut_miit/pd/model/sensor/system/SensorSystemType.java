package ru.rut_miit.pd.model.sensor.system;

public enum SensorSystemType {
    VALUE("Значение отклонения"),
    DELTA("Отклонение от константы"),
    SRDCOS("Отклонение с учетом квадрата радиального фактора по OX"),
    SRDSIN("Отклонение с учетом квадрата радиального фактора по OY"),
    PRODUCT("Произведение значения отклонения и константы, зависящей от другого значения");

    private final String description;

    SensorSystemType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
