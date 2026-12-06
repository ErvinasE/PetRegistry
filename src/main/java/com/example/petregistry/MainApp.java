package com.example.petregistry;

import com.example.petregistry.controller.MainController;
import com.example.petregistry.db.JpaManager;
import com.example.petregistry.repo.Repositories;
import com.example.petregistry.controller.ConnectDialog;
import com.example.petregistry.util.Dialogs;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

public class MainApp extends Application {

    @Override
    public void start(Stage stage) throws IOException {
        // All data lives in MySQL: the program does not start without a connection.
        // The tabs read data when they are loaded, so the connection must exist BEFORE main.fxml is loaded.
        if (!connectToDatabase()) {
            Platform.exit();
            return;
        }

        // Safety net: an uncaught error becomes an error alert instead of a stack trace.
        Thread.currentThread().setUncaughtExceptionHandler((thread, error) ->
                Dialogs.error(stage, "Netikėta klaida", messageOf(error)));

        FXMLLoader loader = new FXMLLoader(MainApp.class.getResource("view/main.fxml"));
        Scene scene = new Scene(loader.load());
        MainController controller = loader.getController();

        // The window's X asks the same question as Failas → Išeiti.
        stage.setOnCloseRequest(event -> {
            if (!controller.confirmExit()) {
                event.consume();
            }
        });

        // Nobody sees the main window before logging in (requirement 2).
        if (!controller.login()) {
            Platform.exit();
            return;
        }
        stage.setTitle("Pet Registry");
        stage.setScene(scene);
        stage.show();
    }

    /** Asks for the database address until the connection works. @return false if the user gave up */
    private static boolean connectToDatabase() {
        while (true) {
            if (ConnectDialog.show(null).isEmpty()) {
                return false;
            }
            try {
                Repositories.useDatabase();
                return true;
            } catch (RuntimeException e) {
                Dialogs.error(null, "Duomenų bazės klaida", messageOf(e));
            }
        }
    }

    /** JavaFX calls this once when the app closes (Išeiti, the window's X). Never leave a connection open. */
    @Override
    public void stop() {
        JpaManager.disconnect();
    }

    /** The most useful text of an error: the first readable message in the cause chain wins, else the deepest. */
    private static String messageOf(Throwable error) {
        String message = null;
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t.getClass().getName().startsWith("com.example.petregistry") && t.getMessage() != null) {
                return t.getMessage();
            }
            if (t.getMessage() != null) {
                message = t.getMessage();
            }
        }
        return message != null ? message : error.getClass().getSimpleName();
    }
}
