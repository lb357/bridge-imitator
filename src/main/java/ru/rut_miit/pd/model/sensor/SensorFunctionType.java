package ru.rut_miit.pd.model.sensor;

public enum SensorFunctionType {
    StrainGauge(SensorType.StrainGauge, "Относительная деформация", -3000.0, 3000.0, "мкд"),
    Thermometer(SensorType.Thermometer, "Температура воздуха", -100.0, 100.0, "градус Цельсия"),
    DeflectionGauge(SensorType.DeflectionGauge, "Вертикальный прогиб пролётного строения", -100.0, 300.0, "мм"),
    Altimeter(SensorType.Altimeter, "Высота над заданной точкой отсчёта", -1000.0, 1000.0, "м"),
    LvdtSensor(SensorType.LvdtSensor, "Ход деформационных швов", -150.0, 150.0, "мм"),
    Weaverboard(SensorType.Weaverboard, "Количество выпавшего снега (столбика пробы)", 0.0, 1000.0, "мм"),
    AnemometerDirection(SensorType.Anemometer, "Направление ветра (угол относительно боковой нормали моста)", -180.0, 180.0, "градус"),
    AnemometerSpeed(SensorType.Anemometer, "Скорость ветра", 0.3, 60.0, "м/с"),
    GnssSensorN(SensorType.GnssSensor, "Смещение dN на север", -500.0, 500.0, "мм"),
    GnssSensorE(SensorType.GnssSensor, "Смещение dE на восток", -500.0, 500.0, "мм"),
    GnssSensorU(SensorType.GnssSensor, "Смещение dU по высоте", -500.0, 500.0, "мм");

    private final SensorType sensorType;
    private final String description;
    private final Double minValue;
    private final Double maxValue;
    private final String unit;

    SensorFunctionType(SensorType sensorType, String description, Double minValue, Double maxValue, String unit) {
        this.sensorType = sensorType;
        this.description = description;
        this.minValue = minValue;
        this.maxValue = maxValue;
        this.unit = unit;
    }

    public SensorType getSensorType() {
        return sensorType;
    }

    public String getDescription() {
        return description;
    }

    public Double getMinValue() {
        return minValue;
    }

    public Double getMaxValue() {
        return maxValue;
    }

    public String getUnit() {
        return unit;
    }
}
