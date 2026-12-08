package com.example.petregistryapi.service;

import com.example.petregistryapi.dto.UserRequest;
import com.example.petregistryapi.dto.UserResponse;
import com.example.petregistryapi.entity.Administrator;
import com.example.petregistryapi.entity.Caretaker;
import com.example.petregistryapi.entity.Company;
import com.example.petregistryapi.entity.CompanyManager;
import com.example.petregistryapi.entity.PetOwner;
import com.example.petregistryapi.entity.Role;
import com.example.petregistryapi.entity.User;
import com.example.petregistryapi.exception.BusinessRuleException;
import com.example.petregistryapi.exception.InvalidInputException;
import com.example.petregistryapi.exception.NotFoundException;
import com.example.petregistryapi.repository.CompanyRepository;
import com.example.petregistryapi.repository.UserRepository;
import com.example.petregistryapi.security.AuthUser;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;

// The desktop "Users" tab for all four roles. Administrator only (except "me" and reading yourself).
@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final OwnerService ownerService;
    private final CaretakerService caretakerService;
    private final UserRules userRules;
    private final Ratings ratings;

    private final ServiceAssignments serviceAssignments;

    public UserService(UserRepository userRepository, CompanyRepository companyRepository,
                       OwnerService ownerService, CaretakerService caretakerService,
                       UserRules userRules, Ratings ratings, ServiceAssignments serviceAssignments) {
        this.serviceAssignments = serviceAssignments;
        this.userRepository = userRepository;
        this.companyRepository = companyRepository;
        this.ownerService = ownerService;
        this.caretakerService = caretakerService;
        this.userRules = userRules;
        this.ratings = ratings;
    }

    // Same filters as the desktop app: text (username, name, e-mail, phone, company name), role, blocked.
    // The dataset is small, so the filtering is done in Java.
    public List<UserResponse> search(AuthUser actor, String text, Role role, Boolean blocked) {
        actor.requireAdmin();
        String needle = UserRules.isBlank(text) ? null : text.toLowerCase(Locale.ROOT);
        return userRepository.findAll(Sort.by("id")).stream()
                .filter(u -> role == null || u.getRole() == role)
                .filter(u -> blocked == null || u.isBlocked() == blocked)
                .filter(u -> needle == null || matches(u, needle))
                .map(this::toResponse)
                .toList();
    }

    public UserResponse get(AuthUser actor, int id) {
        actor.requireAdminOrSelf(id);
        return toResponse(find(id));
    }

    // The profile of the logged-in user
    public UserResponse me(AuthUser actor) {
        return toResponse(find(actor.id()));
    }

    @Transactional
    public UserResponse create(AuthUser actor, UserRequest request) {
        actor.requireAdmin();
        Map<String, String> errors = userRules.check(null, request.username(), request.email(), request.password());
        if (request.role() == null) {
            errors.put("role", "Pasirinkite rolę");
        }
        User user = request.role() == null ? null : newUser(request.role());
        Company company = checkCompany(user, request, errors);
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }
        apply(user, request, company);
        return toResponse(userRepository.save(user));
    }

    @Transactional
    public UserResponse update(AuthUser actor, int id, UserRequest request) {
        actor.requireAdmin();
        User user = find(id);
        Map<String, String> errors = userRules.check(id, request.username(), request.email(), request.password());
        if (request.role() != null && request.role() != user.getRole()) {
            errors.put("role", "Rolės keisti negalima");
        }
        Company company = checkCompany(user, request, errors);
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }
        apply(user, request, company);
        return toResponse(user);
    }

    // Owners and caretakers follow the same delete rules as in their own services.
    // Managers and administrators have no delete rule (as in the desktop app), except: not yourself.
    @Transactional
    public void delete(AuthUser actor, int id) {
        actor.requireAdmin();
        User user = find(id);
        if (user instanceof PetOwner) {
            ownerService.delete(actor, id);
        } else if (user instanceof Caretaker) {
            caretakerService.delete(actor, id);
        } else {
            if (actor.id() == id) {
                throw new BusinessRuleException("Savo paskyros pašalinti negalima");
            }
            userRepository.delete(user);
        }
    }

    // A blocked user can't log in, and a token that he already has stops working at once.
    @Transactional
    public UserResponse setBlocked(AuthUser actor, int id, boolean blocked) {
        actor.requireAdmin();
        if (actor.id() == id && blocked) {
            throw new BusinessRuleException("Savęs užblokuoti negalima");
        }
        User user = find(id);
        user.setBlocked(blocked);
        return toResponse(user);
    }

    private boolean matches(User u, String needle) {
        String company = "";
        if (u instanceof Caretaker c && c.getCompany() != null) {
            company = c.getCompany().getName();
        } else if (u instanceof CompanyManager m && m.getCompany() != null) {
            company = m.getCompany().getName();
        }
        return List.of(u.getUsername(), u.getFullName(), u.getEmail(),
                        u.getPhone() == null ? "" : u.getPhone(), company).stream()
                .anyMatch(value -> value.toLowerCase(Locale.ROOT).contains(needle));
    }

    private UserResponse toResponse(User user) {
        double rating = user instanceof PetOwner || user instanceof Caretaker ? ratings.forUser(user.getId()) : 0;
        return UserResponse.from(user, rating);
    }

    private User find(int id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Naudotojas nerastas: " + id));
    }

    private static User newUser(Role role) {
        return switch (role) {
            case ADMIN -> new Administrator();
            case COMPANY_MANAGER -> new CompanyManager();
            case CARETAKER -> new Caretaker();
            case PET_OWNER -> new PetOwner();
        };
    }

    // The company of a manager is required; a caretaker's is optional. Other roles have no company.
    private Company checkCompany(User user, UserRequest request, Map<String, String> errors) {
        boolean manager = user instanceof CompanyManager;
        boolean caretaker = user instanceof Caretaker;
        if (!manager && !caretaker) {
            return null;
        }
        if (request.companyId() == null) {
            if (manager) {
                errors.put("companyId", "Vadybininkui būtina nurodyti įmonę");
            }
            return null;
        }
        Company company = companyRepository.findById(request.companyId()).orElse(null);
        if (company == null) {
            errors.put("companyId", "Tokios įmonės nėra");
        }
        return company;
    }

    // The common fields first, then only the fields of this role. Same as the desktop form.
    private void apply(User user, UserRequest request, Company company) {
        userRules.apply(user, request.username(), request.password(), request.email(),
                request.firstName(), request.lastName(), request.phone());
        if (user instanceof PetOwner owner) {
            owner.setAddress(UserRules.blankToNull(request.address()));
        } else if (user instanceof Caretaker caretaker) {
            caretaker.setBio(request.bio());
            caretaker.setExperienceYears(request.experienceYears() == null ? 0 : request.experienceYears());
            caretaker.setCompany(company);
            if (caretaker.getId() != null) {
                serviceAssignments.removeFromOtherCompanies(caretaker);     // the company may have changed (requirement 7)
            }
        } else if (user instanceof CompanyManager manager) {
            manager.setCompany(company);
        }
    }

}
