package org.example.todayup.mountain.initdata;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

// 초기 데이터는 서버를 도커로 띄울 때마다 다시 들어간다. 그래도 코스 번호는 그대로여야 한다.
// 실제 초기 데이터를 넣으면 다른 테스트의 데이터와 섞이므로 데이터베이스를 따로 띄운다.
@Testcontainers
@SpringBootTest
@DirtiesContext
class InitDataReloadTest {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("todayup")
            .withCopyFileToContainer(MountableFile.forHostPath(Path.of("..", "initdb")), "/workspace/initdb");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.driver-class-name", MYSQL::getDriverClassName);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void reloadingKeepsCourseIdsAndRefreshesValues() throws Exception {
        loadInitData();
        Map<String, Long> firstIds = courseIds();
        Map<String, Object> firstCounts = counts();
        assertThat(firstIds).hasSize(76);

        // 코스 번호를 저장한 다른 표가 있어도 다시 넣을 수 있어야 한다.
        jdbc.execute("CREATE TABLE course_reference (course_id BIGINT NOT NULL, FOREIGN KEY (course_id) REFERENCES course (id))");
        jdbc.execute("INSERT INTO course_reference SELECT id FROM course");
        jdbc.update("UPDATE course SET total_distance = 999, level = 'EASY' WHERE name = '백운대 코스'");

        loadInitData();

        assertThat(courseIds()).isEqualTo(firstIds);
        assertThat(counts()).isEqualTo(firstCounts);
        assertThat(jdbc.queryForMap("SELECT total_distance, level FROM course WHERE name = '백운대 코스'"))
                .containsEntry("total_distance", 2.0)
                .containsEntry("level", "MEDIUM");
    }

    private void loadInitData() throws Exception {
        ExecResult result = MYSQL.execInContainer("sh", "-c",
                "cd /workspace && MYSQL_PWD=" + MYSQL.getPassword()
                        + " mysql --default-character-set=utf8mb4 -uroot todayup < initdb/99_all.sql");
        assertThat(result.getExitCode()).as(result.getStderr()).isZero();
    }

    private Map<String, Long> courseIds() {
        return jdbc.queryForList("SELECT c.id, m.code, c.name FROM course c JOIN mountain m ON m.id = c.mountain_id")
                .stream()
                .collect(Collectors.toMap(
                        row -> row.get("code") + " " + row.get("name"),
                        row -> ((Number) row.get("id")).longValue()
                ));
    }

    private Map<String, Object> counts() {
        return jdbc.queryForMap("""
                SELECT (SELECT COUNT(*) FROM course_point) AS points,
                       (SELECT COUNT(*) FROM course_warning_region) AS warning_regions,
                       (SELECT COUNT(*) FROM grid) AS grids
                """);
    }
}
