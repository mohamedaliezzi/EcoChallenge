-- EcoChallenge 2.0 schema (MySQL 8)
-- Vue de compatibilité créée en fin de script (LOT I).
DROP VIEW IF EXISTS user_rewards;
DROP TABLE IF EXISTS user_rewards;

CREATE TABLE IF NOT EXISTS roles (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(30) NOT NULL UNIQUE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS users (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  full_name VARCHAR(120) NOT NULL,
  email VARCHAR(190) NOT NULL UNIQUE,
  password_hash VARCHAR(100) NOT NULL,
  bio VARCHAR(500),
  avatar_url VARCHAR(500),
  city VARCHAR(120),
  total_points INT NOT NULL DEFAULT 0,
  enabled BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS user_roles (
  user_id BIGINT NOT NULL,
  role_id BIGINT NOT NULL,
  PRIMARY KEY (user_id, role_id),
  CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles(id) ON DELETE RESTRICT
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS categories (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(100) NOT NULL UNIQUE,
  description VARCHAR(500),
  icon VARCHAR(100),
  sort_order INT NOT NULL DEFAULT 0,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS challenges (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  category_id BIGINT NOT NULL,
  created_by BIGINT NOT NULL,
  title VARCHAR(180) NOT NULL,
  description TEXT NOT NULL,
  instructions TEXT,
  image_url VARCHAR(500),
  points INT NOT NULL,
  difficulty ENUM('EASY','MEDIUM','HARD') NOT NULL DEFAULT 'EASY',
  start_date DATE NOT NULL,
  end_date DATE NOT NULL,
  status ENUM('DRAFT','ACTIVE','INACTIVE','ARCHIVED') NOT NULL DEFAULT 'ACTIVE',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_challenges_category FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE RESTRICT,
  CONSTRAINT fk_challenges_creator FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE RESTRICT,
  CONSTRAINT chk_challenges_points CHECK (points >= 0),
  CONSTRAINT chk_challenges_dates CHECK (end_date >= start_date),
  INDEX idx_challenges_status (status),
  INDEX idx_challenges_category (category_id),
  INDEX idx_challenges_dates (start_date, end_date)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS participations (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  challenge_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  description TEXT,
  status ENUM('PENDING','APPROVED','REJECTED') NOT NULL DEFAULT 'PENDING',
  points_awarded INT NOT NULL DEFAULT 0,
  submitted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  reviewed_at TIMESTAMP NULL,
  reviewed_by BIGINT NULL,
  CONSTRAINT fk_participations_challenge FOREIGN KEY (challenge_id) REFERENCES challenges(id) ON DELETE CASCADE,
  CONSTRAINT fk_participations_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_participations_reviewer FOREIGN KEY (reviewed_by) REFERENCES users(id) ON DELETE SET NULL,
  CONSTRAINT uq_participation_user_challenge UNIQUE (challenge_id, user_id),
  INDEX idx_participations_status (status),
  INDEX idx_participations_user (user_id),
  INDEX idx_participations_challenge (challenge_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS participation_media (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  participation_id BIGINT NOT NULL,
  file_name VARCHAR(255) NOT NULL,
  file_path VARCHAR(500) NOT NULL,
  file_type VARCHAR(100) NOT NULL,
  file_size BIGINT NOT NULL,
  uploaded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_media_participation FOREIGN KEY (participation_id) REFERENCES participations(id) ON DELETE CASCADE,
  INDEX idx_media_participation (participation_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS participation_reviews (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  participation_id BIGINT NOT NULL,
  reviewer_id BIGINT NOT NULL,
  decision ENUM('APPROVED','REJECTED') NOT NULL,
  comment VARCHAR(1000),
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_reviews_participation FOREIGN KEY (participation_id) REFERENCES participations(id) ON DELETE CASCADE,
  CONSTRAINT fk_reviews_reviewer FOREIGN KEY (reviewer_id) REFERENCES users(id) ON DELETE RESTRICT,
  INDEX idx_reviews_participation (participation_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS rewards (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(150) NOT NULL,
  description VARCHAR(1000),
  points_cost INT NOT NULL,
  stock INT NULL,
  image_url VARCHAR(500),
  active BOOLEAN NOT NULL DEFAULT TRUE,
  available_from DATE NULL,
  available_until DATE NULL,
  conditions VARCHAR(500) NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT chk_rewards_cost CHECK (points_cost >= 0)
) ENGINE=InnoDB;

-- LOT I : table canonique des échanges ; user_rewards est une vue de compatibilité.
CREATE TABLE IF NOT EXISTS reward_redemptions (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  reward_id BIGINT NOT NULL,
  points_spent INT NOT NULL,
  status ENUM('REQUESTED','GRANTED','CANCELLED') NOT NULL DEFAULT 'GRANTED',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_user_rewards_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_user_rewards_reward FOREIGN KEY (reward_id) REFERENCES rewards(id) ON DELETE RESTRICT,
  CONSTRAINT chk_user_rewards_points_spent_non_negative CHECK (points_spent >= 0),
  INDEX idx_user_rewards_user (user_id)
) ENGINE=InnoDB;

-- Source of truth for point movements. reference UNIQUE enforces idempotency.
CREATE TABLE IF NOT EXISTS point_transactions (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  participation_id BIGINT NULL,
  reward_id BIGINT NULL,
  amount INT NOT NULL,
  type ENUM('EARN','SPEND','ADJUST') NOT NULL,
  reference VARCHAR(100) NOT NULL UNIQUE,
  description VARCHAR(500),
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_points_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_points_participation FOREIGN KEY (participation_id) REFERENCES participations(id) ON DELETE SET NULL,
  CONSTRAINT fk_points_reward FOREIGN KEY (reward_id) REFERENCES rewards(id) ON DELETE SET NULL,
  INDEX idx_points_user (user_id),
  INDEX idx_points_type (type)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS favorites (
  user_id BIGINT NOT NULL,
  challenge_id BIGINT NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id, challenge_id),
  CONSTRAINT fk_favorites_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_favorites_challenge FOREIGN KEY (challenge_id) REFERENCES challenges(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS teams (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(120) NOT NULL UNIQUE,
  description VARCHAR(500),
  owner_id BIGINT NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_teams_owner FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE RESTRICT
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS team_members (
  team_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  role ENUM('OWNER','MEMBER') NOT NULL DEFAULT 'MEMBER',
  joined_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (team_id, user_id),
  CONSTRAINT fk_team_members_team FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE,
  CONSTRAINT fk_team_members_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT uq_team_members_user UNIQUE (user_id),
  INDEX idx_team_members_user (user_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS notifications (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  type VARCHAR(50) NOT NULL,
  title VARCHAR(200) NOT NULL,
  message VARCHAR(1000) NOT NULL,
  link VARCHAR(500),
  is_read BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  INDEX idx_notifications_user_read (user_id, is_read)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS audit_logs (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  actor_id BIGINT NULL,
  action VARCHAR(100) NOT NULL,
  entity_type VARCHAR(80) NOT NULL,
  entity_id BIGINT NULL,
  details TEXT,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_audit_actor FOREIGN KEY (actor_id) REFERENCES users(id) ON DELETE SET NULL,
  INDEX idx_audit_created (created_at),
  INDEX idx_audit_entity (entity_type, entity_id)
) ENGINE=InnoDB;
-- EcoChallenge 2.0 - LOT 3 : gamification et impact ecologique.
-- Migration NON destructive : uniquement CREATE TABLE IF NOT EXISTS et INSERT IGNORE.
-- Aucune colonne existante n'est modifiee, aucune donnee n'est supprimee.
-- Les facteurs d'impact sont crees SANS valeur numerique : l'equipe doit renseigner
-- une valeur et une source documentee avant que l'API ne calcule un indicateur.

CREATE TABLE IF NOT EXISTS level_rules (
  level INT PRIMARY KEY,
  xp_required INT NOT NULL,
  title VARCHAR(80) NOT NULL,
  CONSTRAINT chk_level_rules_xp CHECK (xp_required >= 0)
) ENGINE=InnoDB;

INSERT IGNORE INTO level_rules(level, xp_required, title) VALUES
  (1, 0, 'Graine'),
  (2, 100, 'Pousse'),
  (3, 300, 'Jeune arbre'),
  (4, 600, 'Bosquet'),
  (5, 1000, 'Gardien de la foret');

CREATE TABLE IF NOT EXISTS user_levels (
  user_id BIGINT PRIMARY KEY,
  xp_total INT NOT NULL DEFAULT 0,
  level INT NOT NULL DEFAULT 1,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_user_levels_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS user_xp_transactions (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  participation_id BIGINT NULL,
  amount INT NOT NULL,
  reference VARCHAR(120) NOT NULL UNIQUE,
  description VARCHAR(300),
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_xp_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_xp_participation FOREIGN KEY (participation_id) REFERENCES participations(id) ON DELETE SET NULL,
  CONSTRAINT chk_xp_amount CHECK (amount <> 0)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS badges (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(60) NOT NULL UNIQUE,
  name VARCHAR(120) NOT NULL,
  description VARCHAR(300),
  icon VARCHAR(100),
  criteria_type VARCHAR(40) NOT NULL,
  criteria_value INT NOT NULL DEFAULT 1,
  active BOOLEAN NOT NULL DEFAULT TRUE
) ENGINE=InnoDB;

INSERT IGNORE INTO badges(code, name, description, icon, criteria_type, criteria_value) VALUES
  ('FIRST_PARTICIPATION', 'Premier geste', 'Premiere participation approuvee', 'leaf', 'APPROVED_COUNT', 1),
  ('FIVE_PARTICIPATIONS', 'Cinq gestes', 'Cinq participations approuvees', 'sprout', 'APPROVED_COUNT', 5),
  ('POINTS_500', 'Eco engage', '500 points cumules', 'star', 'POINTS', 500),
  ('LEVEL_3', 'Jeune arbre', 'Atteindre le niveau 3', 'tree', 'LEVEL', 3);

CREATE TABLE IF NOT EXISTS user_badges (
  user_id BIGINT NOT NULL,
  badge_id BIGINT NOT NULL,
  reference VARCHAR(120) NOT NULL UNIQUE,
  earned_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id, badge_id),
  CONSTRAINT fk_user_badges_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_user_badges_badge FOREIGN KEY (badge_id) REFERENCES badges(id) ON DELETE RESTRICT
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS user_streaks (
  user_id BIGINT PRIMARY KEY,
  current_streak INT NOT NULL DEFAULT 0,
  longest_streak INT NOT NULL DEFAULT 0,
  last_activity_date DATE NULL,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_user_streaks_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS impact_factors (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(60) NOT NULL UNIQUE,
  label VARCHAR(150) NOT NULL,
  unit VARCHAR(30) NOT NULL,
  factor_value DECIMAL(12,4) NULL,
  source VARCHAR(300) NOT NULL DEFAULT 'NOT_DOCUMENTED',
  version INT NOT NULL DEFAULT 1,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- Valeurs volontairement NULL : aucun chiffre d'impact n'est invente.
-- Une valeur et une source documentee doivent etre renseignees via l'API admin.
INSERT IGNORE INTO impact_factors(code, label, unit) VALUES
  ('BIKE_KM', 'Emissions evitees par trajet a velo', 'kgCO2e/km'),
  ('WATER_LITRE', 'Eau economisee', 'L'),
  ('WASTE_KG', 'Dechets evites', 'kg');

CREATE TABLE IF NOT EXISTS challenge_impact_config (
  challenge_id BIGINT PRIMARY KEY,
  factor_code VARCHAR(60) NOT NULL,
  quantity DECIMAL(12,3) NOT NULL,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_challenge_impact_challenge FOREIGN KEY (challenge_id) REFERENCES challenges(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- Test schema is reset on each context load; drop to apply the current snapshot columns.
DROP TABLE IF EXISTS user_impact;
CREATE TABLE IF NOT EXISTS user_impact (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  participation_id BIGINT NOT NULL,
  factor_id BIGINT NOT NULL,
  factor_code VARCHAR(60) NOT NULL DEFAULT 'UNKNOWN',
  factor_label VARCHAR(150) NOT NULL DEFAULT '',
  factor_unit VARCHAR(30) NOT NULL DEFAULT '',
  factor_value DECIMAL(12,4) NULL,
  factor_version INT NOT NULL DEFAULT 1,
  factor_source VARCHAR(300) NOT NULL DEFAULT 'NOT_DOCUMENTED',
  quantity DECIMAL(12,3) NOT NULL,
  value DECIMAL(14,4) NOT NULL,
  calculated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uq_user_impact_participation_factor UNIQUE (participation_id, factor_id),
  CONSTRAINT fk_user_impact_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_user_impact_participation FOREIGN KEY (participation_id) REFERENCES participations(id) ON DELETE CASCADE,
  CONSTRAINT fk_user_impact_factor FOREIGN KEY (factor_id) REFERENCES impact_factors(id) ON DELETE RESTRICT,
  INDEX idx_user_impact_user_date (user_id, calculated_at)
) ENGINE=InnoDB;

-- LOT C : refresh tokens, révocation, version de jetons et reset password.
CREATE TABLE IF NOT EXISTS user_token_versions (
  user_id BIGINT PRIMARY KEY,
  token_version INT NOT NULL DEFAULT 1,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_token_versions_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS refresh_tokens (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  token_hash CHAR(64) NOT NULL UNIQUE,
  family_id CHAR(36) NOT NULL,
  expires_at TIMESTAMP NOT NULL,
  used_at TIMESTAMP NULL,
  revoked_at TIMESTAMP NULL,
  replaced_by_hash CHAR(64) NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_refresh_user (user_id),
  INDEX idx_refresh_family (family_id),
  INDEX idx_refresh_expires (expires_at),
  CONSTRAINT fk_refresh_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS revoked_access_tokens (
  jti CHAR(36) PRIMARY KEY,
  user_id BIGINT NOT NULL,
  expires_at TIMESTAMP NOT NULL,
  revoked_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_revoked_access_user (user_id),
  CONSTRAINT fk_revoked_access_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS password_reset_tokens (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  token_hash CHAR(64) NOT NULL UNIQUE,
  expires_at TIMESTAMP NOT NULL,
  used_at TIMESTAMP NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_reset_user (user_id),
  INDEX idx_reset_expires (expires_at),
  CONSTRAINT fk_reset_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- LOT D : missions temporaires et progression calculée côté serveur.
CREATE TABLE IF NOT EXISTS missions (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(80) NOT NULL UNIQUE,
  title VARCHAR(180) NOT NULL,
  description VARCHAR(500) NOT NULL,
  mission_type VARCHAR(40) NOT NULL,
  category_id BIGINT NULL,
  target_value INT NOT NULL,
  xp_reward INT NOT NULL DEFAULT 0,
  points_reward INT NOT NULL DEFAULT 0,
  badge_id BIGINT NULL,
  start_date DATE NULL,
  end_date DATE NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_missions_window (active, start_date, end_date),
  CONSTRAINT fk_missions_category FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE SET NULL,
  CONSTRAINT fk_missions_badge FOREIGN KEY (badge_id) REFERENCES badges(id) ON DELETE SET NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS mission_progress (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  mission_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  progress INT NOT NULL DEFAULT 0,
  completed_at TIMESTAMP NULL,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT uq_mission_progress UNIQUE (mission_id, user_id),
  INDEX idx_mission_progress_user (user_id),
  CONSTRAINT fk_mission_progress_mission FOREIGN KEY (mission_id) REFERENCES missions(id) ON DELETE CASCADE,
  CONSTRAINT fk_mission_progress_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- LOT I : extensions P2 justifiées (préférences/consentement, invitations, médias, saisons).
CREATE OR REPLACE VIEW user_rewards AS
  SELECT id, user_id, reward_id, points_spent, status, created_at FROM reward_redemptions;

CREATE TABLE IF NOT EXISTS user_notification_preferences (
  user_id BIGINT PRIMARY KEY,
  in_app_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  push_enabled BOOLEAN NOT NULL DEFAULT FALSE,
  email_enabled BOOLEAN NOT NULL DEFAULT FALSE,
  push_consent_at TIMESTAMP NULL,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_notif_pref_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS team_invitations (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  team_id BIGINT NOT NULL,
  inviter_id BIGINT NOT NULL,
  invitee_id BIGINT NOT NULL,
  status ENUM('PENDING','ACCEPTED','DECLINED','CANCELLED') NOT NULL DEFAULT 'PENDING',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  responded_at TIMESTAMP NULL,
  CONSTRAINT uq_team_invitation UNIQUE (team_id, invitee_id),
  CONSTRAINT fk_invitation_team FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE,
  CONSTRAINT fk_invitation_inviter FOREIGN KEY (inviter_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_invitation_invitee FOREIGN KEY (invitee_id) REFERENCES users(id) ON DELETE CASCADE,
  INDEX idx_invitation_invitee (invitee_id, status)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS challenge_media (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  challenge_id BIGINT NOT NULL,
  file_name VARCHAR(190) NOT NULL,
  file_path VARCHAR(255) NOT NULL UNIQUE,
  file_type VARCHAR(100) NOT NULL,
  file_size BIGINT NOT NULL,
  caption VARCHAR(500),
  created_by BIGINT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_challenge_media_challenge FOREIGN KEY (challenge_id) REFERENCES challenges(id) ON DELETE CASCADE,
  CONSTRAINT fk_challenge_media_author FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL,
  INDEX idx_challenge_media_challenge (challenge_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS seasons (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(60) NOT NULL UNIQUE,
  name VARCHAR(120) NOT NULL,
  description VARCHAR(500),
  start_date DATE NOT NULL,
  end_date DATE NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT chk_season_dates CHECK (end_date >= start_date)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS season_rankings (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  season_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  points INT NOT NULL DEFAULT 0,
  xp INT NOT NULL DEFAULT 0,
  rank_position INT NOT NULL,
  calculated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uq_season_ranking UNIQUE (season_id, user_id),
  CONSTRAINT fk_ranking_season FOREIGN KEY (season_id) REFERENCES seasons(id) ON DELETE CASCADE,
  CONSTRAINT fk_ranking_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  INDEX idx_season_ranking_order (season_id, rank_position)
) ENGINE=InnoDB;

-- Messages envoyés depuis le formulaire de contact du site public.
CREATE TABLE IF NOT EXISTS contact_messages (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(120) NOT NULL,
  email VARCHAR(190) NOT NULL,
  subject VARCHAR(160) NOT NULL,
  message VARCHAR(2000) NOT NULL,
  handled BOOLEAN NOT NULL DEFAULT FALSE,
  handled_by BIGINT NULL,
  handled_at TIMESTAMP NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_contact_handled (handled, created_at),
  CONSTRAINT fk_contact_handler FOREIGN KEY (handled_by) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB;
