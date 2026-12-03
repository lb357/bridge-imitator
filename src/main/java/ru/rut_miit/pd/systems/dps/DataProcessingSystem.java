package ru.rut_miit.pd.systems.dps;

import ru.rut_miit.pd.systems.dps.event.DpsScheduleEvent;
import ru.rut_miit.pd.systems.dss.event.DssDataEvent;
import ru.rut_miit.pd.systems.dss.event.DssInstantsEvent;

public interface DataProcessingSystem {
    void onDpsSchedule(DpsScheduleEvent event);
    void onDssData(DssDataEvent event);
    void onDssInstants(DssInstantsEvent event);
}
