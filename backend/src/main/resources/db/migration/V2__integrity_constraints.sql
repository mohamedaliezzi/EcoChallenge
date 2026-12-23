-- Non-destructive integrity improvements.
-- uq_team_members_user is already part of V1 / database/schema.sql; it is deliberately
-- not re-added here so that baselining an existing database remains safe.
-- Assumption: existing data already respects point consistency.
-- Add explicit check constraints when supported (MySQL 8.0.16+).
ALTER TABLE users
  ADD CONSTRAINT chk_users_points_non_negative CHECK (total_points >= 0);

ALTER TABLE rewards
  ADD CONSTRAINT chk_rewards_stock_non_negative CHECK (stock IS NULL OR stock >= 0);

ALTER TABLE user_rewards
  ADD CONSTRAINT chk_user_rewards_points_spent_non_negative CHECK (points_spent >= 0);

ALTER TABLE participations
  ADD CONSTRAINT chk_participations_points_non_negative CHECK (points_awarded >= 0);
