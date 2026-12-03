package ru.rut_miit.pd.systems.gui.event;

import ru.rut_miit.pd.engine.EngineEvent;

public class GuiSetSensorFileNowEvent extends EngineEvent<String> {
    /**Событие: Вызывается GUI для передачи в СИД пути к файлу значений датчиков (в реальном времени)*/
    public GuiSetSensorFileNowEvent(String data) {
        super(data);
    }
}
