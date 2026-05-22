package org.example.todayup.auth.service;

import lombok.RequiredArgsConstructor;
import org.example.todayup.auth.jwt.JwtGenerator;
import org.example.todayup.auth.jwt.Token;
import org.example.todayup.auth.presentation.request.SignInRequest;
import org.example.todayup.auth.presentation.request.SignUpRequest;
import org.example.todayup.auth.presentation.response.TokenResponse;
import org.example.todayup.exception.TodayUpException;
import org.example.todayup.user.entity.UserEntity;
import org.example.todayup.user.exception.UserExceptionCode;
import org.example.todayup.user.repository.UserJpaRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserJpaRepository userJpaRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtGenerator jwtGenerator;

    @Transactional
    public void signUp(SignUpRequest request) {
        if (userJpaRepository.existsByLoginId(request.loginId())) {
            throw new TodayUpException(UserExceptionCode.DUPLICATED_LOGIN_ID);
        }

        if (userJpaRepository.existsByNickname(request.nickname())) {
            throw new TodayUpException(UserExceptionCode.DUPLICATED_NICKNAME);
        }

        UserEntity userEntity = UserEntity.create(
                request.nickname(),
                request.loginId(),
                passwordEncoder.encode(request.password())
        );

        userJpaRepository.save(userEntity);
    }

    @Transactional(readOnly = true)
    public TokenResponse signIn(SignInRequest request) {
        UserEntity userEntity = userJpaRepository.findByLoginId(request.loginId())
                .orElseThrow(() -> new TodayUpException(UserExceptionCode.USER_NOT_FOUND));

        if (!passwordEncoder.matches(request.password(), userEntity.getPassword())) {
            throw new TodayUpException(UserExceptionCode.INVALID_PASSWORD);
        }

        Token token = jwtGenerator.createAccessToken(userEntity.getId(), userEntity.getRole());
        return new TokenResponse(token.accessToken());
    }
}
