package org.example.todayup.user.service;

import lombok.RequiredArgsConstructor;
import org.example.todayup.auth.jwt.JwtResolver;
import org.example.todayup.exception.TodayUpException;
import org.example.todayup.user.entity.UserEntity;
import org.example.todayup.user.exception.UserExceptionCode;
import org.example.todayup.user.presentation.response.UserProfileResponse;
import org.example.todayup.user.repository.UserJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final JwtResolver jwtResolver;
    private final UserJpaRepository userJpaRepository;

    @Transactional(readOnly = true)
    public UserProfileResponse getMe(String authorization) {
        Long userId = jwtResolver.getUserId(authorization);
        UserEntity user = userJpaRepository.findById(userId)
                .orElseThrow(() -> new TodayUpException(UserExceptionCode.USER_NOT_FOUND));

        return new UserProfileResponse(
                user.getId(),
                user.getNickname(),
                user.getLoginId(),
                user.getRole(),
                user.getImageId()
        );
    }
}
