package com.example.petregistryapi.service;

import com.example.petregistryapi.dto.PetRequest;
import com.example.petregistryapi.dto.PetResponse;
import com.example.petregistryapi.entity.Pet;
import com.example.petregistryapi.entity.PetOwner;
import com.example.petregistryapi.entity.PetSize;
import com.example.petregistryapi.entity.Role;
import com.example.petregistryapi.entity.Species;
import com.example.petregistryapi.exception.BusinessRuleException;
import com.example.petregistryapi.exception.ForbiddenException;
import com.example.petregistryapi.exception.InvalidInputException;
import com.example.petregistryapi.exception.NotFoundException;
import com.example.petregistryapi.repository.PetOwnerRepository;
import com.example.petregistryapi.repository.PetRepository;
import com.example.petregistryapi.repository.ReservationRepository;
import com.example.petregistryapi.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

// The desktop "Pets" tab. An owner manages his own pets; an administrator manages all of them.
// A caretaker and a manager can only READ the pets that appear in their own reservations.
@Service
@Transactional(readOnly = true)
public class PetService {

    private final PetRepository petRepository;
    private final PetOwnerRepository ownerRepository;
    private final ReservationRepository reservationRepository;

    public PetService(PetRepository petRepository, PetOwnerRepository ownerRepository,
                      ReservationRepository reservationRepository) {
        this.petRepository = petRepository;
        this.ownerRepository = ownerRepository;
        this.reservationRepository = reservationRepository;
    }

    public List<PetResponse> search(AuthUser actor, String name, Species species, Integer ownerId, PetSize size,
                                    LocalDate bornFrom, LocalDate bornTo, BigDecimal minWeight, BigDecimal maxWeight) {
        Integer ownerFilter = ownerId;
        if (actor.is(Role.PET_OWNER)) {
            if (ownerId != null && ownerId != actor.id()) {
                throw new ForbiddenException("Galite matyti tik savo gyvūnus");
            }
            ownerFilter = actor.id();
        }
        Integer caretakerLimit = actor.is(Role.CARETAKER) ? actor.id() : null;
        Integer companyLimit = actor.is(Role.COMPANY_MANAGER) ? companyOrNone(actor) : null;
        return petRepository.search(UserRules.blankToNull(name), species, ownerFilter, size, bornFrom, bornTo,
                        minWeight, maxWeight, caretakerLimit, companyLimit).stream()
                .map(PetResponse::from)
                .toList();
    }

    // The pets of one owner (the old nested URL)
    public List<PetResponse> findByOwner(AuthUser actor, int ownerId, Species species) {
        actor.requireAdminOrSelf(ownerId);
        findOwner(ownerId);     // unknown owner -> 404, not an empty list
        return search(actor, null, species, ownerId, null, null, null, null, null);
    }

    public PetResponse get(AuthUser actor, int id) {
        Pet pet = find(id);
        requireCanSee(actor, pet);
        return PetResponse.from(pet);
    }

    // ownerId is the owner of the new pet. An owner can only use his own id; an administrator any owner.
    @Transactional
    public PetResponse create(AuthUser actor, Integer ownerId, PetRequest request) {
        actor.requireAnyOf(Role.ADMIN, Role.PET_OWNER);
        Integer id = ownerId != null ? ownerId : request.ownerId();
        if (actor.is(Role.PET_OWNER)) {
            if (id != null && id != actor.id()) {
                throw new ForbiddenException("Galite pridėti gyvūną tik sau");
            }
            id = actor.id();
        } else if (id == null) {
            throw new InvalidInputException(Map.of("ownerId", "Pasirinkite šeimininką"));
        }
        Pet pet = new Pet();
        pet.setOwner(findOwner(id));
        apply(pet, request);
        return PetResponse.from(petRepository.save(pet));
    }

    @Transactional
    public PetResponse update(AuthUser actor, int id, PetRequest request) {
        Pet pet = find(id);
        requireOwnerOrAdmin(actor, pet);
        // Moving a pet to another owner: administrator only
        if (request.ownerId() != null && !request.ownerId().equals(pet.getOwner().getId())) {
            actor.requireAdmin();
            pet.setOwner(findOwner(request.ownerId()));
        }
        apply(pet, request);
        return PetResponse.from(pet);
    }

    @Transactional
    public void delete(AuthUser actor, int id) {
        Pet pet = find(id);
        requireOwnerOrAdmin(actor, pet);
        long count = reservationRepository.countByPetId(id);
        if (count > 0) {
            throw new BusinessRuleException("Gyvūno „" + pet.getName()
                    + "“ pašalinti negalima: jis turi rezervacijų (" + count + ")");
        }
        petRepository.delete(pet);
    }

    // A manager without a company can see nothing (id -1 matches no company).
    private static int companyOrNone(AuthUser actor) {
        return actor.companyId() == null ? -1 : actor.companyId();
    }

    // Somebody else's pet looks the same as a missing one (404).
    private void requireCanSee(AuthUser actor, Pet pet) {
        boolean allowed = switch (actor.role()) {
            case ADMIN -> true;
            case PET_OWNER -> pet.getOwner().getId() == actor.id();
            case CARETAKER, COMPANY_MANAGER -> !petRepository.search(null, null, null, null, null, null, null, null,
                    actor.is(Role.CARETAKER) ? actor.id() : null,
                    actor.is(Role.COMPANY_MANAGER) ? companyOrNone(actor) : null).stream()
                    .filter(p -> p.getId().equals(pet.getId())).toList().isEmpty();
        };
        if (!allowed) {
            throw new NotFoundException("Gyvūnas nerastas: " + pet.getId());
        }
    }

    private void requireOwnerOrAdmin(AuthUser actor, Pet pet) {
        if (actor.isAdmin()) {
            return;
        }
        if (!actor.is(Role.PET_OWNER) || pet.getOwner().getId() != actor.id()) {
            throw new NotFoundException("Gyvūnas nerastas: " + pet.getId());
        }
    }

    private Pet find(int id) {
        return petRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Gyvūnas nerastas: " + id));
    }

    private PetOwner findOwner(int ownerId) {
        return ownerRepository.findById(ownerId)
                .orElseThrow(() -> new NotFoundException("Šeimininkas nerastas: " + ownerId));
    }

    private void apply(Pet pet, PetRequest request) {
        pet.setName(request.name());
        pet.setSpecies(request.species());
        pet.setSize(request.size());
        pet.setBirthDate(request.birthDate());
        pet.setWeightKg(request.weightKg());
        pet.setNotes(request.notes());
    }
}
