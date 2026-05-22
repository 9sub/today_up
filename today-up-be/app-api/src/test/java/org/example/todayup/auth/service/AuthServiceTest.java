package org.example.todayup.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.example.todayup.auth.presentation.request.SignInRequest;
import org.example.todayup.auth.presentation.request.SignUpRequest;
import org.example.todayup.auth.presentation.response.TokenResponse;
import org.example.todayup.user.repository.UserJpaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class AuthServiceTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private UserJpaRepository userJpaRepository;

    @Test
    void signUpAndSignIn() {
        authService.signUp(new SignUpRequest("soohwan", "soohwan123", "password123"));

        TokenResponse response = authService.signIn(new SignInRequest("soohwan123", "password123"));

        assertThat(userJpaRepository.existsByLoginId("soohwan123")).isTrue();
        assertThat(response.accessToken()).isNotBlank();
    }
}
