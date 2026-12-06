package ru.rut_miit.pd.systems.dis;

import ru.rut_miit.pd.dto.SensorSetter;
import ru.rut_miit.pd.dto.constant.ConstantSetter;
import ru.rut_miit.pd.engine.Engine;
import ru.rut_miit.pd.engine.EngineSystem;
import ru.rut_miit.pd.systems.dis.event.DisConstantsEvent;
import ru.rut_miit.pd.systems.dis.event.DisSensorsEvent;
import ru.rut_miit.pd.systems.gui.event.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Level;

public class DataImitation extends EngineSystem implements DataImitationSystem {

    public DataImitation(Engine engine) {
        super(engine);

        getEngine().subscribe(GuiSetConstantEvent.class, this::onGuiSetConstant);
        getEngine().subscribe(GuiSetConstantFileEvent.class, this::onGuiSetConstantFile);
        getEngine().subscribe(GuiSetSensorEvent.class, this::onGuiSetSensor);
        getEngine().subscribe(GuiSetSensorFileNowEvent.class, this::onGuiSetSensorNowFile);
        getEngine().subscribe(GuiSetSensorFilePostEvent.class, this::onGuiSetSensorPostFile);
    }


    private boolean fileExistsOrLogError(String path) {
        if (!Files.isRegularFile(Path.of(path)) || !Files.isReadable(Path.of(path))) {
            getLogger().log(
                Level.SEVERE, String.format(
                    "File at the provided path hasn't been found or cannot be accessed: %s", path
                )
            );
            return false;
        }
        return true;
    }

    @Override
    public void onGuiSetConstant(GuiSetConstantEvent event) {
        if(event == null) return;

        if (event.getData() == null) return;

        List<ConstantSetter<?>> constants = List.of(
            event.getData()
        );

        getEngine().publish(
            new DisConstantsEvent(constants)
        );
    }

    @Override
    public void onGuiSetConstantFile(GuiSetConstantFileEvent event) {
        if(event == null) return;

        if (event.getData() == null) return;

        if(!fileExistsOrLogError(event.getData())) return;

        Path pathToFile = Path.of(event.getData());

        List<ConstantSetter<?>> constants;
        try {
            constants = JsonMapper.parseConstants(pathToFile);
        } catch (IOException | IllegalArgumentException e) {
            getLogger().log(Level.SEVERE, "Cannot load constants from " + pathToFile, e);
            return;
        }
        getEngine().publish(new DisConstantsEvent(constants));
    }

    @Override
    public void onGuiSetSensor(GuiSetSensorEvent event) {
        if(event == null) return;

        if (event.getData() == null) return;

        List<SensorSetter> sensors = List.of(
            event.getData()
        );

        getEngine().publish(
            new DisSensorsEvent(sensors)
        );
    }

    @Override
    public void onGuiSetSensorNowFile(GuiSetSensorFileNowEvent event) {
        if(event == null) return;

        if (event.getData() == null) return;

        if (!fileExistsOrLogError(event.getData())) return;

        List<SensorSetter> sensors;
        try {
            sensors = JsonMapper.parseSensorsRelativeTo(
                    Path.of(event.getData()), getEngine().getTime(), false);
        } catch (IOException | IllegalArgumentException e) {
            getLogger().log(Level.SEVERE, "Cannot load sensors from " + event.getData(), e);
            return;
        }
        if (!sensors.isEmpty()) getEngine().publish(new DisSensorsEvent(sensors));
    }

    @Override
    public void onGuiSetSensorPostFile(GuiSetSensorFilePostEvent event) {
        if(event == null) return;

        if (event.getData() == null) return;

        if (!fileExistsOrLogError(event.getData())) return;

        List<SensorSetter> sensors;
        try {
            sensors = JsonMapper.parseSensorsRelativeTo(
                    Path.of(event.getData()), getEngine().getTime(), true);
        } catch (IOException | IllegalArgumentException e) {
            getLogger().log(Level.SEVERE, "Cannot load sensors from " + event.getData(), e);
            return;
        }
        if (!sensors.isEmpty()) getEngine().publish(new DisSensorsEvent(sensors));
    }
}
