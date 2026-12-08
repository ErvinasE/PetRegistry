package com.example.petregistryapi.service;

import com.example.petregistryapi.dto.ReviewRequest;
import com.example.petregistryapi.dto.ReviewResponse;
import com.example.petregistryapi.dto.ReviewTargetResponse;
import com.example.petregistryapi.entity.Company;
import com.example.petregistryapi.entity.Reservation;
import com.example.petregistryapi.entity.ReservationStatus;
import com.example.petregistryapi.entity.Review;
import com.example.petregistryapi.entity.Role;
import com.example.petregistryapi.entity.User;
import com.example.petregistryapi.exception.ForbiddenException;
import com.example.petregistryapi.exception.InvalidInputException;
import com.example.petregistryapi.exception.NotFoundException;
import com.example.petregistryapi.repository.CompanyRepository;
import com.example.petregistryapi.repository.ReservationRepository;
import com.example.petregistryapi.repository.ReviewRepository;
import com.example.petregistryapi.repository.UserRepository;
import com.example.petregistryapi.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Reviews of a COMPLETED reservation. The two people of the reservation (the owner and the caretaker) write them:
//   the owner reviews the caretaker or the company, the caretaker reviews the owner (and rates the pet's behavior).
// Everybody who is logged in can read the active reviews. An administrator sees all and can write for either person.
@Service
@Transactional(readOnly = true)
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final ReservationRepository reservationRepository;
    private final ReservationService reservationService;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;

    public ReviewService(ReviewRepository reviewRepository, ReservationRepository reservationRepository,
                         ReservationService reservationService, UserRepository userRepository,
                         CompanyRepository companyRepository) {
        this.reviewRepository = reviewRepository;
        this.reservationRepository = reservationRepository;
        this.reservationService = reservationService;
        this.userRepository = userRepository;
        this.companyRepository = companyRepository;
    }

    public List<ReviewResponse> search(AuthUser actor, Integer reservationId, Integer targetUserId,
                                       Integer targetCompanyId) {
        return reviewRepository.search(reservationId, targetUserId, targetCompanyId, !actor.isAdmin()).stream()
                .filter(review -> mayRead(actor, review))
                .map(ReviewResponse::from)
                .toList();
    }

    // Requirement 3: a pet owner must not see other users' personal information.
    // Reviews about providers (companies and caretakers) are public: that is what the ratings are for.
    // A review ABOUT A PET OWNER is for the providers who decide whether to serve him, the administrator,
    // the owner himself and the author; another pet owner does not see it.
    private static boolean mayRead(AuthUser actor, Review review) {
        User target = review.getTargetUser();
        if (target == null || target.getRole() != Role.PET_OWNER || !actor.is(Role.PET_OWNER)) {
            return true;
        }
        return target.getId() == actor.id() || review.getAuthor().getId() == actor.id();
    }

    // The reviews of one reservation: only for people who may see that reservation
    public List<ReviewResponse> findByReservation(AuthUser actor, int reservationId) {
        reservationService.get(actor, reservationId);       // 404 if the caller may not see it
        return search(actor, reservationId, null, null);
    }

    public ReviewResponse get(AuthUser actor, int id) {
        Review review = find(id);
        if ((!review.isActive() && !actor.isAdmin()) || !mayRead(actor, review)) {
            throw notFound(id);
        }
        return ReviewResponse.from(review);
    }

    // Who the author may review in this reservation (fills the "who do you rate" list). authorId: administrator only.
    public List<ReviewTargetResponse> targets(AuthUser actor, int reservationId, Integer authorId) {
        Reservation reservation = findReservation(reservationId);
        User author = resolveAuthor(actor, reservation, authorId);
        return allowedTargets(author, reservation);
    }

    @Transactional
    public ReviewResponse create(AuthUser actor, int reservationId, ReviewRequest request) {
        Reservation reservation = findReservation(reservationId);
        User author = resolveAuthor(actor, reservation, request.authorId());
        Review review = new Review();
        review.setReservation(reservation);
        review.setAuthor(author);
        validateAndApply(review, request, null);
        return ReviewResponse.from(reviewRepository.save(review));
    }

    // The author (or an administrator) changes the rating, the comment or the target. The author stays the same.
    @Transactional
    public ReviewResponse update(AuthUser actor, int id, ReviewRequest request) {
        Review review = find(id);
        requireAuthorOrAdmin(actor, review);
        validateAndApply(review, request, id);
        return ReviewResponse.from(review);
    }

    @Transactional
    public void delete(AuthUser actor, int id) {
        Review review = find(id);
        requireAuthorOrAdmin(actor, review);
        reviewRepository.delete(review);        // the average is calculated from the table, so it follows by itself
    }

    // Hides a review without deleting it. Inactive reviews don't count in the average. Administrator only.
    @Transactional
    public ReviewResponse deactivate(AuthUser actor, int id) {
        actor.requireAdmin();
        Review review = find(id);
        review.setActive(false);
        return ReviewResponse.from(review);
    }

    // ---------------------------------------------------------------- helpers

    // Port of the desktop ReviewService.validate. selfId = the review being edited (it doesn't count as a duplicate).
    private void validateAndApply(Review review, ReviewRequest request, Integer selfId) {
        Reservation reservation = review.getReservation();
        User author = review.getAuthor();
        Map<String, String> errors = new LinkedHashMap<>();

        if (reservation.getStatus() != ReservationStatus.COMPLETED) {
            errors.put("reservation", "Atsiliepimą galima palikti tik įvykdytai rezervacijai");
        }
        boolean duplicate = selfId == null
                ? reviewRepository.existsByReservationIdAndAuthorId(reservation.getId(), author.getId())
                : reviewRepository.existsByReservationIdAndAuthorIdAndIdNot(reservation.getId(), author.getId(), selfId);
        if (duplicate) {
            errors.put("author", "Šis autorius jau paliko atsiliepimą šiai rezervacijai");
        }

        // Exactly one of the two targets must be given, and it must be one the author is allowed to review.
        User targetUser = request.targetUserId() == null ? null
                : userRepository.findById(request.targetUserId()).orElse(null);
        Company targetCompany = request.targetCompanyId() == null ? null
                : companyRepository.findById(request.targetCompanyId()).orElse(null);
        boolean bothOrNone = (request.targetUserId() == null) == (request.targetCompanyId() == null);
        if (bothOrNone) {
            errors.put("target", "Nurodykite, ką vertinate: targetUserId arba targetCompanyId (vieną iš jų)");
        } else {
            Integer userId = targetUser == null ? null : targetUser.getId();
            Integer companyId = targetCompany == null ? null : targetCompany.getId();
            boolean allowed = allowedTargets(author, reservation).stream().anyMatch(t ->
                    (userId != null && userId.equals(t.userId()))
                            || (companyId != null && companyId.equals(t.companyId())));
            if (!allowed) {
                errors.put("target", "Šis autorius negali vertinti pasirinkto adresato");
            }
        }
        // The caretaker also rates how the pet behaved. The owner doesn't rate his own pet.
        if (author.getRole() == Role.CARETAKER && request.petBehaviorRating() == null) {
            errors.put("petBehaviorRating", "Įvertinkite gyvūno elgesį");
        }
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }
        review.setTargetUser(targetUser);
        review.setTargetCompany(targetCompany);
        review.setRating(request.rating());
        review.setPetBehaviorRating(request.petBehaviorRating());
        review.setComment(UserRules.blankToNull(request.comment()));
    }

    // Owner -> the caretaker and the company of the service. Caretaker -> the owner.
    private List<ReviewTargetResponse> allowedTargets(User author, Reservation reservation) {
        List<ReviewTargetResponse> targets = new ArrayList<>();
        if (author.getId().equals(reservation.getOwner().getId())) {
            if (reservation.getCaretaker() != null) {
                targets.add(new ReviewTargetResponse(reservation.getCaretaker().getId(), null,
                        reservation.getCaretaker().getFullName()));
            }
            Company company = reservation.getService().getCompany();
            targets.add(new ReviewTargetResponse(null, company.getId(), company.getName()));
        } else if (reservation.getCaretaker() != null && author.getId().equals(reservation.getCaretaker().getId())) {
            targets.add(new ReviewTargetResponse(reservation.getOwner().getId(), null,
                    reservation.getOwner().getFullName()));
        }
        return targets;
    }

    // The author is the caller (owner or caretaker of the reservation). An administrator names the author (authorId).
    private User resolveAuthor(AuthUser actor, Reservation reservation, Integer authorId) {
        Integer id;
        if (actor.isAdmin()) {
            if (authorId == null) {
                throw new InvalidInputException(Map.of("authorId", "Pasirinkite autorių"));
            }
            id = authorId;
        } else {
            if (authorId != null && authorId != actor.id()) {
                throw new ForbiddenException("Atsiliepimą galite palikti tik savo vardu");
            }
            id = actor.id();
        }
        User author = userRepository.findById(id).orElse(null);
        boolean participant = author != null
                && (author.getId().equals(reservation.getOwner().getId())
                || (reservation.getCaretaker() != null && author.getId().equals(reservation.getCaretaker().getId())));
        if (!participant) {
            if (actor.isAdmin()) {
                throw new InvalidInputException(Map.of(
                        "authorId", "Autorius turi būti rezervacijos šeimininkas arba prižiūrėtojas"));
            }
            throw new ForbiddenException("Atsiliepimą gali palikti tik rezervacijos šeimininkas arba prižiūrėtojas");
        }
        return author;
    }

    private void requireAuthorOrAdmin(AuthUser actor, Review review) {
        if (!actor.isAdmin() && review.getAuthor().getId() != actor.id()) {
            throw new ForbiddenException("Atsiliepimą gali keisti ar šalinti tik jo autorius arba administratorius");
        }
    }

    private Review find(int id) {
        return reviewRepository.findById(id).orElseThrow(() -> notFound(id));
    }

    private NotFoundException notFound(int id) {
        return new NotFoundException("Atsiliepimas nerastas: " + id);
    }

    private Reservation findReservation(int id) {
        return reservationRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Rezervacija nerasta: " + id));
    }
}
