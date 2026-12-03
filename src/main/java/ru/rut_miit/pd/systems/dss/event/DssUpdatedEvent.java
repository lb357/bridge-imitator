package ru.rut_miit.pd.systems.dss.event;

import ru.rut_miit.pd.dto.FullSystemData;
import ru.rut_miit.pd.engine.EngineEvent;

public class DssUpdatedEvent extends EngineEvent<FullSystemData> {
    /**Событие: Вызывается в GUI при обновлении данных в СХД (включая первоначальную загрузку)*/
    public DssUpdatedEvent(FullSystemData data) {super(data);}
}
