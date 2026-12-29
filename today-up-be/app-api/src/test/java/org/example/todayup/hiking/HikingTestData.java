package org.example.todayup.hiking;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.example.todayup.hiking.presentation.request.CandidateRequest;
import org.example.todayup.mountain.domain.Level;
import org.example.todayup.mountain.entity.CourseEntity;
import org.example.todayup.mountain.entity.MountainEntity;
import org.example.todayup.mountain.repository.CourseJpaRepository;
import org.example.todayup.mountain.repository.MountainJpaRepository;
import org.example.todayup.user.entity.UserEntity;
import org.example.todayup.user.repository.UserJpaRepository;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.jdbc.core.JdbcTemplate;

@TestComponent
class HikingTestData {

    static final LocalDateTime START = LocalDateTime.now().plusDays(10).truncatedTo(ChronoUnit.HOURS);

    private final UserJpaRepository users;
    private final MountainJpaRepository mountains;
    private final CourseJpaRepository courses;
    private final JdbcTemplate jdbc;

    HikingTestData(UserJpaRepository users, MountainJpaRepository mountains, CourseJpaRepository courses,
                   JdbcTemplate jdbc) {
        this.users = users;
        this.mountains = mountains;
        this.courses = courses;
        this.jdbc = jdbc;
    }

    Long saveUser(String nickname) {
        return users.save(UserEntity.create(nickname, UUID.randomUUID().toString(), "encoded")).getId();
    }

    Long saveCourse() {
        MountainEntity mountain = mountains.save(
                MountainEntity.builder().name("속리산").altitude(1058).description("").build());
        return courses.save(CourseEntity.builder()
                .name("법주사 왕복코스").level(Level.MEDIUM).totalDistance(6.0).totalDuration(5.0).altitude(1058)
                .mountainEntity(mountain).build()).getId();
    }

    static List<CandidateRequest> candidates(Long courseId, int count) {
        return IntStream.range(0, count)
                .mapToObj(day -> new CandidateRequest(courseId, START.plusDays(day)))
                .toList();
    }


    // 동시 요청 테스트는 실제로 커밋하므로, 다른 테스트에 영향을 주지 않게 만든 것만 지운다.
    void delete(Long userId, Long courseId) {
        String plan = "(select id from hiking_plan where host_id = " + userId + ")";
        jdbc.update("update hiking_plan set confirmed_candidate_id = null where host_id = ?", userId);
        jdbc.update("delete from hiking_vote where candidate_id in (select id from hiking_candidate where plan_id in " + plan + ")");
        jdbc.update("delete from hiking_candidate where plan_id in " + plan);
        jdbc.update("delete from hiking_participant where plan_id in " + plan);
        jdbc.update("delete from hiking_plan where host_id = ?", userId);
        Long mountainId = jdbc.queryForObject("select mountain_id from course where id = ?", Long.class, courseId);
        courses.deleteById(courseId);
        mountains.deleteById(mountainId);
        users.deleteById(userId);
    }
}
