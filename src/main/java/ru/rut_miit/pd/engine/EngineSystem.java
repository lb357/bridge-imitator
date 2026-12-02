package ru.rut_miit.pd.engine;

public abstract class EngineSystem {
    private final Engine engine;
    protected EngineSystem(Engine engine) {
        this.engine = engine;
    }

    protected Engine getEngine() {
        return engine;
    }
}
