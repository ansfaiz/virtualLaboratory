package com.virtualLaboratory.security;

import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.repository.UserRepository;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class UserDetailsServiceImpl implements UserDetailsService {
    private final UserRepository userRepository;

    public UserDetailsServiceImpl(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findByEmail(username);
        if (user == null) {
            throw new UsernameNotFoundException("User not found");
        }
        // Enforce the active flag — inactive users cannot authenticate
        if (!user.isActive()) {
            throw new DisabledException("Account is disabled");
        }
        // Null role falls back to a no-permissions placeholder; it will not match any hasRole check
        String role = user.getRole() != null ? user.getRole().name() : "NONE";
        return new VlsUserDetails(
                user.getEmail(),
                user.getPassword(),
                List.of(new SimpleGrantedAuthority("ROLE_" + role)),
                user.currentTokenVersion());
    }
}
