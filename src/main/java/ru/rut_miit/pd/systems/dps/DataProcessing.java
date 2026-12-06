package ru.rut_miit.pd.systems.dps;

import ru.rut_miit.pd.dto.InstantData;
import ru.rut_miit.pd.dto.ProcessResult;
import ru.rut_miit.pd.engine.Engine;
import ru.rut_miit.pd.engine.EngineSystem;
import ru.rut_miit.pd.model.SafetyValue;
import ru.rut_miit.pd.model.SystemStatus;
import ru.rut_miit.pd.model.TrendValue;
import ru.rut_miit.pd.model.constant.Constant;
import ru.rut_miit.pd.model.constant.DoubleConstant;
import ru.rut_miit.pd.model.constant.TableConstant;
import ru.rut_miit.pd.model.sensor.Sensor;
import ru.rut_miit.pd.model.sensor.SensorValue;
import ru.rut_miit.pd.model.sensor.group.SensorGroup;
import ru.rut_miit.pd.model.sensor.group.SensorGroupValue;
import ru.rut_miit.pd.model.sensor.system.SensorSystem;
import ru.rut_miit.pd.model.sensor.system.SensorSystemType;
import ru.rut_miit.pd.model.sensor.system.SensorSystemValue;
import ru.rut_miit.pd.systems.dps.event.*;
import ru.rut_miit.pd.systems.dss.event.DssDataEvent;
import ru.rut_miit.pd.systems.dss.event.DssInstantsEvent;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

public class DataProcessing extends EngineSystem implements DataProcessingSystem {
    private boolean inProcess = false;

    public DataProcessing(Engine engine) {
        super(engine);

        getEngine().getScheduler().scheduleWithFixedDelay(()->
                getEngine().publish(new DpsScheduleEvent()),
                1, getEngine().getExecutionDelay(), TimeUnit.MILLISECONDS);

        getEngine().subscribe(DpsScheduleEvent.class, this::onDpsSchedule);
        getEngine().subscribe(DssDataEvent.class, this::onDssData);
        getEngine().subscribe(DssInstantsEvent.class, this::onDssInstants);
    }

    public void process(InstantData data) {
        Instant time = data.time();
        Map<Sensor, Double> sensorValues = new HashMap<>();
        data.sensorValues().forEach(
                (SensorValue sensorValue) -> sensorValues.put(sensorValue.getSensor(), sensorValue.getValue())
        );
        List<SensorGroup> sensorGroups = data.sensorGroups();

        List<SensorSystemValue> sensorSystemValues = new ArrayList<>();
        List<SensorGroupValue> sensorGroupValues = new ArrayList<>();

        for (SensorGroup sensorGroup: sensorGroups) {
            List<SensorSystem> sensorSystems = sensorGroup.getSensorSystems();
            List<SensorSystemValue> groupSensorSystemValues = new ArrayList<>();
            for (SensorSystem sensorSystem: sensorSystems) {
                List<Double> systemSensorsValues = sensorSystem.getSensors().stream().map(sensorValues::get).toList();
                Double xi = xiFunction(sensorSystem.getSensorSystemType(), systemSensorsValues, sensorSystem.getConstants());
                //if (xi == null) throw new IllegalArgumentException("Incorrect sensor system");
                if (xi == null) {
                    getLogger().log(Level.WARNING, "Incorrect sensor system or values not found for sensor system #%d %s".formatted(
                            sensorSystem.getId(),
                            sensorSystem.getLabel())
                    );
                    continue;
                }
                double ri = Math.abs(xi/sensorSystem.getStandardValue());
                groupSensorSystemValues.add(new SensorSystemValue(time, sensorSystem, ri));
            }
            if (!groupSensorSystemValues.isEmpty()) {
                double sensorGroupValue = groupSensorSystemValues.stream().mapToDouble(SensorSystemValue::getValue).max().getAsDouble();
                sensorGroupValues.add(
                        new SensorGroupValue(time, sensorGroup, sensorGroupValue, getGroupStatus(sensorGroupValue, sensorGroup.getWarningValue()))
                );
            }
            sensorSystemValues.addAll(groupSensorSystemValues);
        }

        if (sensorGroupValues.isEmpty()) {
            return;
        }

        double safetyValue = sensorGroupValues.isEmpty() ? 0 : sensorGroupValues.stream().mapToDouble(SensorGroupValue::getValue).max().getAsDouble();
        double trendValue = sensorGroupValues.isEmpty() ? 0 : sensorGroupValues.stream().mapToDouble(SensorGroupValue::getValue).sum() / sensorGroupValues.size();

        ProcessResult result = new ProcessResult(
                time,
                new SafetyValue(time, safetyValue, getSafetyStatus(safetyValue)),
                sensorSystemValues,
                sensorGroupValues,
                new TrendValue(time, trendValue)
        );

        getEngine().publish(new DpsResultEvent(result));
    }

    private Double xiFunction(
            SensorSystemType sensorSystemType,
            List<Double> systemSensorsValues,
            List<Constant<?>> constants
    ) {
        if (constants.isEmpty()) {
            if (sensorSystemType.equals(SensorSystemType.VALUE)) {
                return systemSensorsValues.getFirst();
            }
        } else {
            if (constants.getFirst() instanceof DoubleConstant) {
                return switch (sensorSystemType) {
                    case DELTA -> systemSensorsValues.getFirst() - ((DoubleConstant) constants.getFirst()).getValue();
                    case SRDCOS -> {
                        if ((systemSensorsValues.size() < 2 || systemSensorsValues.stream().anyMatch(Objects::isNull))) yield null;
                        yield (Math.pow(
                            (systemSensorsValues.get(1) * Math.cos(
                                    Math.toRadians(systemSensorsValues.get(2)) + ((DoubleConstant) constants.getFirst()).getValue()
                            )), 2
                        ));
                    }
                    case SRDSIN -> {
                        if ((systemSensorsValues.size() < 2 || systemSensorsValues.stream().anyMatch(Objects::isNull))) yield null;
                        yield (Math.pow(
                            (systemSensorsValues.get(1) * Math.sin(
                                    Math.toRadians(systemSensorsValues.get(2)) + ((DoubleConstant) constants.getFirst()).getValue()
                            )), 2
                        ));
                    }
                    default -> null;
                };
            } else if (constants.getFirst() instanceof TableConstant){
                Map<Integer, Double> table = ((TableConstant) constants.getFirst()).getValue();
                if (sensorSystemType.equals(SensorSystemType.PRODUCT)) {
                    if (systemSensorsValues.size() < 2 || systemSensorsValues.stream().anyMatch(Objects::isNull)) return null;
                    System.out.println(systemSensorsValues.toString());
                    return systemSensorsValues.getFirst() * table.get(systemSensorsValues.get(1).intValue());
                }
            }
        }
        return null;
    }

    private SystemStatus getGroupStatus(Double value, Double warningValue) {
        if (value >= 1.0) {
            return SystemStatus.ALERT;
        } else if (warningValue <= value && value < 1.0) {
            return SystemStatus.WARNING;
        } else {
            return SystemStatus.NORMAL;
        }
    }

    private SystemStatus getSafetyStatus(Double value) {
        if (value >= 1.0) {
            return SystemStatus.ALERT;
        } else if (0.8 <= value && value < 1.0) {
            return SystemStatus.WARNING;
        } else {
            return SystemStatus.NORMAL;
        }
    }

    public void onDpsSchedule(DpsScheduleEvent event) {
        try {
            getLogger().log(Level.INFO, "onDpsSchedule called");
            if (!isProcessing()) {
                setProcessing(true);
                getEngine().publish(new DpsInstantsEvent());
                setProcessing(false);
            }
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Exception in DPS scheduled thread", e);
        }
    }

    @Override
    public void onDssData(DssDataEvent event) {
        InstantData data = event.getData();
        process(data);
    }

    @Override
    public void onDssInstants(DssInstantsEvent event) {
        List<Instant> instants = event.getData();
        for (Instant instant: instants) {
            getEngine().publish(new DpsDataEvent(instant));
        }
    }

    public void setProcessing(boolean inProcess) {
        this.inProcess = inProcess;
        getEngine().publish(new DpsProcessingEvent(inProcess));
    }

    public boolean isProcessing() {
        return inProcess;
    }
}
