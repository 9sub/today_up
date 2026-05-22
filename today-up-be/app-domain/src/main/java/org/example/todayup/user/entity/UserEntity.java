package org.example.todayup.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.example.todayup.user.domain.Role;
import org.example.todayup.user.domain.User;

@Table(name = "users")
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
@Getter
public class UserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nickname;

    @Column(name = "login_id", nullable = false, unique = true)
    private String loginId;

    @Column(nullable = false)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Column(name = "image_id")
    private Long imageId;

    public static UserEntity create(String nickname, String loginId, String password) {
        return UserEntity.builder()
                .nickname(nickname)
                .loginId(loginId)
                .password(password)
                .role(Role.NORMAL)
                .build();
    }

    public static UserEntity from(User user) {
        return UserEntity.builder()
                .id(user.id())
                .nickname(user.nickname())
                .loginId(user.loginId())
                .password(user.password())
                .role(user.role())
                .imageId(user.imageId())
                .build();
    }

    public User toDomain() {
        return new User(id, nickname, loginId, password, role, imageId);
    }
}
