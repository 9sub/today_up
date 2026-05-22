package org.example.todayup.user.entity;

import static org.assertj.core.api.Assertions.assertThat;

import org.example.todayup.user.domain.Role;
import org.example.todayup.user.domain.User;
import org.junit.jupiter.api.Test;

class UserEntityTest {

    @Test
    void createDefaultUser() {
        UserEntity userEntity = UserEntity.create("soohwan", "soohwan123", "encoded-password");

        assertThat(userEntity.getNickname()).isEqualTo("soohwan");
        assertThat(userEntity.getLoginId()).isEqualTo("soohwan123");
        assertThat(userEntity.getPassword()).isEqualTo("encoded-password");
        assertThat(userEntity.getRole()).isEqualTo(Role.NORMAL);
    }

    @Test
    void convertToDomain() {
        UserEntity userEntity = UserEntity.create("yerin", "yerin123", "encoded-password");

        User user = userEntity.toDomain();

        assertThat(user.nickname()).isEqualTo("yerin");
        assertThat(user.loginId()).isEqualTo("yerin123");
        assertThat(user.role()).isEqualTo(Role.NORMAL);
    }
}
