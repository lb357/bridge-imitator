package ru.rut_miit.pd;

import javafx.application.Application;
import javafx.stage.Stage;
import ru.rut_miit.pd.engine.Engine;

public class Main extends Application {
    private final Engine engine = new Engine();

    @Override
    public void start(Stage primaryStage) {
        engine.start(primaryStage);
    }

    @Override
    public void stop() {
        engine.stop();
    }

    public static void main(String[] args) {
        launch(args);
    }
}