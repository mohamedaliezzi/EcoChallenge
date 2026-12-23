-- LOT I : extensions P2 justifiées par le cahier des charges (§8.1, §14.2)
-- et arbitrage reward_redemptions / user_rewards sans double écriture.

-- 1. Arbitrage : une seule table physique pour le suivi des échanges.
--    reward_redemptions est la table canonique demandée par le cahier (§8.1, P1) ;
--    user_rewards devient une vue de compatibilité pour les requêtes historiques.
--    Aucune donnée n'est dupliquée : une seule ligne par échange.
RENAME TABLE user_rewards TO reward_redemptions;

CREATE OR REPLACE VIEW user_rewards AS
  SELECT id, user_id, reward_id, points_spent, status, created_at
  FROM reward_redemptions;

-- 2. Préférences de notification et consentement push (prérequis uniquement).
--    §14.2 : la livraison push est une phase ultérieure ; aucun envoi fictif n'est effectué.
CREATE TABLE IF NOT EXISTS user_notification_preferences (
  user_id BIGINT PRIMARY KEY,
  in_app_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  push_enabled BOOLEAN NOT NULL DEFAULT FALSE,
  email_enabled BOOLEAN NOT NULL DEFAULT FALSE,
  push_consent_at TIMESTAMP NULL,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_notif_pref_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

INSERT IGNORE INTO user_notification_preferences(user_id, in_app_enabled, push_enabled, email_enabled, push_consent_at)
SELECT id, TRUE, FALSE, FALSE, NULL FROM users;

-- 3. Invitations d'équipe et statuts (§8.1, P1).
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

-- 4. Galerie et ressources des défis (§8.1, P2).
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

-- 5. Saisons et classements saisonniers (§8.1, P2).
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
