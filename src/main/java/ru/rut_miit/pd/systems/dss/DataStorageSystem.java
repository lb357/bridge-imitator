package ru.rut_miit.pd.systems.dss;

import ru.rut_miit.pd.systems.dis.event.DisConstantsEvent;
import ru.rut_miit.pd.systems.dis.event.DisSensorsEvent;
import ru.rut_miit.pd.systems.dps.event.DpsDataEvent;
import ru.rut_miit.pd.systems.dps.event.DpsInstantsEvent;
import ru.rut_miit.pd.systems.dps.event.DpsResultEvent;
import ru.rut_miit.pd.systems.gui.event.GuiResetEvent;

public interface DataStorageSystem {
    void onDpsData(DpsDataEvent event);
    void onDpsInstants(DpsInstantsEvent event);
    void onDpsResult(DpsResultEvent event);
    void onDisConstants(DisConstantsEvent event);
    void onDisSensors(DisSensorsEvent event);
    void onGuiReset(GuiResetEvent event);
}
