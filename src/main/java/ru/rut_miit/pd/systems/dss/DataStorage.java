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
        Sensor d01 = new Sensor(1, "Тензометр (левая ферма)", SensorFunctionType.StrainGauge);
        Sensor d02 = new Sensor(2, "Тензометр (правая ферма)", SensorFunctionType.StrainGauge);
        Sensor d03 = new Sensor(3, "Прогибометр (левая ферма)", SensorFunctionType.DeflectionGauge);
        Sensor d04 = new Sensor(4, "Прогибометр (правая ферма)", SensorFunctionType.DeflectionGauge);
        Sensor d05 = new Sensor(5, "Термометр", SensorFunctionType.Thermometer);
        Sensor d06 = new Sensor(6, "LVDT-датчик", SensorFunctionType.LvdtSensor);
        Sensor d07 = new Sensor(7, "ГНСС-ровер (dN)", SensorFunctionType.GnssSensorN);
        Sensor d08 = new Sensor(8, "ГНСС-ровер (dE)", SensorFunctionType.GnssSensorE);
        Sensor d09 = new Sensor(9, "ГНСС-ровер (dU)", SensorFunctionType.GnssSensorU);
        Sensor d10 = new Sensor(10, "Анемометр (скорость ветра)", SensorFunctionType.AnemometerSpeed);
        Sensor d11 = new Sensor(11, "Анемометр (направление ветра)", SensorFunctionType.AnemometerDirection);
        Sensor d12 = new Sensor(12, "Снегомер", SensorFunctionType.Weaverboard);
        sensors.addAll(new ArrayList<>(List.of(d01, d02, d03, d04, d05, d06, d07, d08, d09, d10, d11, d12)));


        Constant<?> c1 = getC1();

        Constant<?> c2 = getC2();

        Constant<?> c3 = getC3();

        Constant<?> c4 = getC4();

        Constant<?> c5 = new DoubleConstant(5, "Азимутальный угол направления моста", 30.0, "°");

        constants.addAll(new ArrayList<>(List.of(c1, c2, c3, c4, c5)));

        SensorSystem s01 = new SensorSystem(1, "Отклонение по смещению (левая ферма)", SensorSystemType.VALUE, new ArrayList<>(List.of(d01)), new ArrayList<>(List.of()), 580.0);
        SensorSystem s02 = new SensorSystem(2, "Отклонение по смещению (правая ферма)", SensorSystemType.VALUE, new ArrayList<>(List.of(d02)), new ArrayList<>(List.of()), 580.0);
        SensorSystem s03 = new SensorSystem(3, "Отклонение по прогибу (левая ферма)", SensorSystemType.PRODUCT, new ArrayList<>(List.of(d03, d05)), new ArrayList<>(List.of(c1)), 196.0);
        SensorSystem s04 = new SensorSystem(4, "Отклонение по прогибу (правая ферма)", SensorSystemType.PRODUCT, new ArrayList<>(List.of(d04, d05)), new ArrayList<>(List.of(c1)), 196.0);
        SensorSystem s05 = new SensorSystem(5, "Ход деформационных швов", SensorSystemType.PRODUCT, new ArrayList<>(List.of(d06, d05)), new ArrayList<>(List.of(c2)), 185.1);
        SensorSystem s06 = new SensorSystem(6, "Смещение опоры (dN)", SensorSystemType.PRODUCT, new ArrayList<>(List.of(d07, d05)), new ArrayList<>(List.of(c3)), 92.6);
        SensorSystem s07 = new SensorSystem(7, "Смещение опоры (dE)", SensorSystemType.VALUE, new ArrayList<>(List.of(d08)), new ArrayList<>(List.of()), 30.0);
        SensorSystem s08 = new SensorSystem(8, "Смещение опоры (dU)", SensorSystemType.PRODUCT, new ArrayList<>(List.of(d09, d05)), new ArrayList<>(List.of(c4)), 105.5);
        SensorSystem s09 = new SensorSystem(9, "Ветровая нагрузка", SensorSystemType.SRDCOS, new ArrayList<>(List.of(d10, d11)), new ArrayList<>(List.of(c5)), 6250.0);
        SensorSystem s10 = new SensorSystem(10, "Снеговая нагрузка", SensorSystemType.VALUE, new ArrayList<>(List.of(d12)), new ArrayList<>(List.of()), 3000.0);
        sensorSystems.addAll(new ArrayList<>(List.of(s01, s02, s03, s04, s05, s06, s07, s08, s09, s10)));

        SensorGroup g01 = new SensorGroup(
                1, "Напряжённо-деформированное состояние пролётного строения",
                new ArrayList<>(List.of(s01, s02)),
                Map.of(
                        SystemStatus.NORMAL, "Действия не требуются",
                        SystemStatus.WARNING, "Сообщить мостовому мастеру и начальнику участка о необходимости внеочередного осмотра несущих элементов, передать заявку в мостоиспытательную станцию на оценку запаса прочности.",
                        SystemStatus.ALERT, "Немедленно сообщить начальнику дистанции и передать диспетчеру требование остановить движение по мосту до обследования мостоиспытательной станцией."
                ),
                0.80
        );

        SensorGroup g02 = new SensorGroup(
                2, "Состояние по вертикальным перемещениям (прогибу)",
                new ArrayList<>(List.of(s03, s04)),
                Map.of(
                        SystemStatus.NORMAL, "Действия не требуются",
                        SystemStatus.WARNING, "Сообщить начальнику участка или мастеру о необходимости направить на мост мостовую бригаду дистанции инженерных сооружений для оценки состояния.",
                        SystemStatus.ALERT, "Немедленно сообщить начальнику дистанции и передать диспетчеру требование остановить движение по мосту до оценки состояния."
                ),
                0.85
        );

        SensorGroup g03 = new SensorGroup(
                3, "Состояние деформационных швов",
                new ArrayList<>(List.of(s05)),
                Map.of(
                        SystemStatus.NORMAL, "Действия не требуются",
                        SystemStatus.WARNING, "Сообщить обходчику или мастеру о необходимости осмотра шва (зазор, повреждения, удары при проходе поезда).",
                        SystemStatus.ALERT, "Запросить у диспетчера снижение скорости на мосту и вызвать бригаду на срочный ремонт; при угрозе безопасности по оценке мастера передать диспетчеру требование закрыть движение."
                ),
                0.80
        );

        SensorGroup g04 = new SensorGroup(
                4, "Продольное состояние опор",
                new ArrayList<>(List.of(s06)),
                Map.of(
                        SystemStatus.NORMAL, "Действия не требуются",
                        SystemStatus.WARNING, "Сообщить мастеру или бригаде о необходимости проверки наклона, осадки и подмыва опор.",
                        SystemStatus.ALERT, "Немедленно сообщить начальнику дистанции и службе пути и передать диспетчеру требование остановить движение по мосту; возобновить только по заключению мостоиспытательной станции."
                ),
                0.70
        );

        SensorGroup g05 = new SensorGroup(
                5, "Поперечное состояние опор",
                new ArrayList<>(List.of(s07)),
                Map.of(
                        SystemStatus.NORMAL, "Действия не требуются",
                        SystemStatus.WARNING, "Сообщить мастеру или бригаде о необходимости проверки наклона, осадки и подмыва опор.",
                        SystemStatus.ALERT, "Немедленно сообщить начальнику дистанции и службе пути и передать диспетчеру требование остановить движение по мосту; возобновить только по заключению мостоиспытательной станции."
                ),
                0.70
        );

        SensorGroup g06 = new SensorGroup(
                6, "Нормальное состояние опор",
                new ArrayList<>(List.of(s08)),
                Map.of(
                        SystemStatus.NORMAL, "Действия не требуются",
                        SystemStatus.WARNING, "Сообщить мастеру или бригаде о необходимости проверки наклона, осадки и подмыва опор.",
                        SystemStatus.ALERT, "Немедленно сообщить начальнику дистанции и службе пути и передать диспетчеру требование остановить движение по мосту; возобновить только по заключению мостоиспытательной станции."
                ),
                0.70
        );

        SensorGroup g07 = new SensorGroup(
                7, "Ветровая нагрузка",
                new ArrayList<>(List.of(s09)),
                Map.of(
                        SystemStatus.NORMAL, "Действия не требуются",
                        SystemStatus.WARNING, "Предупредить мастера и диспетчера о сильном ветре, усилить наблюдение за колебаниями и прогибом.",
                        SystemStatus.ALERT, "Запросить у диспетчера снижение скорости или временное закрытие движения до ослабления ветра, затем сообщить о необходимости осмотра моста."
                ),
                0.10
        );

        SensorGroup g08 = new SensorGroup(
                8, "Снеговая нагрузка",
                new ArrayList<>(List.of(s10)),
                Map.of(
                        SystemStatus.NORMAL, "Действия не требуются",
                        SystemStatus.WARNING, "Предупредить мастера и дистанцию пути (ПЧ-13) и сообщить о необходимости очистки снега с моста.",
                        SystemStatus.ALERT, "Срочно вызвать бригаду на уборку снега и запросить у диспетчера ограничение скорости / массы составов до окончания уборки."
                ),
                0.10
        );
        sensorGroups.addAll(new ArrayList<>(List.of(g01, g02, g03, g04, g05, g06, g07, g08)));
    }

    private static Constant<?> getC4() {
        Map<Integer, Double> c4table = new HashMap<>();
        {
            c4table.put(-50, 1.0000);
            c4table.put(-49, 0.9991);
            c4table.put(-48, 0.9981);
            c4table.put(-47, 0.9972);
            c4table.put(-46, 0.9962);
            c4table.put(-45, 0.9953);
            c4table.put(-44, 0.9943);
            c4table.put(-43, 0.9934);
            c4table.put(-42, 0.9924);
            c4table.put(-41, 0.9915);
            c4table.put(-40, 0.9905);
            c4table.put(-39, 0.9896);
            c4table.put(-38, 0.9886);
            c4table.put(-37, 0.9877);
            c4table.put(-36, 0.9867);
            c4table.put(-35, 0.9858);
            c4table.put(-34, 0.9848);
            c4table.put(-33, 0.9839);
            c4table.put(-32, 0.9829);
            c4table.put(-31, 0.9820);
            c4table.put(-30, 0.9810);
            c4table.put(-29, 0.9801);
            c4table.put(-28, 0.9791);
            c4table.put(-27, 0.9782);
            c4table.put(-26, 0.9773);
            c4table.put(-25, 0.9763);
            c4table.put(-24, 0.9754);
            c4table.put(-23, 0.9744);
            c4table.put(-22, 0.9735);
            c4table.put(-21, 0.9725);
            c4table.put(-20, 0.9716);
            c4table.put(-19, 0.9706);
            c4table.put(-18, 0.9697);
            c4table.put(-17, 0.9687);
            c4table.put(-16, 0.9678);
            c4table.put(-15, 0.9668);
            c4table.put(-14, 0.9659);
            c4table.put(-13, 0.9649);
            c4table.put(-12, 0.9640);
            c4table.put(-11, 0.9630);
            c4table.put(-10, 0.9621);
            c4table.put(-9, 0.9611);
            c4table.put(-8, 0.9602);
            c4table.put(-7, 0.9592);
            c4table.put(-6, 0.9583);
            c4table.put(-5, 0.9573);
            c4table.put(-4, 0.9564);
            c4table.put(-3, 0.9555);
            c4table.put(-2, 0.9545);
            c4table.put(-1, 0.9536);
            c4table.put(0, 0.9526);
            c4table.put(1, 0.9517);
            c4table.put(2, 0.9507);
            c4table.put(3, 0.9498);
            c4table.put(4, 0.9488);
            c4table.put(5, 0.9479);
            c4table.put(6, 0.9488);
            c4table.put(7, 0.9498);
            c4table.put(8, 0.9507);
            c4table.put(9, 0.9517);
            c4table.put(10, 0.9526);
            c4table.put(11, 0.9536);
            c4table.put(12, 0.9545);
            c4table.put(13, 0.9555);
            c4table.put(14, 0.9564);
            c4table.put(15, 0.9573);
            c4table.put(16, 0.9583);
            c4table.put(17, 0.9592);
            c4table.put(18, 0.9602);
            c4table.put(19, 0.9611);
            c4table.put(20, 0.9621);
            c4table.put(21, 0.9630);
            c4table.put(22, 0.9640);
            c4table.put(23, 0.9649);
            c4table.put(24, 0.9659);
            c4table.put(25, 0.9668);
            c4table.put(26, 0.9678);
            c4table.put(27, 0.9687);
            c4table.put(28, 0.9697);
            c4table.put(29, 0.9706);
            c4table.put(30, 0.9716);
            c4table.put(31, 0.9725);
            c4table.put(32, 0.9735);
            c4table.put(33, 0.9744);
            c4table.put(34, 0.9754);
            c4table.put(35, 0.9763);
            c4table.put(36, 0.9773);
            c4table.put(37, 0.9782);
            c4table.put(38, 0.9791);
            c4table.put(39, 0.9801);
            c4table.put(40, 0.9810);
            c4table.put(41, 0.9820);
            c4table.put(42, 0.9829);
            c4table.put(43, 0.9839);
            c4table.put(44, 0.9848);
            c4table.put(45, 0.9858);
            c4table.put(46, 0.9867);
            c4table.put(47, 0.9877);
            c4table.put(48, 0.9886);
            c4table.put(49, 0.9896);
            c4table.put(50, 0.9905);
        }
        return new TableConstant(4, "Коэффициент смещения dU", c4table, "мм⁻¹");
    }

    private static Constant<?> getC3() {
        Map<Integer, Double> c3table = new HashMap<>();
        {
            c3table.put(-50, 1.0000);
            c3table.put(-49, 0.9848);
            c3table.put(-48, 0.9695);
            c3table.put(-47, 0.9543);
            c3table.put(-46, 0.9391);
            c3table.put(-45, 0.9238);
            c3table.put(-44, 0.9086);
            c3table.put(-43, 0.8933);
            c3table.put(-42, 0.8781);
            c3table.put(-41, 0.8629);
            c3table.put(-40, 0.8476);
            c3table.put(-39, 0.8324);
            c3table.put(-38, 0.8172);
            c3table.put(-37, 0.8019);
            c3table.put(-36, 0.7867);
            c3table.put(-35, 0.7714);
            c3table.put(-34, 0.7562);
            c3table.put(-33, 0.7410);
            c3table.put(-32, 0.7257);
            c3table.put(-31, 0.7105);
            c3table.put(-30, 0.6953);
            c3table.put(-29, 0.6800);
            c3table.put(-28, 0.6648);
            c3table.put(-27, 0.6495);
            c3table.put(-26, 0.6343);
            c3table.put(-25, 0.6191);
            c3table.put(-24, 0.6038);
            c3table.put(-23, 0.5886);
            c3table.put(-22, 0.5734);
            c3table.put(-21, 0.5581);
            c3table.put(-20, 0.5429);
            c3table.put(-19, 0.5276);
            c3table.put(-18, 0.5124);
            c3table.put(-17, 0.4972);
            c3table.put(-16, 0.4819);
            c3table.put(-15, 0.4667);
            c3table.put(-14, 0.4515);
            c3table.put(-13, 0.4362);
            c3table.put(-12, 0.4210);
            c3table.put(-11, 0.4058);
            c3table.put(-10, 0.3905);
            c3table.put(-9, 0.3753);
            c3table.put(-8, 0.3600);
            c3table.put(-7, 0.3448);
            c3table.put(-6, 0.3296);
            c3table.put(-5, 0.3143);
            c3table.put(-4, 0.2991);
            c3table.put(-3, 0.2839);
            c3table.put(-2, 0.2686);
            c3table.put(-1, 0.2534);
            c3table.put(0, 0.2381);
            c3table.put(1, 0.2229);
            c3table.put(2, 0.2077);
            c3table.put(3, 0.1924);
            c3table.put(4, 0.1772);
            c3table.put(5, 0.1620);
            c3table.put(6, 0.1772);
            c3table.put(7, 0.1924);
            c3table.put(8, 0.2077);
            c3table.put(9, 0.2229);
            c3table.put(10, 0.2381);
            c3table.put(11, 0.2534);
            c3table.put(12, 0.2686);
            c3table.put(13, 0.2839);
            c3table.put(14, 0.2991);
            c3table.put(15, 0.3143);
            c3table.put(16, 0.3296);
            c3table.put(17, 0.3448);
            c3table.put(18, 0.3600);
            c3table.put(19, 0.3753);
            c3table.put(20, 0.3905);
            c3table.put(21, 0.4058);
            c3table.put(22, 0.4210);
            c3table.put(23, 0.4362);
            c3table.put(24, 0.4515);
            c3table.put(25, 0.4667);
            c3table.put(26, 0.4819);
            c3table.put(27, 0.4972);
            c3table.put(28, 0.5124);
            c3table.put(29, 0.5276);
            c3table.put(30, 0.5429);
            c3table.put(31, 0.5581);
            c3table.put(32, 0.5734);
            c3table.put(33, 0.5886);
            c3table.put(34, 0.6038);
            c3table.put(35, 0.6191);
            c3table.put(36, 0.6343);
            c3table.put(37, 0.6495);
            c3table.put(38, 0.6648);
            c3table.put(39, 0.6800);
            c3table.put(40, 0.6953);
            c3table.put(41, 0.7105);
            c3table.put(42, 0.7257);
            c3table.put(43, 0.7410);
            c3table.put(44, 0.7562);
            c3table.put(45, 0.7714);
            c3table.put(46, 0.7867);
            c3table.put(47, 0.8019);
            c3table.put(48, 0.8172);
            c3table.put(49, 0.8324);
            c3table.put(50, 0.8476);
        }
        return new TableConstant(3, "Коэффициент смещения dN", c3table, "мм⁻¹");
    }

    private static Constant<?> getC2() {
        Map<Integer, Double> c2table = new HashMap<>();
        {
            c2table.put(-50, 1.0000);
            c2table.put(-49, 0.9924);
            c2table.put(-48, 0.9848);
            c2table.put(-47, 0.9771);
            c2table.put(-46, 0.9695);
            c2table.put(-45, 0.9619);
            c2table.put(-44, 0.9543);
            c2table.put(-43, 0.9466);
            c2table.put(-42, 0.9390);
            c2table.put(-41, 0.9314);
            c2table.put(-40, 0.9238);
            c2table.put(-39, 0.9161);
            c2table.put(-38, 0.9085);
            c2table.put(-37, 0.9009);
            c2table.put(-36, 0.8933);
            c2table.put(-35, 0.8857);
            c2table.put(-34, 0.8780);
            c2table.put(-33, 0.8704);
            c2table.put(-32, 0.8628);
            c2table.put(-31, 0.8552);
            c2table.put(-30, 0.8475);
            c2table.put(-29, 0.8399);
            c2table.put(-28, 0.8323);
            c2table.put(-27, 0.8247);
            c2table.put(-26, 0.8170);
            c2table.put(-25, 0.8094);
            c2table.put(-24, 0.8018);
            c2table.put(-23, 0.7942);
            c2table.put(-22, 0.7866);
            c2table.put(-21, 0.7789);
            c2table.put(-20, 0.7713);
            c2table.put(-19, 0.7637);
            c2table.put(-18, 0.7561);
            c2table.put(-17, 0.7484);
            c2table.put(-16, 0.7408);
            c2table.put(-15, 0.7332);
            c2table.put(-14, 0.7256);
            c2table.put(-13, 0.7179);
            c2table.put(-12, 0.7103);
            c2table.put(-11, 0.7027);
            c2table.put(-10, 0.6951);
            c2table.put(-9, 0.6875);
            c2table.put(-8, 0.6798);
            c2table.put(-7, 0.6722);
            c2table.put(-6, 0.6646);
            c2table.put(-5, 0.6570);
            c2table.put(-4, 0.6493);
            c2table.put(-3, 0.6417);
            c2table.put(-2, 0.6341);
            c2table.put(-1, 0.6265);
            c2table.put(0, 0.6188);
            c2table.put(1, 0.6112);
            c2table.put(2, 0.6036);
            c2table.put(3, 0.5960);
            c2table.put(4, 0.5883);
            c2table.put(5, 0.5807);
            c2table.put(6, 0.5731);
            c2table.put(7, 0.5655);
            c2table.put(8, 0.5579);
            c2table.put(9, 0.5502);
            c2table.put(10, 0.5426);
            c2table.put(11, 0.5350);
            c2table.put(12, 0.5274);
            c2table.put(13, 0.5197);
            c2table.put(14, 0.5121);
            c2table.put(15, 0.5045);
            c2table.put(16, 0.4969);
            c2table.put(17, 0.4892);
            c2table.put(18, 0.4816);
            c2table.put(19, 0.4740);
            c2table.put(20, 0.4664);
            c2table.put(21, 0.4588);
            c2table.put(22, 0.4511);
            c2table.put(23, 0.4435);
            c2table.put(24, 0.4359);
            c2table.put(25, 0.4283);
            c2table.put(26, 0.4206);
            c2table.put(27, 0.4130);
            c2table.put(28, 0.4054);
            c2table.put(29, 0.3978);
            c2table.put(30, 0.3901);
            c2table.put(31, 0.3825);
            c2table.put(32, 0.3749);
            c2table.put(33, 0.3673);
            c2table.put(34, 0.3597);
            c2table.put(35, 0.3520);
            c2table.put(36, 0.3444);
            c2table.put(37, 0.3368);
            c2table.put(38, 0.3292);
            c2table.put(39, 0.3215);
            c2table.put(40, 0.3139);
            c2table.put(41, 0.3063);
            c2table.put(42, 0.2987);
            c2table.put(43, 0.2910);
            c2table.put(44, 0.2834);
            c2table.put(45, 0.2758);
            c2table.put(46, 0.2682);
            c2table.put(47, 0.2606);
            c2table.put(48, 0.2529);
            c2table.put(49, 0.2453);
            c2table.put(50, 0.2377);
        }
        return new TableConstant(2, "Коэффициент ширины шва", c2table, "мм⁻¹");
    }

    private static Constant<?> getC1() {
        Map<Integer, Double> c1table = new HashMap<>();
        {
            c1table.put(-50, 0.9490);
            c1table.put(-49, 0.9495);
            c1table.put(-48, 0.9500);
            c1table.put(-47, 0.9505);
            c1table.put(-46, 0.9510);
            c1table.put(-45, 0.9515);
            c1table.put(-44, 0.9520);
            c1table.put(-43, 0.9526);
            c1table.put(-42, 0.9531);
            c1table.put(-41, 0.9536);
            c1table.put(-40, 0.9541);
            c1table.put(-39, 0.9546);
            c1table.put(-38, 0.9551);
            c1table.put(-37, 0.9556);
            c1table.put(-36, 0.9561);
            c1table.put(-35, 0.9566);
            c1table.put(-34, 0.9571);
            c1table.put(-33, 0.9577);
            c1table.put(-32, 0.9582);
            c1table.put(-31, 0.9587);
            c1table.put(-30, 0.9592);
            c1table.put(-29, 0.9597);
            c1table.put(-28, 0.9602);
            c1table.put(-27, 0.9607);
            c1table.put(-26, 0.9612);
            c1table.put(-25, 0.9617);
            c1table.put(-24, 0.9622);
            c1table.put(-23, 0.9628);
            c1table.put(-22, 0.9633);
            c1table.put(-21, 0.9638);
            c1table.put(-20, 0.9643);
            c1table.put(-19, 0.9648);
            c1table.put(-18, 0.9653);
            c1table.put(-17, 0.9658);
            c1table.put(-16, 0.9663);
            c1table.put(-15, 0.9668);
            c1table.put(-14, 0.9673);
            c1table.put(-13, 0.9679);
            c1table.put(-12, 0.9684);
            c1table.put(-11, 0.9689);
            c1table.put(-10, 0.9694);
            c1table.put(-9, 0.9699);
            c1table.put(-8, 0.9704);
            c1table.put(-7, 0.9709);
            c1table.put(-6, 0.9714);
            c1table.put(-5, 0.9719);
            c1table.put(-4, 0.9724);
            c1table.put(-3, 0.9730);
            c1table.put(-2, 0.9735);
            c1table.put(-1, 0.9740);
            c1table.put(0, 0.9745);
            c1table.put(1, 0.9750);
            c1table.put(2, 0.9755);
            c1table.put(3, 0.9760);
            c1table.put(4, 0.9765);
            c1table.put(5, 0.9770);
            c1table.put(6, 0.9776);
            c1table.put(7, 0.9781);
            c1table.put(8, 0.9786);
            c1table.put(9, 0.9791);
            c1table.put(10, 0.9796);
            c1table.put(11, 0.9801);
            c1table.put(12, 0.9806);
            c1table.put(13, 0.9811);
            c1table.put(14, 0.9816);
            c1table.put(15, 0.9821);
            c1table.put(16, 0.9827);
            c1table.put(17, 0.9832);
            c1table.put(18, 0.9837);
            c1table.put(19, 0.9842);
            c1table.put(20, 0.9847);
            c1table.put(21, 0.9852);
            c1table.put(22, 0.9857);
            c1table.put(23, 0.9862);
            c1table.put(24, 0.9867);
            c1table.put(25, 0.9872);
            c1table.put(26, 0.9878);
            c1table.put(27, 0.9883);
            c1table.put(28, 0.9888);
            c1table.put(29, 0.9893);
            c1table.put(30, 0.9898);
            c1table.put(31, 0.9903);
            c1table.put(32, 0.9908);
            c1table.put(33, 0.9913);
            c1table.put(34, 0.9918);
            c1table.put(35, 0.9923);
            c1table.put(36, 0.9929);
            c1table.put(37, 0.9934);
            c1table.put(38, 0.9939);
            c1table.put(39, 0.9944);
            c1table.put(40, 0.9949);
            c1table.put(41, 0.9954);
            c1table.put(42, 0.9959);
            c1table.put(43, 0.9964);
            c1table.put(44, 0.9969);
            c1table.put(45, 0.9974);
            c1table.put(46, 0.9980);
            c1table.put(47, 0.9985);
            c1table.put(48, 0.9990);
            c1table.put(49, 0.9995);
            c1table.put(50, 1.0000);
        }
        return new TableConstant(1, "Коэффициент прогиба", c1table, "мкд⁻¹");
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

        sensors.clear();
        sensorSystems.clear();
        sensorGroups.clear();
        constants.clear();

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
        Instant now = Instant.now();
        getEngine().publish(new DssUpdatedEvent(
                new FullSystemData(
                        new ArrayList<>(
                                sensorValues
                                        .stream()
                                        .filter(
                                                sensorValue ->
                                                        sensorValue.getTime().isBefore(now)
                                                                ||
                                                        sensorValue.getTime().equals(now)
                                        )
                                        .toList()
                        ),
                        new ArrayList<>(constants),
                        latestSafety,
                        new ArrayList<>(sensorSystemValues),
                        new ArrayList<>(sensorGroupValues),
                        latestTrend
                )
        ));
    }
}