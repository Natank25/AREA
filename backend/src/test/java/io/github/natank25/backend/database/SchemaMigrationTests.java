package io.github.natank25.backend.database;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.TestcontainersConfiguration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("api")
@Import(TestcontainersConfiguration.class)
@Transactional
class SchemaMigrationTests {

    static final List<String> MODULE_SCHEMAS =
            List.of("auth", "catalog", "connections", "workflow", "hooks", "execution", "admin");

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void initialSchemaMigrationIsApplied() {
        Boolean success =
                jdbc.queryForObject("SELECT success FROM flyway_schema_history WHERE version = '2'", Boolean.class);

        assertThat(success).isTrue();
    }

    @Test
    void everyModuleHasItsSchemaAndGroupRole() {
        List<String> schemas = jdbc.queryForList(
                "SELECT schema_name FROM information_schema.schemata WHERE schema_name = ANY (?)",
                String.class,
                (Object) MODULE_SCHEMAS.toArray(String[]::new));
        List<String> roles = jdbc.queryForList(
                "SELECT rolname FROM pg_roles WHERE rolname LIKE '%\\_rw' AND NOT rolcanlogin", String.class);

        assertThat(schemas).containsExactlyInAnyOrderElementsOf(MODULE_SCHEMAS);
        assertThat(roles)
                .containsExactlyInAnyOrderElementsOf(
                        MODULE_SCHEMAS.stream().map(schema -> schema + "_rw").toList());
    }

    @Test
    void appRoleCanLogInAndIsMemberOfEveryGroupRoleButIsNotSuperuser() {
        Boolean canLogin =
                jdbc.queryForObject("SELECT rolcanlogin FROM pg_roles WHERE rolname = 'area_app'", Boolean.class);
        Boolean superuser =
                jdbc.queryForObject("SELECT rolsuper FROM pg_roles WHERE rolname = 'area_app'", Boolean.class);

        assertThat(canLogin).isTrue();
        assertThat(superuser).isFalse();
        for (String schema : MODULE_SCHEMAS) {
            assertThat(jdbc.queryForObject(
                            "SELECT pg_has_role('area_app', ?, 'MEMBER')", Boolean.class, schema + "_rw"))
                    .as("area_app is a member of %s_rw", schema)
                    .isTrue();
        }
    }

    @Test
    void groupRoleHasUsageOnlyOnItsOwnSchema() {
        assertThat(jdbc.queryForObject(
                        "SELECT has_schema_privilege('workflow_rw', 'workflow', 'USAGE')", Boolean.class))
                .isTrue();
        assertThat(jdbc.queryForObject("SELECT has_schema_privilege('workflow_rw', 'auth', 'USAGE')", Boolean.class))
                .isFalse();
    }
}
