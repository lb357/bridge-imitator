package ru.rut_miit.pd;

public abstract class Config {
    protected Config() {
        // todo
        load();
    }

    protected Integer getInteger(String parameter) {
        return null;
        // todo
    }

    protected String getString(String parameter) {
        return null;
        // todo
    }

    protected Double getDouble(String parameter) {
        return null;
        // todo
    }

    protected abstract void load();
}
