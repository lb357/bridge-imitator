package ru.rut_miit.pd.systems.dis.event;

import ru.rut_miit.pd.dto.constant.ConstantSetter;
import ru.rut_miit.pd.engine.EngineEvent;

import java.util.List;

public class DisConstantsEvent extends EngineEvent<List<ConstantSetter<?>>> {
    /**Событие: Вызывается СИД для передачи в СХД значений констант*/

    public DisConstantsEvent(List<ConstantSetter<?>> data) {
        super(data);
    }
}
