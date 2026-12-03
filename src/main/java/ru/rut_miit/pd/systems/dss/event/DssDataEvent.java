package ru.rut_miit.pd.systems.dss.event;

import ru.rut_miit.pd.dto.InstantData;
import ru.rut_miit.pd.engine.EngineEvent;

import java.time.Instant;
import java.util.List;

public class DssDataEvent extends EngineEvent<InstantData> {
    /**
     *Событие: Событие-ответ из СХД в СОД на возврат расчётных данных в заданный момент времени
     * Последние результаты каждого датчика до указанного момента + константы и системы
     */
    public DssDataEvent(InstantData data) {
        super(data);
    }
}
