package com.example.petregistry.controller;

import com.example.petregistry.model.Reservation;
import com.example.petregistry.model.Service;
import com.example.petregistry.service.BusinessRuleException;
import com.example.petregistry.service.ReservationService;
import com.example.petregistry.util.Dialogs;
import com.example.petregistry.util.Formats;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * "Rezervacijų istorija": every reservation of one service, in every status, newest first (requirement 7).
 * Read only. Built in code, like ChatDialog. A manager can open it only for a service of his own company.
 */
final class ServiceHistoryDialog {

    private ServiceHistoryDialog() {
    }

    static void show(Window owner, Service service) {
        List<Reservation> reservations;
        try {
            reservations = new ReservationService().findByService(service);
        } catch (BusinessRuleException e) {
            Dialogs.error(owner, "Negalima", e.getMessage());
            return;
        }

        TableView<Reservation> table = new TableView<>();
        table.setPlaceholder(new Label("Šios paslaugos dar niekas nerezervavo"));
        table.setPrefSize(760, 360);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.getColumns().add(column("Pradžia", r -> Formats.dateTime(r.getStart())));
        table.getColumns().add(column("Šeimininkas", Reservation::getOwner));
        table.getColumns().add(column("Gyvūnas", Reservation::getPet));
        table.getColumns().add(column("Prižiūrėtojas", Reservation::getCaretaker));
        table.getColumns().add(column("Kaina (€)", Reservation::getPrice));
        table.getColumns().add(column("Būsena", Reservation::getStatus));
        table.getItems().setAll(reservations);

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Rezervacijų istorija: " + service.getTitle());
        dialog.setHeaderText(null);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        VBox box = new VBox(8, new Label("Iš viso rezervacijų: " + reservations.size()), table);
        box.setPadding(new Insets(8));
        dialog.getDialogPane().setContent(box);
        dialog.showAndWait();
    }

    /** One text column. Objects.toString turns null (e.g. no caretaker) into "". */
    private static TableColumn<Reservation, String> column(String title, Function<Reservation, ?> value) {
        TableColumn<Reservation, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new SimpleStringProperty(Objects.toString(value.apply(cell.getValue()), "")));
        return column;
    }
}
