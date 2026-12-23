package com.ecochallenge;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LOT 2/LOT 5 : applique les migrations Flyway sur une base MySQL ISOLÉE
 * (ecochallenge_flyway_test) et vérifie le schéma résultant.
 * Aucune base de production ou de démonstration n'est modifiée.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://localhost:3306/ecochallenge_flyway_test?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC",
        "spring.datasource.username=root",
        "spring.datasource.password=root",
        "spring.flyway.enabled=true",
        "spring.flyway.baseline-on-migrate=true",
        "spring.flyway.baseline-version=1",
        "spring.sql.init.mode=never",
        "app.jwt.secret=flyway-isolated-test-secret-key-1234567890",
        "app.upload-dir=./test-uploads"
})
class FlywayIsolatedIntegrationTest {

    @Autowired JdbcTemplate jdbc;

    @Test
    void migrationsCreateExpectedSchemaAndConstraints() {
        List<Integer> versions = jdbc.queryForList(
                "SELECT version FROM flyway_schema_history WHERE success=TRUE ORDER BY version", Integer.class);
        assertEquals(List.of(1, 2, 3, 4, 5, 6, 7, 8, 9), versions);

        for (String table : List.of("users", "participations", "point_transactions",
                "level_rules", "user_levels", "user_xp_transactions", "badges", "user_badges",
                "user_streaks", "impact_factors", "challenge_impact_config", "user_impact",
                "user_token_versions", "refresh_tokens", "revoked_access_tokens", "password_reset_tokens",
                "missions", "mission_progress", "reward_redemptions", "user_notification_preferences",
                "team_invitations", "challenge_media", "seasons", "season_rankings")) {
            Integer count = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name=?",
                    Integer.class, table);
            assertEquals(1, count, "Missing table: " + table);
        }

        assertEquals("VIEW", jdbc.queryForObject(
                "SELECT table_type FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='user_rewards'",
                String.class));

        Integer uniqueMembership = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.table_constraints WHERE table_schema=DATABASE() " +
                        "AND table_name='team_members' AND constraint_name='uq_team_members_user'",
                Integer.class);
        assertEquals(1, uniqueMembership);

        Integer impactFactors = jdbc.queryForObject("SELECT COUNT(*) FROM impact_factors", Integer.class);
        assertEquals(3, impactFactors);
    }
}
