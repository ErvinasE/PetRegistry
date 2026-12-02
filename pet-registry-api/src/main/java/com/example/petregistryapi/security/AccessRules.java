package com.example.petregistryapi.security;

import com.example.petregistryapi.repository.PetRepository;
import com.example.petregistryapi.repository.ReservationRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// "Is this MY data?" checks. Used in @PreAuthorize as @access.something(...)
@Component("access")
@Transactional(readOnly = true)     // needed to follow pet -> owner and reservation -> owner
public class AccessRules {

    private final PetRepository petRepository;
    private final ReservationRepository reservationRepository;

    public AccessRules(PetRepository petRepository, ReservationRepository reservationRepository) {
        this.petRepository = petRepository;
        this.reservationRepository = reservationRepository;
    }

    public boolean isSelf(Authentication login, int userId) {
        return login.getPrincipal() instanceof AppUser user && user.getId() == userId;
    }

    public boolean ownsPet(Authentication login, int petId) {
        return petRepository.findById(petId)
                .map(pet -> isSelf(login, pet.getOwner().getId()))
                .orElse(false);
    }

    // The owner who booked it, or the caretaker who does it
    public boolean takesPartIn(Authentication login, int reservationId) {
        return reservationRepository.findById(reservationId)
                .map(r -> isSelf(login, r.getOwner().getId())
                        || (r.getCaretaker() != null && isSelf(login, r.getCaretaker().getId())))
                .orElse(false);
    }
}
