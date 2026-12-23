-- EcoChallenge 2.0 - LOT D : missions temporaires et progression calculée côté serveur.
-- Migration NON destructive : uniquement CREATE TABLE IF NOT EXISTS et index.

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
