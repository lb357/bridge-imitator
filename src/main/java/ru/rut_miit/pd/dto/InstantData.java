package ru.rut_miit.pd.dto;

import ru.rut_miit.pd.model.sensor.SensorValue;
import ru.rut_miit.pd.model.sensor.group.SensorGroup;

import java.time.Instant;
import java.util.List;

public record InstantData (
        Instant time,
        List<SensorValue> sensorValues,
        List<SensorGroup> sensorGroups
){}
