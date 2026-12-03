package ru.rut_miit.pd.systems.gui.event;

import ru.rut_miit.pd.dto.SensorSetter;
import ru.rut_miit.pd.engine.EngineEvent;

public class GuiSetSensorEvent extends EngineEvent<SensorSetter> {
    /**Событие: Вызывается GUI для передачи в СИД значений датчиков*/
    public GuiSetSensorEvent(SensorSetter data) {
        super(data);
    }
}
