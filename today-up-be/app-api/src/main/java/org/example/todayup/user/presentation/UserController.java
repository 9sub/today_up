package org.example.todayup.user.presentation;

import lombok.RequiredArgsConstructor;
import org.example.todayup.user.presentation.response.UserProfileResponse;
import org.example.todayup.user.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> getMe(@RequestHeader("Authorization") String authorization) {
        return ResponseEntity.ok(userService.getMe(authorization));
    }
}
