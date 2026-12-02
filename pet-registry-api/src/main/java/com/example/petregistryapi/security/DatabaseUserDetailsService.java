package com.example.petregistryapi.security;

import com.example.petregistryapi.entity.Administrator;
import com.example.petregistryapi.entity.Caretaker;
import com.example.petregistryapi.entity.PetOwner;
import com.example.petregistryapi.entity.User;
import com.example.petregistryapi.repository.UserRepository;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

// Tells Spring Security where users come from: our `users` table.
@Service
public class DatabaseUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public DatabaseUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException(username));
        return new AppUser(user.getId(), user.getUsername(), user.getPasswordHash(), user.isBlocked(),
                rolesOf(user));
    }

    // hasRole('ADMIN') looks for the authority "ROLE_ADMIN"
    private List<GrantedAuthority> rolesOf(User user) {
        if (user instanceof Administrator) {
            return AuthorityUtils.createAuthorityList("ROLE_ADMIN");
        }
        if (user instanceof PetOwner) {
            return AuthorityUtils.createAuthorityList("ROLE_PET_OWNER");
        }
        if (user instanceof Caretaker) {
            return AuthorityUtils.createAuthorityList("ROLE_CARETAKER");
        }
        return List.of();   // company managers: logged in, but no special rights
    }
}
