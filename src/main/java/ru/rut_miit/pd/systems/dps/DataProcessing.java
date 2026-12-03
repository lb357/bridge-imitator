package ru.rut_miit.pd.systems.dps;

import ru.rut_miit.pd.engine.Engine;
import ru.rut_miit.pd.engine.EngineSystem;
import ru.rut_miit.pd.systems.dps.event.DpsProcessingEvent;
import ru.rut_miit.pd.systems.dps.event.DpsScheduleEvent;
import ru.rut_miit.pd.systems.dss.event.DssDataEvent;
import ru.rut_miit.pd.systems.dss.event.DssInstantsEvent;

import java.util.concurrent.TimeUnit;

public class DataProcessing extends EngineSystem implements DataProcessingSystem {
    private boolean inProcess = false;

    public DataProcessing(Engine engine) {
        super(engine);
        getEngine().getScheduler().scheduleWithFixedDelay(()->{
            getEngine().publish(new DpsScheduleEvent());
        }, 1, getEngine().getExecutionDelay(), TimeUnit.MILLISECONDS);

        getEngine().subscribe(DpsScheduleEvent.class, this::onDpsSchedule);
    }

    public void process() {
        setProcessing(true);
        System.out.println("Processing...");
        setProcessing(false);
    }

    public void onDpsSchedule(DpsScheduleEvent event) {
        try {
            System.out.println("Scheduled");
            if (!isProcessing()) {
                process();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public void onDssData(DssDataEvent event) {
        //todo
    }

    @Override
    public void onDssInstants(DssInstantsEvent event) {
        //todo
    }

    public void setProcessing(boolean inProcess) {
        this.inProcess = inProcess;
        getEngine().publish(new DpsProcessingEvent(inProcess));
    }

    public boolean isProcessing() {
        return inProcess;
    }
}
