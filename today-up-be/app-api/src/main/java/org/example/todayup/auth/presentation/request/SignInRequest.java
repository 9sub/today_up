package org.example.todayup.auth.presentation.request;

public record SignInRequest(
        String loginId,
        String password
) {
}
