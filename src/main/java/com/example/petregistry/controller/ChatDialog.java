package com.example.petregistry.controller;

import com.example.petregistry.model.Message;
import com.example.petregistry.model.Reservation;
import com.example.petregistry.model.User;
import com.example.petregistry.service.BusinessRuleException;
import com.example.petregistry.service.CurrentUser;
import com.example.petregistry.service.MessageService;
import com.example.petregistry.util.Dialogs;
import com.example.petregistry.util.Formats;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * "Žinutės": the chat of one reservation (requirement 10). A manager writes to the owner, the caretaker or everybody.
 * Opening the chat marks the messages for the user as read. An administrator only reads and deletes.
 * Messages that were unread are bold, yellow and start with "● NAUJA" until the dialog is closed.
 */
final class ChatDialog {

    private static final User EVERYBODY = null;

    private ChatDialog() {
    }

    static void show(Window owner, Reservation reservation) {
        MessageService service = new MessageService();
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Žinutės: " + reservation.getPet() + " / " + reservation.getService());
        dialog.setHeaderText(null);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        // ids of the messages that were new for the user when the dialog showed them (filled in reload)
        Set<Integer> highlighted = new HashSet<>();
        ListView<Message> list = new ListView<>();
        list.setPrefSize(560, 300);
        list.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(Message message, boolean empty) {
                super.updateItem(message, empty);
                if (empty || message == null) {
                    setText(null);
                    setStyle(null);
                    return;
                }
                boolean isNew = highlighted.contains(message.getId());
                // A cell object is reused for other rows, so the style is always set or cleared here.
                setStyle(isNew ? "-fx-font-weight: bold; -fx-background-color: #fff3c4;" : null);
                String to = message.getRecipient() == null ? "visiems" : String.valueOf(message.getRecipient());
                String state = message.getSender().equals(CurrentUser.get()) ? (message.getReadAt() != null ? " ✓ perskaityta" : "")
                        : "";
                setText((isNew ? "● NAUJA  " : "") + Formats.dateTime(message.getSentAt()) + "  " + message.getSender() + " → " + to
                        + (message.isEdited() ? " (redaguota)" : "") + state + "\n" + message.getBody());
            }
        });

        ComboBox<User> recipient = new ComboBox<>();
        recipient.setPrefWidth(180);
        TextField text = new TextField();
        text.setPromptText("Jūsų žinutė");
        HBox.setHgrow(text, Priority.ALWAYS);
        Button send = new Button("Siųsti");
        Button edit = new Button("Redaguoti");
        Button delete = new Button("Šalinti");

        // open() returns the messages before marking them read, so the new ones still have readAt == null here.
        // They stay in "highlighted" until the dialog closes, also after a reload.
        Runnable reload = () -> {
            List<Message> messages = service.open(reservation);
            for (Message message : messages) {
                if (MessageService.isUnreadFor(message, CurrentUser.get())) {
                    highlighted.add(message.getId());
                }
            }
            list.getItems().setAll(messages);
        };
        try {
            List<User> people = service.participants(reservation);
            recipient.getItems().add(EVERYBODY);
            recipient.getItems().addAll(people);
            recipient.getSelectionModel().select(0);
            recipient.setCellFactory(view -> personCell());
            recipient.setButtonCell(personCell());
            reload.run();
        } catch (BusinessRuleException e) {
            Dialogs.error(owner, "Negalima", e.getMessage());
            return;
        }

        boolean admin = CurrentUser.isAdmin();
        // An administrator reads and deletes only (the same rule as in the REST API).
        send.setDisable(admin);
        text.setDisable(admin);
        recipient.setDisable(admin);
        edit.setDisable(admin);

        send.setOnAction(event -> guarded(owner, () -> {
            service.send(reservation, recipient.getValue(), text.getText());
            text.clear();
            reload.run();
        }));
        text.setOnAction(send.getOnAction());
        edit.setOnAction(event -> guarded(owner, () -> {
            Message selected = selected(list);
            TextInputDialog input = new TextInputDialog(selected.getBody());
            input.initOwner(owner);
            input.setTitle("Redaguoti žinutę");
            input.setHeaderText(null);
            Optional<String> changed = input.showAndWait();
            if (changed.isPresent()) {
                service.edit(selected, changed.get());
                reload.run();
            }
        }));
        delete.setOnAction(event -> guarded(owner, () -> {
            Message selected = selected(list);
            if (Dialogs.confirm(owner, "Šalinti žinutę", "Ar tikrai pašalinti pasirinktą žinutę?")) {
                service.delete(selected);
                reload.run();
            }
        }));

        VBox box = new VBox(8, list,
                new HBox(8, new Label("Kam:"), recipient, text, send),
                new HBox(8, edit, delete));
        box.setPadding(new Insets(8));
        dialog.getDialogPane().setContent(box);
        dialog.showAndWait();
    }

    private static ListCell<User> personCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(User user, boolean empty) {
                super.updateItem(user, empty);
                setText(empty ? null : user == null ? "Visiems" : user + " (" + user.getRole() + ")");
            }
        };
    }

    private static Message selected(ListView<Message> list) {
        Message message = list.getSelectionModel().getSelectedItem();
        if (message == null) {
            throw new BusinessRuleException("Pirmiausia pasirinkite žinutę sąraše");
        }
        return message;
    }

    private static void guarded(Window owner, Runnable action) {
        try {
            action.run();
        } catch (BusinessRuleException e) {
            Dialogs.error(owner, "Negalima", e.getMessage());
        }
    }

}
