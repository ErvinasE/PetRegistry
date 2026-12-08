package com.example.petregistryapi.service;

import com.example.petregistryapi.dto.CompanyRequest;
import com.example.petregistryapi.dto.CompanyResponse;
import com.example.petregistryapi.entity.Caretaker;
import com.example.petregistryapi.entity.Company;
import com.example.petregistryapi.exception.BusinessRuleException;
import com.example.petregistryapi.exception.ForbiddenException;
import com.example.petregistryapi.exception.InvalidInputException;
import com.example.petregistryapi.exception.NotFoundException;
import com.example.petregistryapi.repository.CareServiceRepository;
import com.example.petregistryapi.repository.CaretakerRepository;
import com.example.petregistryapi.repository.CompanyRepository;
import com.example.petregistryapi.repository.ReservationRepository;
import com.example.petregistryapi.repository.UserRepository;
import com.example.petregistryapi.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// The desktop "Companies" tab. Read = every logged-in user. Create / delete = administrator.
// Change, hire and release = administrator, or the manager of THAT company.
@Service
@Transactional(readOnly = true)
public class CompanyService {

    private final CompanyRepository companyRepository;
    private final CaretakerRepository caretakerRepository;
    private final CareServiceRepository serviceRepository;
    private final ReservationRepository reservationRepository;
    private final UserRepository userRepository;
    private final Ratings ratings;
    private final CommentService commentService;

    private final ServiceAssignments serviceAssignments;

    public CompanyService(CompanyRepository companyRepository, CaretakerRepository caretakerRepository,
                          CareServiceRepository serviceRepository, ReservationRepository reservationRepository,
                          UserRepository userRepository, Ratings ratings, CommentService commentService,
                          ServiceAssignments serviceAssignments) {
        this.serviceAssignments = serviceAssignments;
        this.commentService = commentService;
        this.companyRepository = companyRepository;
        this.caretakerRepository = caretakerRepository;
        this.serviceRepository = serviceRepository;
        this.reservationRepository = reservationRepository;
        this.userRepository = userRepository;
        this.ratings = ratings;
    }

    public List<CompanyResponse> search(String text, String city, Boolean active) {
        return companyRepository.search(UserRules.blankToNull(text), UserRules.blankToNull(city), active).stream()
                .map(this::toResponse)
                .toList();
    }

    public CompanyResponse get(int id) {
        return toResponse(find(id));
    }

    @Transactional
    public CompanyResponse create(AuthUser actor, CompanyRequest request) {
        actor.requireAdmin();
        check(null, request);
        Company company = new Company();
        apply(company, request, true);
        return toResponse(companyRepository.save(company));
    }

    @Transactional
    public CompanyResponse update(AuthUser actor, int id, CompanyRequest request) {
        requireAdminOrManagerOf(actor, id);
        Company company = find(id);
        check(id, request);
        apply(company, request, false);
        return toResponse(company);
    }

    // Rule: has managers or booked services -> refuse; else delete its services, release its caretakers,
    // delete the company. One transaction: all steps are saved together, or none.
    @Transactional
    public void delete(AuthUser actor, int id) {
        actor.requireAdmin();
        Company company = find(id);
        long managers = userRepository.countManagersOf(id);
        if (managers > 0) {
            throw new BusinessRuleException("Įmonės „" + company.getName()
                    + "“ pašalinti negalima: jai priskirta vadybininkų (" + managers + ")");
        }
        if (reservationRepository.countByServiceCompanyId(id) > 0) {
            throw new BusinessRuleException("Įmonės „" + company.getName()
                    + "“ pašalinti negalima: jos paslaugos turi rezervacijų");
        }
        serviceRepository.deleteAll(company.getServices());
        for (Caretaker caretaker : company.getCaretakers()) {
            caretaker.setCompany(null);         // the caretaker stays in Users, independent
        }
        commentService.deleteAllOf(CommentService.Profile.COMPANY, id);     // the comments on its profile
        companyRepository.delete(company);
    }

    // The caretaker joins this company. Like the desktop list: only a caretaker with no company can be hired.
    @Transactional
    public CompanyResponse hireCaretaker(AuthUser actor, int companyId, int caretakerId) {
        requireAdminOrManagerOf(actor, companyId);
        Company company = find(companyId);
        Caretaker caretaker = findCaretaker(caretakerId);
        if (caretaker.getCompany() != null && !caretaker.getCompany().getId().equals(companyId)) {
            throw new BusinessRuleException("Prižiūrėtojas jau dirba kitoje įmonėje (" + caretaker.getCompany().getName()
                    + "): pirmiausia jį turi atleisti ta įmonė");
        }
        if (caretaker.getCompany() == null) {
            // Both sides of the relation: the caretaker row holds the link, but the company's own list
            // (used for the count in the answer) is only refreshed from the database in the next request.
            company.getCaretakers().add(caretaker);
        }
        caretaker.setCompany(company);
        serviceAssignments.removeFromOtherCompanies(caretaker);     // requirement 7
        return toResponse(company);
    }

    // The caretaker leaves the company but stays in Users, as an independent caretaker.
    @Transactional
    public CompanyResponse releaseCaretaker(AuthUser actor, int companyId, int caretakerId) {
        requireAdminOrManagerOf(actor, companyId);
        Company company = find(companyId);
        Caretaker caretaker = findCaretaker(caretakerId);
        if (caretaker.getCompany() == null || !caretaker.getCompany().getId().equals(companyId)) {
            throw new BusinessRuleException("Prižiūrėtojas nedirba šioje įmonėje");
        }
        company.getCaretakers().remove(caretaker);
        caretaker.setCompany(null);
        serviceAssignments.removeFromOtherCompanies(caretaker);     // he no longer does this company's services
        return toResponse(company);
    }

    private void requireAdminOrManagerOf(AuthUser actor, int companyId) {
        if (!actor.isAdmin() && !actor.managesCompany(companyId)) {
            throw new ForbiddenException("Tik administratorius arba šios įmonės vadybininkas gali tai daryti");
        }
    }

    private CompanyResponse toResponse(Company company) {
        return CompanyResponse.from(company, ratings.forCompany(company.getId()), ratings.forProvider(company.getId()));
    }

    private Company find(int id) {
        return companyRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Įmonė nerasta: " + id));
    }

    private Caretaker findCaretaker(int id) {
        return caretakerRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Prižiūrėtojas nerastas: " + id));
    }

    // The company code must be unique (the company being edited does not count against itself).
    private void check(Integer id, CompanyRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        String code = request.companyCode();
        if (id == null ? companyRepository.existsByCompanyCode(code)
                       : companyRepository.existsByCompanyCodeAndIdNot(code, id)) {
            errors.put("companyCode", "Įmonė su tokiu kodu jau yra");
        }
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }
    }

    private void apply(Company company, CompanyRequest request, boolean creating) {
        company.setName(request.name());
        company.setCompanyCode(request.companyCode());
        company.setCity(request.city());
        company.setAddress(UserRules.blankToNull(request.address()));
        if (request.active() != null) {
            company.setActive(request.active());
        } else if (creating) {
            company.setActive(true);
        }
    }
}
