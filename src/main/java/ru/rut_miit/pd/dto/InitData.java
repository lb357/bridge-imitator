package ru.rut_miit.pd.dto;

import ru.rut_miit.pd.model.constant.Constant;
import ru.rut_miit.pd.model.sensor.Sensor;
import ru.rut_miit.pd.model.sensor.group.SensorGroup;
import ru.rut_miit.pd.model.sensor.system.SensorSystem;

import java.util.List;

public record InitData(
        List<Sensor> sensors,
        List<SensorSystem> sensorSystems,
        List<SensorGroup> sensorGroups,
        List<Constant<?>> constants
) {}
