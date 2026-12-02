package ru.rut_miit.pd.model.constant;

public class Constant<T extends Number> {
    private final int id;
    private final String label;
    private final T value;
    private final String unit;

    public Constant(int id, String label, T value, String unit) {
        this.id = id;
        this.label = label;
        this.value = value;
        this.unit = unit;
    }

    public int getId() {
        return id;
    }

    public String getLabel() {
        return label;
    }

    public T getValue() {
        return value;
    }

    public String getUnit() {
        return unit;
    }
}
