package com.example.petregistryapi.service;

import com.example.petregistryapi.dto.ReportDtos.IncidentRequest;
import com.example.petregistryapi.dto.ReportDtos.IncidentResponse;
import com.example.petregistryapi.dto.ReportDtos.PhotoResponse;
import com.example.petregistryapi.dto.ReportDtos.ReportRequest;
import com.example.petregistryapi.dto.ReportDtos.ReportResponse;
import com.example.petregistryapi.entity.Incident;
import com.example.petregistryapi.entity.Reservation;
import com.example.petregistryapi.entity.ReservationPhoto;
import com.example.petregistryapi.entity.ReservationStatus;
import com.example.petregistryapi.entity.ServiceType;
import com.example.petregistryapi.entity.User;
import com.example.petregistryapi.exception.BusinessRuleException;
import com.example.petregistryapi.exception.ForbiddenException;
import com.example.petregistryapi.exception.InvalidInputException;
import com.example.petregistryapi.exception.NotFoundException;
import com.example.petregistryapi.repository.IncidentRepository;
import com.example.petregistryapi.repository.ReservationPhotoRepository;
import com.example.petregistryapi.repository.ReservationRepository;
import com.example.petregistryapi.repository.UserRepository;
import com.example.petregistryapi.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

// Doing the service (requirement 11).
//   Read the report, photos and incidents: everybody who sees the reservation (owner, caretaker, manager, admin).
//   Write them: the assigned caretaker (or an administrator), and only while the visit is IN_PROGRESS or COMPLETED.
@Service
@Transactional(readOnly = true)
public class ReportService {

    private final ReservationRepository reservationRepository;
    private final ReservationService reservationService;
    private final ReservationPhotoRepository photoRepository;
    private final IncidentRepository incidentRepository;
    private final UserRepository userRepository;
    private final FileStorage fileStorage;

    public ReportService(ReservationRepository reservationRepository, ReservationService reservationService,
                         ReservationPhotoRepository photoRepository, IncidentRepository incidentRepository,
                         UserRepository userRepository, FileStorage fileStorage) {
        this.reservationRepository = reservationRepository;
        this.reservationService = reservationService;
        this.photoRepository = photoRepository;
        this.incidentRepository = incidentRepository;
        this.userRepository = userRepository;
        this.fileStorage = fileStorage;
    }

    public record PhotoContent(byte[] bytes, String contentType) {
    }

    // ---------------------------------------------------------------- read

    public ReportResponse report(AuthUser actor, int reservationId) {
        return toReport(findVisible(actor, reservationId));
    }

    public List<PhotoResponse> photos(AuthUser actor, int reservationId) {
        findVisible(actor, reservationId);
        return photoRepository.findByReservationIdOrderById(reservationId).stream().map(ReportService::toResponse).toList();
    }

    public PhotoContent photo(AuthUser actor, int photoId) {
        ReservationPhoto photo = findPhoto(photoId);
        findVisible(actor, photo.getReservation().getId());
        return new PhotoContent(fileStorage.read(photo.getFileName()), photo.getContentType());
    }

    public List<IncidentResponse> incidents(AuthUser actor, int reservationId) {
        findVisible(actor, reservationId);
        return incidentRepository.findByReservationIdOrderById(reservationId).stream().map(ReportService::toResponse).toList();
    }

    // ---------------------------------------------------------------- write

    @Transactional
    public ReportResponse saveReport(AuthUser actor, int reservationId, ReportRequest request) {
        Reservation reservation = findForWork(actor, reservationId);
        if (request.walkDistanceKm() != null && reservation.getService().getType() != ServiceType.DOG_WALKING) {
            throw new InvalidInputException(Map.of("walkDistanceKm", "Nueitą atstumą galima įrašyti tik vedžiojimo paslaugai"));
        }
        reservation.setActionsDescription(UserRules.blankToNull(request.actionsDescription()));
        reservation.setFed(request.fed());
        reservation.setWalkDistanceKm(request.walkDistanceKm());
        return toReport(reservation);
    }

    @Transactional
    public PhotoResponse addPhoto(AuthUser actor, int reservationId, MultipartFile file) {
        Reservation reservation = findForWork(actor, reservationId);
        FileStorage.Stored stored = fileStorage.save(file);
        ReservationPhoto photo = new ReservationPhoto();
        photo.setReservation(reservation);
        photo.setFileName(stored.fileName());
        photo.setContentType(stored.contentType());
        String original = file.getOriginalFilename();
        photo.setOriginalName(original == null ? null : original.substring(0, Math.min(original.length(), 200)));
        photo.setUploadedBy(actor.id());
        return toResponse(photoRepository.save(photo));
    }

    @Transactional
    public void deletePhoto(AuthUser actor, int photoId) {
        ReservationPhoto photo = findPhoto(photoId);
        findVisible(actor, photo.getReservation().getId());
        if (!actor.isAdmin() && !photo.getUploadedBy().equals(actor.id())) {
            throw new ForbiddenException("Nuotrauką gali ištrinti tik ją įkėlęs asmuo arba administratorius");
        }
        fileStorage.delete(photo.getFileName());
        photoRepository.delete(photo);
    }

    @Transactional
    public IncidentResponse addIncident(AuthUser actor, int reservationId, IncidentRequest request) {
        Reservation reservation = findForWork(actor, reservationId);
        Incident incident = new Incident();
        incident.setReservation(reservation);
        incident.setReportedBy(userRepository.findById(actor.id()).orElseThrow());
        incident.setDescription(request.description().trim());
        return toResponse(incidentRepository.save(incident));
    }

    @Transactional
    public void deleteIncident(AuthUser actor, int incidentId) {
        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new NotFoundException("Incidentas nerastas: " + incidentId));
        findVisible(actor, incident.getReservation().getId());
        if (!actor.isAdmin() && incident.getReportedBy().getId() != actor.id()) {
            throw new ForbiddenException("Incidentą gali ištrinti tik jį įrašęs asmuo arba administratorius");
        }
        incidentRepository.delete(incident);
    }

    // ---------------------------------------------------------------- helpers

    private Reservation findVisible(AuthUser actor, int reservationId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new NotFoundException("Rezervacija nerasta: " + reservationId));
        if (!reservationService.canSee(actor, reservation)) {
            throw new NotFoundException("Rezervacija nerasta: " + reservationId);
        }
        return reservation;
    }

    // For writing: the assigned caretaker (or an administrator), and the visit must be running or finished
    private Reservation findForWork(AuthUser actor, int reservationId) {
        Reservation reservation = findVisible(actor, reservationId);
        boolean assignedCaretaker = reservation.getCaretaker() != null && reservation.getCaretaker().getId() == actor.id();
        if (!actor.isAdmin() && !assignedCaretaker) {
            throw new ForbiddenException("Ataskaitą pildo tik rezervacijai priskirtas prižiūrėtojas");
        }
        ReservationStatus status = reservation.getStatus();
        if (status != ReservationStatus.IN_PROGRESS && status != ReservationStatus.COMPLETED) {
            throw new BusinessRuleException("Ataskaitą galima pildyti tik kai paslauga vykdoma arba įvykdyta (dabar: " + status + ")");
        }
        return reservation;
    }

    private ReservationPhoto findPhoto(int photoId) {
        return photoRepository.findById(photoId)
                .orElseThrow(() -> new NotFoundException("Nuotrauka nerasta: " + photoId));
    }

    private ReportResponse toReport(Reservation r) {
        return new ReportResponse(r.getId(), r.getStatus(), r.getActualStart(), r.getActualEnd(),
                r.getActionsDescription(), r.getFed(), r.getWalkDistanceKm(),
                photoRepository.findByReservationIdOrderById(r.getId()).stream().map(ReportService::toResponse).toList(),
                incidentRepository.findByReservationIdOrderById(r.getId()).stream().map(ReportService::toResponse).toList());
    }

    private static PhotoResponse toResponse(ReservationPhoto p) {
        return new PhotoResponse(p.getId(), p.getReservation().getId(), "/api/photos/" + p.getId(),
                p.getOriginalName(), p.getUploadedBy(), p.getUploadedAt());
    }

    private static IncidentResponse toResponse(Incident i) {
        User by = i.getReportedBy();
        return new IncidentResponse(i.getId(), i.getReservation().getId(), by.getId(), by.getFullName(),
                i.getDescription(), i.getCreatedAt());
    }
}
