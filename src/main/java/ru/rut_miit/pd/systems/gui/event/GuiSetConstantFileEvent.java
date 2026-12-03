package ru.rut_miit.pd.systems.gui.event;

import ru.rut_miit.pd.engine.EngineEvent;

public class GuiSetConstantFileEvent extends EngineEvent<String> {
    /**Событие: Вызывается GUI для передачи в СИД пути к файлу констант*/
    public GuiSetConstantFileEvent(String data) {
        super(data);
    }
}
