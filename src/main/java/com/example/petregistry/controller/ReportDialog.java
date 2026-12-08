package com.example.petregistry.controller;

import com.example.petregistry.model.Incident;
import com.example.petregistry.model.Reservation;
import com.example.petregistry.model.ReservationPhoto;
import com.example.petregistry.service.BusinessRuleException;
import com.example.petregistry.service.CurrentUser;
import com.example.petregistry.service.ReportService;
import com.example.petregistry.service.ValidationException;
import com.example.petregistry.util.Dialogs;
import com.example.petregistry.util.Formats;
import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.stage.Window;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * "Ataskaita": what the caretaker wrote about the visit (requirement 11). Read only for a manager;
 * the administrator can also correct the text and delete an incident (requirement 5).
 * The caretaker fills it in on the phone: real start and end, what was done, was the pet fed, the walk distance,
 * the photos and the problems. The photo files are on the REST server; here we show their names.
 */
final class ReportDialog {

    private static final ButtonType EDIT = new ButtonType("Taisyti ataskaitą", ButtonBar.ButtonData.LEFT);
    private static final ButtonType DELETE_INCIDENT = new ButtonType("Šalinti incidentą", ButtonBar.ButtonData.LEFT);
    private static final String UNKNOWN = "—";
    private static final String YES = "taip";
    private static final String NO = "ne";

    private ReportDialog() {
    }

    static void show(Window owner, Reservation reservation) {
        ReportService service = new ReportService();
        List<ReservationPhoto> photos;
        List<Incident> incidents;
        try {
            photos = service.photos(reservation);
            incidents = service.incidents(reservation);
        } catch (BusinessRuleException e) {
            Dialogs.error(owner, "Negalima", e.getMessage());
            return;
        }

        StringBuilder text = new StringBuilder();
        text.append("Rezervacija: ").append(reservation.getPet()).append(" / ").append(reservation.getService()).append('\n');
        text.append("Planuota: ").append(Formats.dateTime(reservation.getStart())).append(" – ")
                .append(Formats.dateTime(reservation.getEnd())).append('\n');
        text.append("Iš tikrųjų: ").append(or(reservation.getActualStart() == null ? null : Formats.dateTime(reservation.getActualStart())))
                .append(" – ").append(or(reservation.getActualEnd() == null ? null : Formats.dateTime(reservation.getActualEnd()))).append("\n\n");
        text.append("Atlikti veiksmai: ").append(or(reservation.getActionsDescription())).append('\n');
        text.append("Pamaitintas: ").append(reservation.getFed() == null ? "—" : reservation.getFed() ? "taip" : "ne").append('\n');
        text.append("Nueitas atstumas: ").append(reservation.getWalkDistanceKm() == null ? "—"
                : reservation.getWalkDistanceKm() + " km").append("\n\n");
        text.append("Nuotraukos (").append(photos.size()).append("):\n");
        photos.forEach(p -> text.append("  • ").append(p).append("  (").append(Formats.dateTime(p.getUploadedAt())).append(")\n"));
        text.append("\nIncidentai (").append(incidents.size()).append("):\n");
        incidents.forEach(i -> text.append("  • ").append(Formats.dateTime(i.getCreatedAt())).append(" ")
                .append(i.getReportedBy()).append(": ").append(i.getDescription()).append('\n'));
        if (!ReportService.hasReport(reservation) && photos.isEmpty() && incidents.isEmpty()) {
            text.append("\nPrižiūrėtojas dar nieko neparašė.");
        }

        TextArea area = new TextArea(text.toString());
        area.setEditable(false);
        area.setWrapText(true);
        area.setPrefSize(560, 380);

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Paslaugos ataskaita");
        dialog.setHeaderText(null);
        dialog.getDialogPane().setContent(area);
        dialog.getDialogPane().setPadding(new Insets(8));
        // The administrator manages all data (requirement 5): he can correct the report and delete an incident.
        if (CurrentUser.isAdmin()) {
            dialog.getDialogPane().getButtonTypes().addAll(EDIT, DELETE_INCIDENT);
        }
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        ButtonType pressed = dialog.showAndWait().orElse(ButtonType.CLOSE);
        boolean changed = false;
        if (pressed == EDIT) {
            changed = edit(owner, service, reservation);
        } else if (pressed == DELETE_INCIDENT) {
            changed = deleteIncident(owner, service, incidents);
        }
        if (changed) {
            show(owner, reservation);       // open it again with the new data
        }
    }

    /** A small form with the three fields the caretaker wrote. Returns true when something was saved. */
    private static boolean edit(Window owner, ReportService service, Reservation reservation) {
        TextArea actions = new TextArea(reservation.getActionsDescription());
        actions.setWrapText(true);
        actions.setPrefRowCount(4);
        ComboBox<String> fed = new ComboBox<>();
        fed.getItems().setAll(UNKNOWN, YES, NO);
        fed.setValue(reservation.getFed() == null ? UNKNOWN : reservation.getFed() ? YES : NO);
        TextField km = new TextField(reservation.getWalkDistanceKm() == null ? "" : reservation.getWalkDistanceKm().toPlainString());
        km.setPromptText("tik vedžiojimui, pvz. 2.5");

        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.addRow(0, new Label("Atlikti veiksmai:"), actions);
        grid.addRow(1, new Label("Pamaitintas:"), fed);
        grid.addRow(2, new Label("Atstumas (km):"), km);

        Dialog<ButtonType> form = new Dialog<>();
        form.initOwner(owner);
        form.setTitle("Taisyti ataskaitą");
        form.getDialogPane().setContent(grid);
        form.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        while (form.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            try {
                BigDecimal distance = km.getText().isBlank() ? null : new BigDecimal(km.getText().trim().replace(',', '.'));
                Boolean fedValue = YES.equals(fed.getValue()) ? Boolean.TRUE : NO.equals(fed.getValue()) ? Boolean.FALSE : null;
                service.updateReport(reservation, actions.getText(), fedValue, distance);
                return true;
            } catch (NumberFormatException e) {
                Dialogs.error(owner, "Neteisingi duomenys", "Atstumas turi būti skaičius, pvz. 2.5");
            } catch (ValidationException e) {
                Dialogs.error(owner, "Neteisingi duomenys", String.join("\n", e.getErrors().values()));
            } catch (BusinessRuleException e) {
                Dialogs.error(owner, "Negalima", e.getMessage());
                return false;
            }
        }
        return false;
    }

    private static boolean deleteIncident(Window owner, ReportService service, List<Incident> incidents) {
        if (incidents.isEmpty()) {
            Dialogs.info(owner, "Incidentai", "Šioje ataskaitoje incidentų nėra.");
            return false;
        }
        Optional<Incident> chosen = Dialogs.choose(owner, "Šalinti incidentą", "Kurį incidentą pašalinti?", incidents);
        if (chosen.isEmpty() || !Dialogs.confirm(owner, "Šalinti incidentą", "Ar tikrai pašalinti šį incidentą?")) {
            return false;
        }
        try {
            service.deleteIncident(chosen.get());
            return true;
        } catch (BusinessRuleException e) {
            Dialogs.error(owner, "Negalima", e.getMessage());
            return false;
        }
    }

    private static String or(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }
}
