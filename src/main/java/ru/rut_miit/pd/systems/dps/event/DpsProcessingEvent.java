package ru.rut_miit.pd.systems.dps.event;

import ru.rut_miit.pd.engine.EngineEvent;

public class DpsProcessingEvent extends EngineEvent<Boolean> {
    /**Событие: Вызывается в GUI при изменении статуса "в обработке" СОД*/
    public DpsProcessingEvent(Boolean data) {
        super(data);
    }
}
