package ru.rut_miit.pd.model.constant;

import java.util.Map;

public class TableConstant extends Constant<Map<Integer, Double>>{
    public TableConstant(int id, String label, Map<Integer, Double> value, String unit) {
        super(id, label, value, unit);
    }
}
