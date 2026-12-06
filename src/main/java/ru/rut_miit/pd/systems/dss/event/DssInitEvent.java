package ru.rut_miit.pd.systems.dss.event;

import ru.rut_miit.pd.dto.InitData;
import ru.rut_miit.pd.engine.EngineEvent;

public class DssInitEvent extends EngineEvent<InitData> {
    /**
     * Событие: Событие вызываемое после reset вместе с
     * DssDataEvent из СХД в ГПИ на возврат актуальных неизменяемых данных и констант
     */

    public DssInitEvent(InitData data) {
        super(data);
    }
}
