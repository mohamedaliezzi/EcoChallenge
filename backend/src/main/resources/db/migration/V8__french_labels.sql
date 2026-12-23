-- Accents des libellés de référence créés en V3 et affichés tels quels dans les applications.
-- Seuls les textes d'origine sont corrigés : un libellé déjà modifié par un administrateur est conservé.

UPDATE level_rules SET title = 'Gardien de la forêt' WHERE level = 5 AND BINARY title = 'Gardien de la foret';

UPDATE badges SET description = 'Première participation approuvée'
  WHERE code = 'FIRST_PARTICIPATION' AND BINARY description = 'Premiere participation approuvee';
UPDATE badges SET description = 'Cinq participations approuvées'
  WHERE code = 'FIVE_PARTICIPATIONS' AND BINARY description = 'Cinq participations approuvees';
UPDATE badges SET name = 'Éco-engagé' WHERE code = 'POINTS_500' AND BINARY name = 'Eco engage';
UPDATE badges SET description = '500 points cumulés'
  WHERE code = 'POINTS_500' AND BINARY description = '500 points cumules';

UPDATE impact_factors SET label = 'Émissions évitées par trajet à vélo'
  WHERE code = 'BIKE_KM' AND BINARY label = 'Emissions evitees par trajet a velo';
UPDATE impact_factors SET label = 'Eau économisée'
  WHERE code = 'WATER_LITRE' AND BINARY label = 'Eau economisee';
UPDATE impact_factors SET label = 'Déchets évités'
  WHERE code = 'WASTE_KG' AND BINARY label = 'Dechets evites';

-- Libellé recopié dans l'historique : la valeur, le facteur, la version et la source restent inchangés.
UPDATE user_impact SET factor_label = 'Émissions évitées par trajet à vélo'
  WHERE BINARY factor_label = 'Emissions evitees par trajet a velo';
UPDATE user_impact SET factor_label = 'Eau économisée' WHERE BINARY factor_label = 'Eau economisee';
UPDATE user_impact SET factor_label = 'Déchets évités' WHERE BINARY factor_label = 'Dechets evites';
