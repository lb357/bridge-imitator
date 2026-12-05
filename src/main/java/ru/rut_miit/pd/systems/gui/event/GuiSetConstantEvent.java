package ru.rut_miit.pd.systems.gui.event;

import ru.rut_miit.pd.dto.constant.ConstantSetter;
import ru.rut_miit.pd.engine.EngineEvent;

public class GuiSetConstantEvent extends EngineEvent<ConstantSetter<?>> {
    /**Событие: Вызывается GUI для передачи в СИД констант*/
    public GuiSetConstantEvent(ConstantSetter<?> data) {
        super(data);
    }
}
