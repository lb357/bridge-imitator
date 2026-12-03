package ru.rut_miit.pd.systems.dis;

import ru.rut_miit.pd.systems.gui.event.*;

public interface DataImitationSystem {
    void onGuiSetConstant(GuiSetConstantEvent event);
    void onGuiSetConstantFile(GuiSetConstantFileEvent event);
    void onGuiSetSensor(GuiSetSensorEvent event);
    void onGuiSetSensorNowFile(GuiSetSensorFileNowEvent event);
    void onGuiSetSensorPostFile(GuiSetSensorFilePostEvent event);
}
