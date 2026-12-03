package ru.rut_miit.pd.systems.dps;

import ru.rut_miit.pd.engine.Engine;
import ru.rut_miit.pd.engine.EngineSystem;
import ru.rut_miit.pd.systems.dps.event.DpsProcessingEvent;
import ru.rut_miit.pd.systems.dps.event.DpsScheduleEvent;

import java.util.concurrent.TimeUnit;

public class DataProcessing extends EngineSystem implements DataProcessingSystem {
    private boolean inProcess = false;

    public DataProcessing(Engine engine) {
        super(engine);
        getEngine().getScheduler().scheduleWithFixedDelay(()->{
            getEngine().publish(new DpsScheduleEvent());
        }, 1, getEngine().getExecutionDelay(), TimeUnit.SECONDS);

        getEngine().subscribe(DpsScheduleEvent.class, this::onSchedule);
    }

    public void process() {
        setProcessing(true);
        System.out.println("Processing...");
        setProcessing(false);
    }

    public void onSchedule(DpsScheduleEvent event) {
        try {
            System.out.println("Scheduled");
            if (!isProcessing()) {
                process();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void setProcessing(boolean inProcess) {
        this.inProcess = inProcess;
        getEngine().publish(new DpsProcessingEvent(inProcess));
    }

    public boolean isProcessing() {
        return inProcess;
    }
}
