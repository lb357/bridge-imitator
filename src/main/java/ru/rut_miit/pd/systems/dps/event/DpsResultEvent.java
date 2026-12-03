package ru.rut_miit.pd.systems.dps.event;

import ru.rut_miit.pd.dto.ProcessResult;
import ru.rut_miit.pd.engine.EngineEvent;

public class DpsResultEvent extends EngineEvent<ProcessResult> {
    /**
     *Событие: По окончанию расчёта отправка в СХД из СОД результатов для сохранения.
     *СХД помечает все данные до заданного момента как обработанные.
     */
    public DpsResultEvent(ProcessResult data) {
        super(data);
    }
}
