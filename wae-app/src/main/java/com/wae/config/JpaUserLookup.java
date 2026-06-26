package com.wae.config;

import com.wae.auth.repository.UserRepository;
import com.wae.common.exception.ResourceNotFoundException;
import com.wae.workflow.service.UserLookup;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class JpaUserLookup implements UserLookup {

    private final UserRepository userRepository;

    @Override
    public Long getUserIdByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + email))
                .getId();
    }
}
