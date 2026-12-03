package ru.rut_miit.pd.systems.dps.event;

import ru.rut_miit.pd.engine.EngineEvent;

public class DpsScheduleEvent extends EngineEvent<Void> {
    /**Событие: Автоматически периодически вызывается для обработки в СОД*/
    public DpsScheduleEvent() {
        super();
    }
}
