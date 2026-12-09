package ru.rut_miit.pd.engine;

import javafx.stage.Stage;
import ru.rut_miit.pd.systems.dis.DataImitation;
import ru.rut_miit.pd.systems.dps.DataProcessing;
import ru.rut_miit.pd.systems.dss.DataStorage;
import ru.rut_miit.pd.systems.gui.GraphicalInterface;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

public class Engine {
    private static final String VERSION = "1.3";
    private static final String GITHUB_URL = "https://github.com/lb357/bridge-imitator";
    private static final Long EXECUTION_DELAY = 1000L;
    private static final Level LOGGING_LEVEL = Level.INFO;

    ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final Map<Class<? extends EngineEvent<?>>, List<Consumer<EngineEvent<?>>>> subscribers = new HashMap<>();

    private final DataImitation dataImitation = new DataImitation(this);
    private final DataProcessing dataProcessing = new DataProcessing(this);
    private final DataStorage dataStorage = new DataStorage(this);
    private final GraphicalInterface graphicalInterface = new GraphicalInterface(this);

    public Engine() {
        Logger logger = Logger.getLogger(this.getClass().getName());
        logger.setLevel(getLoggingLevel());
        logger.info("Bridge Imitator (version %s)".formatted(getVersion()));
        logger.info("See more information on our GitHub: %s".formatted(GITHUB_URL));
        logger.info("UVP-212 (2/25) RUT (MIIT)");
    }

    public <E extends EngineEvent<?>> void subscribe(Class<E> engineEventType, Consumer<E> handler) {
        Consumer<EngineEvent<?>> safeHandler = engineEvent -> {
            if (engineEventType.isInstance(engineEvent)) {
                handler.accept(engineEventType.cast(engineEvent));
            } else {
                throw new IllegalArgumentException(
                        "provided illegal event class"
                );
            }
        };
        subscribers.computeIfAbsent(engineEventType, k -> new ArrayList<>()).add(safeHandler);
    }

    public void publish(EngineEvent<?> engineEvent) {
        List<Consumer<EngineEvent<?>>> handlers = subscribers.get(engineEvent.getClass());
        if (handlers != null) {
            for (Consumer<EngineEvent<?>> handler : handlers) {
                handler.accept(engineEvent);
            }
        }
    }

    public ScheduledExecutorService getScheduler() {
        return scheduler;
    }

    public void start(Stage primaryStage) {
        graphicalInterface.attach(primaryStage);
    }

    public void stop() {
        scheduler.close();
    }

    public Instant getTime(){
        return Instant.now();
    }

    public Long getExecutionDelay() {
        return EXECUTION_DELAY;
    }

    public Level getLoggingLevel() {
        return LOGGING_LEVEL;
    }

    public String getVersion() {return VERSION;}

}
