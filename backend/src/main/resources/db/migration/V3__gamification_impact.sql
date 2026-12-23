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

CREATE TABLE IF NOT EXISTS user_impact (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  participation_id BIGINT NOT NULL,
  factor_id BIGINT NOT NULL,
  quantity DECIMAL(12,3) NOT NULL,
  value DECIMAL(14,4) NOT NULL,
  calculated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uq_user_impact_participation_factor UNIQUE (participation_id, factor_id),
  CONSTRAINT fk_user_impact_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_user_impact_participation FOREIGN KEY (participation_id) REFERENCES participations(id) ON DELETE CASCADE,
  CONSTRAINT fk_user_impact_factor FOREIGN KEY (factor_id) REFERENCES impact_factors(id) ON DELETE RESTRICT
) ENGINE=InnoDB;
