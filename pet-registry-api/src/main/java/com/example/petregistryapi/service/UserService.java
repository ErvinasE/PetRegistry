package com.example.petregistryapi.service;

import com.example.petregistryapi.dto.UserResponse;
import com.example.petregistryapi.entity.Administrator;
import com.example.petregistryapi.entity.Caretaker;
import com.example.petregistryapi.entity.PetOwner;
import com.example.petregistryapi.entity.User;
import com.example.petregistryapi.repository.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    // Every user of every role
    public List<UserResponse> findAll() {
        return userRepository.findAll(Sort.by("id")).stream()
                .map(user -> UserResponse.from(user, roleOf(user)))
                .toList();
    }

    private String roleOf(User user) {
        if (user instanceof Administrator) {
            return "ADMIN";
        }
        if (user instanceof PetOwner) {
            return "PET_OWNER";
        }
        if (user instanceof Caretaker) {
            return "CARETAKER";
        }
        return "COMPANY_MANAGER";   // the only role left
    }
}
