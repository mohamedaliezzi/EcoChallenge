-- Extensions nécessaires au Web Admin et au site vitrine (cahier §5.1 et §6).
-- Migration NON destructive : colonnes facultatives et nouvelle table uniquement.

-- Ordre d'affichage des catégories : à valeur égale, l'ordre alphabétique reste appliqué.
ALTER TABLE categories
  ADD COLUMN sort_order INT NOT NULL DEFAULT 0;

-- Période de disponibilité et conditions d'une récompense (NULL = sans limite).
ALTER TABLE rewards
  ADD COLUMN available_from DATE NULL,
  ADD COLUMN available_until DATE NULL,
  ADD COLUMN conditions VARCHAR(500) NULL,
  ADD CONSTRAINT chk_rewards_window CHECK (available_from IS NULL OR available_until IS NULL OR available_until >= available_from);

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
