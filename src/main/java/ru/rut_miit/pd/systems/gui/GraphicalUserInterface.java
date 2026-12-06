package ru.rut_miit.pd.systems.gui;

import ru.rut_miit.pd.systems.dps.event.DpsProcessingEvent;
import ru.rut_miit.pd.systems.dss.event.DssInitEvent;
import ru.rut_miit.pd.systems.dss.event.DssUpdatedEvent;

public interface GraphicalUserInterface {
    void onDpsProcessing(DpsProcessingEvent event);
    void onDssUpdated(DssUpdatedEvent event);
    void onDssInit(DssInitEvent event);
}
