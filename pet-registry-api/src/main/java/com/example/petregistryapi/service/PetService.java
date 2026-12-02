package com.example.petregistryapi.service;

import com.example.petregistryapi.dto.PetRequest;
import com.example.petregistryapi.dto.PetResponse;
import com.example.petregistryapi.entity.Pet;
import com.example.petregistryapi.entity.PetOwner;
import com.example.petregistryapi.entity.Species;
import com.example.petregistryapi.exception.BusinessRuleException;
import com.example.petregistryapi.exception.NotFoundException;
import com.example.petregistryapi.repository.PetOwnerRepository;
import com.example.petregistryapi.repository.PetRepository;
import com.example.petregistryapi.repository.ReservationRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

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

    public List<PetResponse> findByOwner(int ownerId, Species species) {
        findOwner(ownerId);     // unknown owner -> 404, not an empty list
        return petRepository.search(ownerId, species).stream()
                .map(PetResponse::from)
                .toList();
    }

    // Every pet of every owner. The controller allows only admins.
    public List<PetResponse> findAll() {
        return petRepository.findAll(Sort.by("id")).stream()
                .map(PetResponse::from)
                .toList();
    }

    public PetResponse get(int id) {
        return PetResponse.from(find(id));
    }

    @Transactional
    public PetResponse create(int ownerId, PetRequest request) {
        Pet pet = new Pet();
        pet.setOwner(findOwner(ownerId));
        apply(pet, request);
        return PetResponse.from(petRepository.save(pet));
    }

    @Transactional
    public PetResponse update(int id, PetRequest request) {
        Pet pet = find(id);
        apply(pet, request);
        return PetResponse.from(pet);
    }

    @Transactional
    public void delete(int id) {
        Pet pet = find(id);
        long count = reservationRepository.countByPetId(id);
        if (count > 0) {
            throw new BusinessRuleException("Gyvūno „" + pet.getName()
                    + "“ pašalinti negalima: jis turi rezervacijų (" + count + ")");
        }
        petRepository.delete(pet);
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
