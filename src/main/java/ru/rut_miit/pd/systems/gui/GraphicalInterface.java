package ru.rut_miit.pd.systems.gui;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import ru.rut_miit.pd.engine.Engine;
import ru.rut_miit.pd.engine.EngineSystem;
import ru.rut_miit.pd.systems.dps.event.DpsProcessingEvent;
import ru.rut_miit.pd.systems.dss.event.DssUpdatedEvent;

import java.util.logging.Level;

public class GraphicalInterface extends EngineSystem implements GraphicalUserInterface {
    private Stage stage;

    public GraphicalInterface(Engine engine) {
        super(engine);
        getEngine().subscribe(DpsProcessingEvent.class, this::onDpsProcessing);
    }

    public void attach(Stage stage) {
        this.stage = stage;
        render(buildMainScene());
    }

    public void render(Scene scene){
        stage.setScene(scene);
        stage.show();
    }

    public Scene buildMainScene() {
        Label label = new Label("Имитатор РУТ (МИИТ) / УВП-212");
        Button clicker = new Button("Клик");
        clicker.setOnAction(e -> getLogger().log(Level.INFO, "CLICK"));
        VBox root = new VBox(10, label, clicker);
        return new Scene(root, 800, 600);
    }

    public Scene buildThinkingScene() {
        Label label = new Label("Имитатор РУТ (МИИТ) / УВП-212 / ДУМАЕТ");
        Button clicker = new Button("Клик");
        clicker.setOnAction(e -> getLogger().log(Level.INFO, "CLICK"));
        VBox root = new VBox(10, label, clicker);
        return new Scene(root, 800, 600);
    }

    @Override
    public void onDpsProcessing(DpsProcessingEvent event) {
        Platform.runLater(() -> {
            Boolean isProcessing = event.getData();
            if (isProcessing) {
                render(buildThinkingScene());
            } else {
                render(buildMainScene());
            }
        });
    }

    @Override
    public void onDssUpdated(DssUpdatedEvent event) {
        //todo
    }
}
