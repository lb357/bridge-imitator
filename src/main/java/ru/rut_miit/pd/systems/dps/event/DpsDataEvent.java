package ru.rut_miit.pd.systems.dps.event;

import ru.rut_miit.pd.engine.EngineEvent;

import java.time.Instant;

public class DpsDataEvent extends EngineEvent<Instant> {
    /**Событие: Событие-запрос из СОД в СХД на получение расчётных данных в заданный момент времени*/
    public DpsDataEvent(Instant data) {
        super(data);
    }
}