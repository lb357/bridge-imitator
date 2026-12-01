package ru.rut_miit.pd.systems.dps;

import ru.rut_miit.pd.Config;

public class DpsConfig extends Config {
    //todo
    private Integer x;

    public DpsConfig() {
        super();
    }

    @Override
    protected void load() {
        // todo
        x = getInteger("x");
    }

    public Integer getX() {
        return x;
    }

    // todo
}
