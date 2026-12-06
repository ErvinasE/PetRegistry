package com.example.petregistry.controller;

import com.example.petregistry.model.User;
import com.example.petregistry.service.AuthService;
import com.example.petregistry.service.BusinessRuleException;
import com.example.petregistry.util.Dialogs;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.stage.Window;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * The login window (requirements 2 and 3). Built in code, like ConnectDialog.
 * A wrong password keeps the window open. "Duomenų bazė…" lets the user choose where the users are read from
 * (memory or MySQL) BEFORE logging in, because the users live in that storage.
 */
final class LoginDialog {

    private LoginDialog() {
    }

    /**
     * @param chooseStorage runs when the user presses "Duomenų bazė…" (it opens the connect dialog)
     * @param storageText   the text that says where the data is now (it is read again after chooseStorage)
     * @return the logged-in user, or empty if the user pressed "Atšaukti"
     */
    static Optional<User> show(Window owner, AuthService auth, Runnable chooseStorage, Supplier<String> storageText) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Pet Registry: prisijungimas");
        dialog.setHeaderText("Prisijunkite (administratorius arba įmonės vadybininkas)");

        TextField usernameField = new TextField();
        usernameField.setId("usernameField");
        usernameField.setPromptText("pvz. admin arba rasa");
        PasswordField passwordField = new PasswordField();
        passwordField.setId("passwordField");
        Label storageLabel = new Label(storageText.get());
        Label errorLabel = new Label();
        errorLabel.setId("errorLabel");
        errorLabel.setStyle("-fx-text-fill: #b00020;");

        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.setPadding(new Insets(10));
        grid.addRow(0, new Label("Vartotojas:"), usernameField);
        grid.addRow(1, new Label("Slaptažodis:"), passwordField);
        grid.addRow(2, new Label("Duomenys:"), storageLabel);
        grid.add(errorLabel, 0, 3, 2, 1);
        dialog.getDialogPane().setContent(grid);

        ButtonType login = new ButtonType("Prisijungti", ButtonBar.ButtonData.OK_DONE);
        ButtonType storage = new ButtonType("Duomenų bazė…", ButtonBar.ButtonData.LEFT);
        ButtonType cancel = new ButtonType("Atšaukti", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().setAll(login, storage, cancel);

        User[] result = new User[1];
        // Event filters: consume() keeps the window open (a wrong password, or the storage button).
        Node loginButton = dialog.getDialogPane().lookupButton(login);
        loginButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                result[0] = auth.login(usernameField.getText(), passwordField.getText());
            } catch (BusinessRuleException e) {
                errorLabel.setText(e.getMessage());
                passwordField.clear();
                event.consume();
            }
        });
        Node storageButton = dialog.getDialogPane().lookupButton(storage);
        storageButton.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();
            chooseStorage.run();
            storageLabel.setText(storageText.get());
        });

        dialog.showAndWait();
        return Optional.ofNullable(result[0]);
    }
}
