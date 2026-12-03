package ru.rut_miit.pd.systems.dis;

import ru.rut_miit.pd.engine.Engine;
import ru.rut_miit.pd.engine.EngineSystem;
import ru.rut_miit.pd.systems.gui.event.*;

public class DataImitation extends EngineSystem implements DataImitationSystem {
    public DataImitation(Engine engine) {
        super(engine);
    }
    //todo


    @Override
    public void onGuiSetConstant(GuiSetConstantEvent event) {
        //todo
    }

    @Override
    public void onGuiSetConstantFile(GuiSetConstantFileEvent event) {
        //todo
    }

    @Override
    public void onGuiSetSensor(GuiSetSensorEvent event) {
        //todo
    }

    @Override
    public void onGuiSetSensorNowFile(GuiSetSensorFileNowEvent event) {
        //todo
    }

    @Override
    public void onGuiSetSensorPostFile(GuiSetSensorFilePostEvent event) {
        //todo
    }
}
