package ru.rut_miit.pd.systems.dis.event;

import ru.rut_miit.pd.dto.ConstantSetter;
import ru.rut_miit.pd.dto.SensorSetter;
import ru.rut_miit.pd.engine.EngineEvent;

import java.util.List;

public class DisSensorsEvent extends EngineEvent<List<SensorSetter>> {
    /**Событие: Вызывается СИД для передачи в СХД значений датчиков*/
    public DisSensorsEvent(List<SensorSetter> data) {
        super(data);
    }
}
