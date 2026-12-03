package ru.rut_miit.pd.engine;

import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.Logger;

public abstract class EngineSystem {
    private final Engine engine;
    private final Logger logger;

    protected EngineSystem(Engine engine) {
        this.engine = engine;
        this.logger = Logger.getLogger(this.getClass().getName());
        this.logger.setLevel(getEngine().getLoggingLevel());
        for (Handler handler : logger.getHandlers()) {
            handler.setLevel(getEngine().getLoggingLevel());
        }
    }

    protected Engine getEngine() {
        return engine;
    }

    protected Logger getLogger() {
        return logger;
    }
}
