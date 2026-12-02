package ru.rut_miit.pd.model.sensor;

public enum SensorType {
    StrainGauge("Тензодатчик"),
    Thermometer("Термометр"),
    DeflectionGauge("Виброструнный прогибомер"),
    Altimeter("Высотомер"),
    LvdtSensor("LVDT-датчик"),
    Weaverboard("Снегомер"),
    Anemometer("Анемометр"),
    GnssSensor("ГНСС-ровер");

    private final String name;

    SensorType(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }
}
