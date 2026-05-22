package org.example.todayup.user.domain;

public record User(
        Long id,
        String nickname,
        String loginId,
        String password,
        Role role,
        Long imageId
) {
}
