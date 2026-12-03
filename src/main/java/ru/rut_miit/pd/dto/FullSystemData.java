package ru.rut_miit.pd.dto;

import ru.rut_miit.pd.model.SafetyValue;
import ru.rut_miit.pd.model.TrendValue;
import ru.rut_miit.pd.model.constant.Constant;
import ru.rut_miit.pd.model.sensor.SensorValue;
import ru.rut_miit.pd.model.sensor.group.SensorGroupValue;
import ru.rut_miit.pd.model.sensor.system.SensorSystemValue;

import java.util.List;

public record FullSystemData(
        List<SensorValue> sensorValues,
        List<Constant<?>> constants,
        SafetyValue safetyValue,
        List<SensorSystemValue> sensorSystemValues,
        List<SensorGroupValue> sensorGroupValues,
        TrendValue trendValue
        ) {}
