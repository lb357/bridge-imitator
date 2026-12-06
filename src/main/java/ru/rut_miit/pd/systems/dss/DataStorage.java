package ru.rut_miit.pd.systems.dss;

import ru.rut_miit.pd.dto.*;
import ru.rut_miit.pd.dto.constant.ConstantSetter;
import ru.rut_miit.pd.dto.constant.DoubleConstantSetter;
import ru.rut_miit.pd.dto.constant.TableConstantSetter;
import ru.rut_miit.pd.engine.Engine;
import ru.rut_miit.pd.engine.EngineSystem;
import ru.rut_miit.pd.model.SafetyValue;
import ru.rut_miit.pd.model.SystemStatus;
import ru.rut_miit.pd.model.TrendValue;
import ru.rut_miit.pd.model.constant.Constant;
import ru.rut_miit.pd.model.constant.DoubleConstant;
import ru.rut_miit.pd.model.constant.TableConstant;
import ru.rut_miit.pd.model.sensor.Sensor;
import ru.rut_miit.pd.model.sensor.SensorFunctionType;
import ru.rut_miit.pd.model.sensor.SensorValue;
import ru.rut_miit.pd.model.sensor.group.SensorGroup;
import ru.rut_miit.pd.model.sensor.group.SensorGroupValue;
import ru.rut_miit.pd.model.sensor.system.SensorSystem;
import ru.rut_miit.pd.model.sensor.system.SensorSystemType;
import ru.rut_miit.pd.model.sensor.system.SensorSystemValue;
import ru.rut_miit.pd.systems.dis.event.DisConstantsEvent;
import ru.rut_miit.pd.systems.dis.event.DisSensorsEvent;
import ru.rut_miit.pd.systems.dps.event.DpsDataEvent;
import ru.rut_miit.pd.systems.dps.event.DpsInstantsEvent;
import ru.rut_miit.pd.systems.dps.event.DpsResultEvent;
import ru.rut_miit.pd.systems.dss.event.DssDataEvent;
import ru.rut_miit.pd.systems.dss.event.DssInitEvent;
import ru.rut_miit.pd.systems.dss.event.DssInstantsEvent;
import ru.rut_miit.pd.systems.dss.event.DssUpdatedEvent;
import ru.rut_miit.pd.systems.gui.event.GuiResetEvent;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

public class DataStorage extends EngineSystem implements DataStorageSystem {

    private final List<Sensor> sensors = new ArrayList<>();
    private final List<SensorValue> sensorValues = new ArrayList<>();
    private final List<SensorSystem> sensorSystems = new ArrayList<>();
    private final List<SensorGroup> sensorGroups = new ArrayList<>();
    private final List<Constant<?>> constants = new ArrayList<>();

    private final List<SensorSystemValue> sensorSystemValues = new ArrayList<>();
    private final List<SensorGroupValue> sensorGroupValues = new ArrayList<>();
    private final List<SafetyValue> safetyValues = new ArrayList<>();
    private final List<TrendValue> trendValues = new ArrayList<>();

    public DataStorage(Engine engine) {
        super(engine);
        getEngine().subscribe(DpsDataEvent.class, this::onDpsData);
        getEngine().subscribe(DpsInstantsEvent.class, this::onDpsInstants);
        getEngine().subscribe(DpsResultEvent.class, this::onDpsResult);
        getEngine().subscribe(DisConstantsEvent.class, this::onDisConstants);
        getEngine().subscribe(DisSensorsEvent.class, this::onDisSensors);
        getEngine().subscribe(GuiResetEvent.class, this::onGuiReset);
    }

    private void init() {
        sensors.clear();
        sensorSystems.clear();
        sensorGroups.clear();
        constants.clear();

        SensorFunctionType defaultFuncType = SensorFunctionType.values()[0];
        SensorSystemType defaultSysType = SensorSystemType.values()[0];
        SystemStatus defaultStatus = SystemStatus.values()[0];

        Sensor sensor1 = new Sensor(1, "Датчик 1", defaultFuncType);
        Sensor sensor2 = new Sensor(2, "Датчик 2", defaultFuncType);
        Sensor sensor3 = new Sensor(3, "Датчик 3", defaultFuncType);
        sensors.addAll(List.of(sensor1, sensor2, sensor3));

        Constant<?> const1 = new DoubleConstant(1, "Коэффициент K1", 1.0, "ед.");
        Constant<?> const2 = new TableConstant(2, "Табличная константа K2", new HashMap<>(Map.of(1, 0.5, 2, 1.0)), "ед.");
        constants.addAll(List.of(const1, const2));

        SensorSystem system1 = new SensorSystem(
                1,
                "Система 1",
                defaultSysType,
                new ArrayList<>(List.of(sensor1, sensor2)),
                new ArrayList<>(List.of(const1)),
                100.0
        );
        SensorSystem system2 = new SensorSystem(
                2,
                "Система 2",
                defaultSysType,
                new ArrayList<>(List.of(sensor3)),
                new ArrayList<>(List.of(const2)),
                50.0
        );
        sensorSystems.addAll(List.of(system1, system2));
        
        SensorGroup group1 = new SensorGroup(
                1,
                "Группа 1",
                new ArrayList<>(List.of(system1, system2)),
                Map.of(defaultStatus, "Штатный режим работы"),
                80.0
        );
        sensorGroups.add(group1);
    }


    @Override
    public void onDpsData(DpsDataEvent event) {
        Instant requiredTime = event.getData();

        List<SensorValue> requiredSensorValues = sensors.stream()
                .map(sensor -> sensorValues.stream()
                        .filter(sv -> sv.getSensor().equals(sensor))
                        .filter(sv -> !sv.getTime().isAfter(requiredTime))
                        .max(Comparator.comparing(SensorValue::getTime))
                        .orElse(null)
                )
                .filter(Objects::nonNull)
                .toList();

        List<SensorGroup> requiredSensorGroups = requiredSensorValues.stream()
                .map(sv -> getSensorGroupBySensor(sv.getSensor()))
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        getEngine().publish(
                new DssDataEvent(
                        new InstantData(
                                requiredTime,
                                requiredSensorValues,
                                requiredSensorGroups
                        )
                )
        );
    }

    private SensorGroup getSensorGroupBySensor(Sensor sensor) {
        for (SensorGroup sensorGroup : sensorGroups) {
            if (sensorGroup.getSensorSystems().stream().anyMatch(
                    s -> s.getSensors().contains(sensor)
            )) {
                return sensorGroup;
            }
        }
        return null;
    }

    @Override
    public void onDpsInstants(DpsInstantsEvent event) {
        Instant now = getEngine().getTime();
        long delayMillis = getEngine().getExecutionDelay();

        List<Instant> candidateInstants = sensorValues.stream()
                .filter(sv -> !sv.isProcessed())
                .map(SensorValue::getTime)
                .filter(time -> !time.isAfter(now))
                .distinct()
                .sorted()
                .toList();

        List<Instant> resultInstants = new ArrayList<>();
        Instant last = null;

        for (Instant current : candidateInstants) {
            if (last == null || Duration.between(last, current).toMillis() >= delayMillis) {
                resultInstants.add(current);
                last = current;
            }
        }

        getEngine().publish(new DssInstantsEvent(resultInstants));
    }

    @Override
    public void onDpsResult(DpsResultEvent event) {
        ProcessResult result = event.getData();
        if (result == null) return;

        Instant processedTime = result.time();

        for (int i = 0; i < sensorValues.size(); i++) {
            SensorValue sv = sensorValues.get(i);
            if (!sv.isProcessed() && !sv.getTime().isAfter(processedTime)) {
                sensorValues.set(i, new SensorValue(
                        sv.getTime(),
                        sv.getSensor(),
                        sv.getValue(),
                        true
                ));
            }
        }

        if (result.safetyValue() != null) {
            safetyValues.add(result.safetyValue());
        }
        if (result.sensorSystemValues() != null) {
            sensorSystemValues.addAll(result.sensorSystemValues());
        }
        if (result.sensorGroupValues() != null) {
            sensorGroupValues.addAll(result.sensorGroupValues());
        }
        if (result.trendValue() != null) {
            trendValues.add(result.trendValue());
        }

        publishFullSystemData();
    }

    @Override
    public void onDisConstants(DisConstantsEvent event) {
        List<ConstantSetter<?>> setters = event.getData();
        if (setters == null) return;

        for (ConstantSetter<?> setter : setters) {
            updateConstantValue(setter);
        }

        publishFullSystemData();
    }

    @Override
    public void onDisSensors(DisSensorsEvent event) {
        List<SensorSetter> setters = event.getData();
        if (setters == null) return;

        for (SensorSetter setter : setters) {
            Sensor sensor = findSensorById(setter.id());
            if (sensor != null) {
                sensorValues.add(new SensorValue(
                        setter.time(),
                        sensor,
                        setter.value(),
                        false
                ));
            }
        }

        publishFullSystemData();
    }

    @Override
    public void onGuiReset(GuiResetEvent event) {
        sensorValues.clear();
        sensorSystemValues.clear();
        sensorGroupValues.clear();
        safetyValues.clear();
        trendValues.clear();
        init();

        getEngine().publish(new DssInitEvent(new InitData(
                sensors,
                sensorSystems,
                sensorGroups,
                constants
        )));
        publishFullSystemData();
    }

    private Sensor findSensorById(int id) {
        return sensors.stream()
                .filter(s -> s.getId() == id)
                .findFirst()
                .orElse(null);
    }

    private void updateConstantValue(ConstantSetter<?> setter) {
        for (int i = 0; i < constants.size(); i++) {
            Constant<?> oldConst = constants.get(i);
            if (oldConst.getId() == setter.getId()) {
                Constant<?> updated = createUpdatedConstant(oldConst, setter);
                constants.set(i, updated);
            }
        }

        for (SensorSystem system : sensorSystems) {
            List<Constant<?>> sysConstants = system.getConstants();
            if (sysConstants != null) {
                for (int i = 0; i < sysConstants.size(); i++) {
                    Constant<?> oldConst = sysConstants.get(i);
                    if (oldConst.getId() == setter.getId()) {
                        sysConstants.set(i, createUpdatedConstant(oldConst, setter));
                    }
                }
            }
        }
    }

    private Constant<?> createUpdatedConstant(Constant<?> oldConst, ConstantSetter<?> setter) {
        if (setter instanceof DoubleConstantSetter doubleSetter) {
            return new DoubleConstant(
                    oldConst.getId(),
                    oldConst.getLabel(),
                    doubleSetter.getValue(),
                    oldConst.getUnit()
            );
        } else if (setter instanceof TableConstantSetter tableSetter) {
            return new TableConstant(
                    oldConst.getId(),
                    oldConst.getLabel(),
                    tableSetter.getValue(),
                    oldConst.getUnit()
            );
        }
        return oldConst;
    }

    private void publishFullSystemData() {
        SafetyValue latestSafety = safetyValues.isEmpty() ? null : safetyValues.getLast();
        TrendValue latestTrend = trendValues.isEmpty() ? null : trendValues.getLast();
        getEngine().publish(new DssUpdatedEvent(
                new FullSystemData(
                        new ArrayList<>(sensorValues),
                        new ArrayList<>(constants),
                        latestSafety,
                        new ArrayList<>(sensorSystemValues),
                        new ArrayList<>(sensorGroupValues),
                        latestTrend
                )
        ));
    }
}