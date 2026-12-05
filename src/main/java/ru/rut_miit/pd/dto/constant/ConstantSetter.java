package ru.rut_miit.pd.dto.constant;

public class ConstantSetter<T>{
   private final int id;
   private final T value;

    public ConstantSetter(int id, T value) {
        this.id = id;
        this.value = value;
    }

    public int getId() {
        return id;
    }

    public T getValue() {
        return value;
    }
}
