package org.example.todayup.user.presentation.response;

import org.example.todayup.user.domain.Role;

public record UserProfileResponse(
        Long id,
        String nickname,
        String loginId,
        Role role,
        Long imageId
) {
}
