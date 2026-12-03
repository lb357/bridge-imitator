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

public class Engine {
    Long executionDelay = 3000L;
    Level loggingLevel = Level.ALL;

    private final DataImitation dataImitation;
    private final DataProcessing dataProcessing;
    private final DataStorage dataStorage;
    private final GraphicalInterface graphicalInterface;

    ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final Map<Class<? extends EngineEvent<?>>, List<Consumer<EngineEvent<?>>>> subscribers = new HashMap<>();

    public Engine() {
        this.dataImitation = new DataImitation(this);
        this.dataProcessing = new DataProcessing(this);
        this.dataStorage = new DataStorage(this);
        this.graphicalInterface = new GraphicalInterface(this);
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
        return executionDelay;
    }

    public Level getLoggingLevel() {
        return loggingLevel;
    }
}
