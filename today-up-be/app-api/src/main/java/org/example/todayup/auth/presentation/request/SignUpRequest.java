package org.example.todayup.auth.presentation.request;

public record SignUpRequest(
        String nickname,
        String loginId,
        String password
) {
}
