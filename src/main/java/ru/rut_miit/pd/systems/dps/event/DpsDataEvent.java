package ru.rut_miit.pd.systems.dps.event;

import ru.rut_miit.pd.engine.EngineEvent;

public class DpsDataEvent extends EngineEvent<Integer> {
    // Событие-запрос из СОД в СХД на получение расчётных данных в заданный момент времени
    public DpsDataEvent(Integer data) {
        super(data);
    }
}