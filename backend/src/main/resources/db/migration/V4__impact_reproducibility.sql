-- EcoChallenge 2.0 - LOT B : reproductibilité des calculs d'impact écologique.
-- Migration NON destructive : ajout de colonnes de snapshot et backfill des lignes existantes.
-- Chaque calcul conserve le facteur, sa valeur, sa version, sa source et son unité au moment du calcul.
-- Aucune colonne existante n'est supprimée ou modifiée, aucune donnée n'est perdue.

ALTER TABLE user_impact
  ADD COLUMN factor_code VARCHAR(60) NOT NULL DEFAULT 'UNKNOWN',
  ADD COLUMN factor_label VARCHAR(150) NOT NULL DEFAULT '',
  ADD COLUMN factor_unit VARCHAR(30) NOT NULL DEFAULT '',
  ADD COLUMN factor_value DECIMAL(12,4) NULL,
  ADD COLUMN factor_version INT NOT NULL DEFAULT 1,
  ADD COLUMN factor_source VARCHAR(300) NOT NULL DEFAULT 'NOT_DOCUMENTED',
  ADD INDEX idx_user_impact_user_date (user_id, calculated_at);

-- Backfill pour les calculs déjà enregistrés avant V4 (meilleure approximation disponible).
UPDATE user_impact ui
  JOIN impact_factors f ON f.id = ui.factor_id
  SET ui.factor_code = f.code,
      ui.factor_label = f.label,
      ui.factor_unit = f.unit,
      ui.factor_value = f.factor_value,
      ui.factor_version = f.version,
      ui.factor_source = f.source
  WHERE ui.factor_code = 'UNKNOWN';
