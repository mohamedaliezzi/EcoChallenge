package com.ecochallenge.security;
import com.ecochallenge.repository.UserRepository;
import com.ecochallenge.model.User;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;
import java.util.stream.Collectors;

@Service
public class CustomUserDetailsService implements UserDetailsService {
    private final UserRepository userRepository;
    public CustomUserDetailsService(UserRepository userRepository){ this.userRepository = userRepository; }
    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User u = userRepository.findByEmail(email).orElseThrow(() -> new UsernameNotFoundException("User not found"));
        var roles = userRepository.findRoleNames(u.getId()).stream()
                .map(r -> new SimpleGrantedAuthority("ROLE_" + r)).collect(Collectors.toList());
        return new org.springframework.security.core.userdetails.User(u.getEmail(), u.getPasswordHash(), u.isEnabled(), true, true, true, roles);
    }
}
