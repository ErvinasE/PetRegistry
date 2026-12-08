package com.example.petregistryapi.service;

import com.example.petregistryapi.dto.OwnerRequest;
import com.example.petregistryapi.dto.OwnerResponse;
import com.example.petregistryapi.entity.PetOwner;
import com.example.petregistryapi.exception.BusinessRuleException;
import com.example.petregistryapi.exception.InvalidInputException;
import com.example.petregistryapi.exception.NotFoundException;
import com.example.petregistryapi.repository.PetOwnerRepository;
import com.example.petregistryapi.repository.PetRepository;
import com.example.petregistryapi.repository.ReservationRepository;
import com.example.petregistryapi.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

// Who may do what: list / create / delete = administrator. Read / change one owner = administrator or that owner.
@Service
@Transactional(readOnly = true)     // default for every method; writing methods override it
public class OwnerService {

    private final PetOwnerRepository ownerRepository;
    private final PetRepository petRepository;
    private final ReservationRepository reservationRepository;
    private final UserRules userRules;
    private final Ratings ratings;

    public OwnerService(PetOwnerRepository ownerRepository, PetRepository petRepository,
                        ReservationRepository reservationRepository, UserRules userRules, Ratings ratings) {
        this.ownerRepository = ownerRepository;
        this.petRepository = petRepository;
        this.reservationRepository = reservationRepository;
        this.userRules = userRules;
        this.ratings = ratings;
    }

    public List<OwnerResponse> search(AuthUser actor, String text, Boolean blocked) {
        actor.requireAdmin();
        return ownerRepository.search(UserRules.blankToNull(text), blocked).stream()
                .map(this::toResponse)
                .toList();
    }

    public OwnerResponse get(AuthUser actor, int id) {
        actor.requireAdminOrSelf(id);
        return toResponse(find(id));
    }

    @Transactional
    public OwnerResponse create(AuthUser actor, OwnerRequest request) {
        actor.requireAdmin();
        return register(request);
    }

    // No permission check: used by an administrator (create) and by the public registration (AuthService).
    @Transactional
    public OwnerResponse register(OwnerRequest request) {
        check(null, request);
        PetOwner owner = new PetOwner();
        apply(owner, request);
        return toResponse(ownerRepository.save(owner));
    }

    @Transactional
    public OwnerResponse update(AuthUser actor, int id, OwnerRequest request) {
        actor.requireAdminOrSelf(id);
        PetOwner owner = find(id);
        check(id, request);
        apply(owner, request);
        // No save() needed: Hibernate writes the changed fields when the transaction ends.
        return toResponse(owner);
    }

    // One transaction: the pets and the owner are deleted together, or nothing is.
    @Transactional
    public void delete(AuthUser actor, int id) {
        actor.requireAdmin();
        PetOwner owner = find(id);
        long count = reservationRepository.countByOwnerId(id);
        if (count > 0) {
            throw new BusinessRuleException("Šeimininko „" + owner.getFullName()
                    + "“ pašalinti negalima: yra jo rezervacijų (" + count + ")");
        }
        petRepository.deleteAll(owner.getPets());
        ownerRepository.delete(owner);
    }

    private OwnerResponse toResponse(PetOwner owner) {
        return OwnerResponse.from(owner, ratings.forUser(owner.getId()));
    }

    private PetOwner find(int id) {
        return ownerRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Šeimininkas nerastas: " + id));
    }

    private void check(Integer id, OwnerRequest request) {
        Map<String, String> errors = userRules.check(id, request.username(), request.email(), request.password());
        if (!errors.isEmpty()) {
            throw new InvalidInputException(errors);
        }
    }

    private void apply(PetOwner owner, OwnerRequest request) {
        userRules.apply(owner, request.username(), request.password(), request.email(),
                request.firstName(), request.lastName(), request.phone());
        owner.setAddress(UserRules.blankToNull(request.address()));
    }
}
