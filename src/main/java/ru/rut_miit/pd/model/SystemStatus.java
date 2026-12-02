package ru.rut_miit.pd.model;

public enum SystemStatus {
    NORMAL("НОРМА"),
    WARNING("ВНИМАНИЕ"),
    ALERT("АВАРИЯ");

    private final String name;

    SystemStatus(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }
}
