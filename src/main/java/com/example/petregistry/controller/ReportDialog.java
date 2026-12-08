package com.example.petregistry.controller;

import com.example.petregistry.model.Incident;
import com.example.petregistry.model.Reservation;
import com.example.petregistry.model.ReservationPhoto;
import com.example.petregistry.service.BusinessRuleException;
import com.example.petregistry.service.ReportService;
import com.example.petregistry.util.Dialogs;
import com.example.petregistry.util.Formats;
import javafx.geometry.Insets;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.TextArea;
import javafx.stage.Window;

import java.util.List;

/**
 * "Ataskaita": what the caretaker wrote about the visit (requirement 11), read only.
 * The caretaker fills it in on the phone: real start and end, what was done, was the pet fed, the walk distance,
 * the photos and the problems. The photo files are on the REST server; here we show their names.
 */
final class ReportDialog {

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
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.showAndWait();
    }

    private static String or(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }
}
