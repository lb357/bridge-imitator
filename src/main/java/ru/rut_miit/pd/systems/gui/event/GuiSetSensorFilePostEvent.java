package ru.rut_miit.pd.systems.gui.event;

import ru.rut_miit.pd.engine.EngineEvent;

public class GuiSetSensorFilePostEvent extends EngineEvent<String> {
    /**Событие: Вызывается GUI для передачи в СИД пути к файлу значений датчиков (постобработка)*/
    public GuiSetSensorFilePostEvent(String data) {
        super(data);
    }
}
