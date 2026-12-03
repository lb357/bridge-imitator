package ru.rut_miit.pd.systems.dss;

import ru.rut_miit.pd.engine.Engine;
import ru.rut_miit.pd.engine.EngineSystem;
import ru.rut_miit.pd.systems.dis.event.DisConstantsEvent;
import ru.rut_miit.pd.systems.dis.event.DisSensorsEvent;
import ru.rut_miit.pd.systems.dps.event.DpsDataEvent;
import ru.rut_miit.pd.systems.dps.event.DpsInstantsEvent;
import ru.rut_miit.pd.systems.dps.event.DpsResultEvent;
import ru.rut_miit.pd.systems.gui.event.GuiResetEvent;

public class DataStorage extends EngineSystem implements DataStorageSystem {
    public DataStorage(Engine engine) {
        super(engine);
    }
    // todo


    @Override
    public void onDpsData(DpsDataEvent event) {
        //todo
    }

    @Override
    public void onDpsInstants(DpsInstantsEvent event) {
        //todo
    }

    @Override
    public void onDpsResult(DpsResultEvent event) {
        //todo
    }

    @Override
    public void onDisConstants(DisConstantsEvent event) {
        //todo
    }

    @Override
    public void onDisSensors(DisSensorsEvent event) {
        //todo
    }

    @Override
    public void onGuiReset(GuiResetEvent event) {
        //todo
    }
}
