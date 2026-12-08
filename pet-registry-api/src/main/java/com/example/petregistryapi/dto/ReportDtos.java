package com.example.petregistryapi.dto;

import com.example.petregistryapi.entity.ReservationStatus;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

// Doing the service (requirement 11): the report of the caretaker, the photos and the incidents.
public final class ReportDtos {

    private ReportDtos() {
    }

    // walkDistanceKm only for a dog walking service. The start and the end times are set by the status changes
    // (IN_PROGRESS / COMPLETED), so the caretaker can't write false times.
    public record ReportRequest(
            @Size(max = 2000, message = "Aprašymas per ilgas (daugiausia 2000 simbolių)") String actionsDescription,
            Boolean fed,
            @DecimalMin(value = "0.0", message = "Atstumas negali būti neigiamas")
            @DecimalMax(value = "200.0", message = "Atstumas per didelis (daugiausia 200 km)")
            BigDecimal walkDistanceKm) {
    }

    public record PhotoResponse(Integer id, Integer reservationId, String url, String originalName,
                                Integer uploadedBy, LocalDateTime uploadedAt) {
    }

    public record IncidentRequest(
            @NotBlank(message = "Aprašykite incidentą")
            @Size(max = 2000, message = "Aprašymas per ilgas (daugiausia 2000 simbolių)") String description) {
    }

    public record IncidentResponse(Integer id, Integer reservationId, Integer reportedById, String reportedByName,
                                   String description, LocalDateTime createdAt) {
    }

    public record ReportResponse(Integer reservationId, ReservationStatus status, LocalDateTime actualStart,
                                 LocalDateTime actualEnd, String actionsDescription, Boolean fed,
                                 BigDecimal walkDistanceKm, List<PhotoResponse> photos,
                                 List<IncidentResponse> incidents) {
    }
}
