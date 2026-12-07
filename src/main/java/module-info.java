module module_name {
    requires com.fasterxml.jackson.core;
    requires com.fasterxml.jackson.databind;
    requires java.desktop;
    requires java.logging;
    requires java.prefs;
    requires javafx.base;
    requires javafx.controls;
    requires javafx.graphics;

    exports ru.rut_miit.pd;
    opens ru.rut_miit.pd to javafx.fxml;
}