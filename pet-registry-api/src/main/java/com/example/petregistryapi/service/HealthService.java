package com.example.petregistryapi.service;

import com.example.petregistryapi.repository.PetOwnerRepository;
import org.springframework.stereotype.Service;

@Service
public class HealthService {

    private final PetOwnerRepository petOwnerRepository;

    public HealthService(PetOwnerRepository petOwnerRepository) {
        this.petOwnerRepository = petOwnerRepository;
    }

    // SELECT COUNT(*) FROM users WHERE role = 'PET_OWNER'
    public long ownerCount() {
        return petOwnerRepository.count();
    }
}
