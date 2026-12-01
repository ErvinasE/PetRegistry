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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)     // default for every method; writing methods override it
public class OwnerService {

    private final PetOwnerRepository ownerRepository;
    private final PetRepository petRepository;
    private final ReservationRepository reservationRepository;
    private final UserRules userRules;

    public OwnerService(PetOwnerRepository ownerRepository, PetRepository petRepository,
                        ReservationRepository reservationRepository, UserRules userRules) {
        this.ownerRepository = ownerRepository;
        this.petRepository = petRepository;
        this.reservationRepository = reservationRepository;
        this.userRules = userRules;
    }

    public List<OwnerResponse> search(String text, Boolean blocked) {
        return ownerRepository.search(UserRules.blankToNull(text), blocked).stream()
                .map(OwnerResponse::from)
                .toList();
    }

    public OwnerResponse get(int id) {
        return OwnerResponse.from(find(id));
    }

    @Transactional
    public OwnerResponse create(OwnerRequest request) {
        check(null, request);
        PetOwner owner = new PetOwner();
        apply(owner, request);
        return OwnerResponse.from(ownerRepository.save(owner));
    }

    @Transactional
    public OwnerResponse update(int id, OwnerRequest request) {
        PetOwner owner = find(id);
        check(id, request);
        apply(owner, request);
        // No save() needed: Hibernate writes the changed fields when the transaction ends.
        return OwnerResponse.from(owner);
    }

    // One transaction: the pets and the owner are deleted together, or nothing is.
    @Transactional
    public void delete(int id) {
        PetOwner owner = find(id);
        long count = reservationRepository.countByOwnerId(id);
        if (count > 0) {
            throw new BusinessRuleException("Šeimininko „" + owner.getFullName()
                    + "“ pašalinti negalima: yra jo rezervacijų (" + count + ")");
        }
        petRepository.deleteAll(owner.getPets());
        ownerRepository.delete(owner);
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
