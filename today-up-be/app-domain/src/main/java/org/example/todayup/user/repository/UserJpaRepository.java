package org.example.todayup.user.repository;

import java.util.Optional;
import org.example.todayup.user.entity.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserJpaRepository extends JpaRepository<UserEntity, Long> {

    boolean existsByLoginId(String loginId);

    boolean existsByNickname(String nickname);

    Optional<UserEntity> findByLoginId(String loginId);
}
