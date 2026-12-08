package com.example.petregistryapi.service;

import com.example.petregistryapi.dto.CaretakerRequest;
import com.example.petregistryapi.dto.CaretakerResponse;
import com.example.petregistryapi.entity.Caretaker;
import com.example.petregistryapi.entity.Company;
import com.example.petregistryapi.exception.BusinessRuleException;
import com.example.petregistryapi.exception.InvalidInputException;
import com.example.petregistryapi.exception.NotFoundException;
import com.example.petregistryapi.repository.CaretakerRepository;
import com.example.petregistryapi.repository.CompanyRepository;
import com.example.petregistryapi.repository.ReservationRepository;
import com.example.petregistryapi.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

// Who may do what: read = every logged-in user (an owner must choose a caretaker).
// Create / delete = administrator. Change = administrator or the caretaker himself.
// Only an administrator can change the company here (a manager uses hire / release in CompanyService).
@Service
@Transactional(readOnly = true)
public class CaretakerService {

    private final CaretakerRepository caretakerRepository;
    private final CompanyRepository companyRepository;
    private final ReservationRepository reservationRepository;
    private final UserRules userRules;
    private final Ratings ratings;
    private final CommentService commentService;

    private final ServiceAssignments serviceAssignments;

    public CaretakerService(CaretakerRepository caretakerRepository, CompanyRepository companyRepository,
                            ReservationRepository reservationRepository, UserRules userRules, Ratings ratings,
                            CommentService commentService, ServiceAssignments serviceAssignments) {
        this.serviceAssignments = serviceAssignments;
        this.commentService = commentService;
        this.caretakerRepository = caretakerRepository;
        this.companyRepository = companyRepository;
        this.reservationRepository = reservationRepository;
        this.userRules = userRules;
        this.ratings = ratings;
    }

    public List<CaretakerResponse> search(AuthUser actor, String text, Integer companyId) {
        return caretakerRepository.search(UserRules.blankToNull(text), companyId).stream()
                .map(c -> toResponse(actor, c))
                .toList();
    }

    public CaretakerResponse get(AuthUser actor, int id) {
        return toResponse(actor, find(id));
    }

    // Contact data (username, e-mail, phone): administrator, the caretaker himself, the manager of his company.
    // Everybody else gets the public view.
    public CaretakerResponse toResponse(AuthUser actor, Caretaker caretaker) {
        boolean full = actor.isAdmin() || actor.id() == caretaker.getId()
                || (caretaker.getCompany() != null && actor.managesCompany(caretaker.getCompany().getId()));
        double rating = ratings.forUser(caretaker.getId());
        return full ? CaretakerResponse.from(caretaker, rating) : CaretakerResponse.publicView(caretaker, rating);
    }

    @Transactional
    public CaretakerResponse create(AuthUser actor, CaretakerRequest request) {
        actor.requireAdmin();
        Caretaker caretaker = new Caretaker();
        checkAndApply(null, caretaker, request, true);
        return toResponse(actor, caretakerRepository.save(caretaker));
    }

    @Transactional
    public CaretakerResponse update(AuthUser actor, int id, CaretakerRequest request) {
        actor.requireAdminOrSelf(id);
        Caretaker caretaker = find(id);
        checkAndApply(id, caretaker, request, actor.isAdmin());
        return toResponse(actor, caretaker);
    }

    @Transactional
    public void delete(AuthUser actor, int id) {
        actor.requireAdmin();
        Caretaker caretaker = find(id);
        long count = reservationRepository.countByCaretakerId(id);
        if (count > 0) {
            throw new BusinessRuleException("Prižiūrėtojo „" + caretaker.getFullName()
                    + "“ pašalinti negalima: jam priskirta rezervacijų (" + count + ")");
        }
        commentService.deleteAllOf(CommentService.Profile.CARETAKER, id);   // the comments on his profile
        caretakerRepository.delete(caretaker);   // company_id is on this row, so the link goes too
    }

    private Caretaker find(int id) {
        return caretakerRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Prižiūrėtojas nerastas: " + id));
    }

    // All checks first, and the entity is changed only when every check passed.
    // mayChangeCompany = false: the companyId of the request is ignored and the company stays as it was.
    private void checkAndApply(Integer id, Caretaker caretaker, CaretakerRequest request, boolean mayChangeCompany) {
        Map<String, String> errors = userRules.check(id, request.username(), request.email(), request.password());
        Company company = caretaker.getCompany();
        if (mayChangeCompany) {
            company = null;
            if (request.companyId() != null) {
                company = companyRepository.findById(request.companyId()).orElse(null);
                if (company == null) {
                    errors.put("companyId", "Tokios įmonės nėra");
                }
            }
        }
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }
        userRules.apply(caretaker, request.username(), request.password(), request.email(),
                request.firstName(), request.lastName(), request.phone());
        caretaker.setBio(request.bio());
        caretaker.setExperienceYears(request.experienceYears() == null ? 0 : request.experienceYears());
        caretaker.setCompany(company);
        if (caretaker.getId() != null) {
            serviceAssignments.removeFromOtherCompanies(caretaker);     // the company may have changed (requirement 7)
        }
    }
}
