package ru.rut_miit.pd.engine;

public abstract class EngineEvent<T> {
    private T data;

    protected EngineEvent(T data) {
        this.data = data;
    }
    protected EngineEvent(){}

    public T getData() {
        return data;
    }
}
