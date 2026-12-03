package ru.rut_miit.pd.systems.dss.event;

import ru.rut_miit.pd.engine.EngineEvent;

import java.time.Instant;
import java.util.List;

public class DssInstantsEvent extends EngineEvent<List<Instant>> {
    /**
     * Событие: Событие-ответ из СХД в СОД на возврат расчётных моментов времени
     * Временные метки необработанных записей до текущего момента, взятых с шагом getEngine().getExecutionDelay()
     */
    public DssInstantsEvent(List<Instant> data) {
        super(data);
    }
}
