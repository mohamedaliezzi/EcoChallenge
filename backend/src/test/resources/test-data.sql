SET FOREIGN_KEY_CHECKS=0;
TRUNCATE TABLE season_rankings;
TRUNCATE TABLE seasons;
TRUNCATE TABLE challenge_media;
TRUNCATE TABLE team_invitations;
TRUNCATE TABLE user_notification_preferences;
TRUNCATE TABLE mission_progress;
TRUNCATE TABLE missions;
TRUNCATE TABLE password_reset_tokens;
TRUNCATE TABLE revoked_access_tokens;
TRUNCATE TABLE refresh_tokens;
TRUNCATE TABLE user_token_versions;
TRUNCATE TABLE user_impact;
TRUNCATE TABLE challenge_impact_config;
TRUNCATE TABLE impact_factors;
TRUNCATE TABLE user_badges;
TRUNCATE TABLE badges;
TRUNCATE TABLE user_streaks;
TRUNCATE TABLE user_xp_transactions;
TRUNCATE TABLE user_levels;
TRUNCATE TABLE level_rules;
TRUNCATE TABLE point_transactions;
TRUNCATE TABLE participation_reviews;
TRUNCATE TABLE participation_media;
TRUNCATE TABLE participations;
TRUNCATE TABLE reward_redemptions;
TRUNCATE TABLE favorites;
TRUNCATE TABLE team_members;
TRUNCATE TABLE teams;
TRUNCATE TABLE notifications;
TRUNCATE TABLE audit_logs;
TRUNCATE TABLE challenges;
TRUNCATE TABLE categories;
TRUNCATE TABLE user_roles;
TRUNCATE TABLE rewards;
TRUNCATE TABLE users;
TRUNCATE TABLE roles;
SET FOREIGN_KEY_CHECKS=1;
-- EcoChallenge 2.0 seed data (idempotent-ish: run after schema.sql which drops DB)
SET @pw = '$2a$10$rFJAfhBGVcMXamkAy5pzvuDYiXN8tm2NW.3uwGVEr1z56njVRjsHi';
INSERT INTO roles (name) VALUES ('PARTICIPANT'), ('MODERATOR'), ('ADMIN');
INSERT INTO users (full_name, email, password_hash, bio, city, total_points) VALUES
('Admin Eco', 'admin@ecochallenge.local', @pw, 'Administrateur de la plateforme', 'Tunis', 0),
('Mouna Mod', 'moderator@ecochallenge.local', @pw, 'Moderatrice EcoChallenge', 'Sousse', 0),
('Ali Participant', 'ali@ecochallenge.local', @pw, 'Etudiant engage pour la planete', 'Tunis', 130),
('Sara Participant', 'sara@ecochallenge.local', @pw, 'Passionnee de zero dechet', 'Sfax', 50),
('Youssef Participant', 'youssef@ecochallenge.local', @pw, 'Fan de velo et recyclage', 'Ariana', 60);
INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u JOIN roles r ON r.name='ADMIN' WHERE u.email='admin@ecochallenge.local';
INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u JOIN roles r ON r.name='MODERATOR' WHERE u.email='moderator@ecochallenge.local';
INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u JOIN roles r ON r.name='PARTICIPANT' WHERE u.email IN ('admin@ecochallenge.local','moderator@ecochallenge.local','ali@ecochallenge.local','sara@ecochallenge.local','youssef@ecochallenge.local');
INSERT INTO categories (name, description, icon) VALUES
('Recyclage', 'Trier et recycler les dechets', 'recycle'),
('Energie', 'Reduire la consommation d energie', 'bolt'),
('Transport', 'Mobilite douce et responsable', 'bike'),
('Eau', 'Preserver la ressource en eau', 'water'),
('Zero Dechet', 'Reduire les dechets du quotidien', 'leaf');
INSERT INTO challenges (category_id, created_by, title, description, instructions, image_url, points, difficulty, start_date, end_date, status) VALUES
(1, 1, 'Tri selectif a la maison', 'Mets en place un tri selectif chez toi.', 'Prends une photo de tes bacs de tri clairement identifies.', NULL, 50, 'EASY', '2026-01-01', '2026-12-31', 'ACTIVE'),
(3, 1, 'Aller au travail a velo', 'Remplace la voiture par le velo pour un trajet.', 'Photo de ton velo sur le trajet ou attestation.', NULL, 80, 'MEDIUM', '2026-01-01', '2026-12-31', 'ACTIVE'),
(5, 1, 'Sac reutilisable au marche', 'Utilise un sac reutilisable pour tes courses.', 'Photo de ton sac reutilisable au marche/magasin.', NULL, 30, 'EASY', '2026-01-01', '2026-12-31', 'ACTIVE'),
(2, 1, 'Eteindre les appareils en veille', 'Reduis la consommation des appareils en veille pendant une semaine.', 'Photo de ta multiprise eteinte ou capture de compteur.', NULL, 60, 'MEDIUM', '2026-01-01', '2026-12-31', 'ACTIVE'),
(4, 1, 'Douche de 5 minutes', 'Reduis ta consommation d eau en prenant une douche courte.', 'Photo du minuteur ou description detaillee.', NULL, 40, 'EASY', '2026-01-01', '2026-12-31', 'ACTIVE');
INSERT INTO participations (challenge_id, user_id, description, status, points_awarded, submitted_at, reviewed_at, reviewed_by) VALUES
(1, 3, 'J ai installe 3 bacs de tri.', 'APPROVED', 50, '2026-04-01 10:00:00', '2026-04-02 09:00:00', 2),
(3, 3, 'Trajet domicile-campus a velo.', 'APPROVED', 80, '2026-04-05 08:30:00', '2026-04-06 09:00:00', 2),
(1, 4, 'Tri mis en place dans ma cuisine.', 'APPROVED', 50, '2026-04-03 12:00:00', '2026-04-04 09:00:00', 2),
(5, 4, 'Courses avec sac en tissu.', 'PENDING', 0, '2026-04-20 12:00:00', NULL, NULL),
(2, 5, 'Multiprise avec interrupteur.', 'APPROVED', 60, '2026-04-07 18:00:00', '2026-04-08 09:00:00', 2),
(4, 5, 'Douche chrono 5 min.', 'REJECTED', 0, '2026-04-09 07:00:00', '2026-04-10 09:00:00', 2);
INSERT INTO participation_media (participation_id, file_name, file_path, file_type, file_size) VALUES
(1, 'tri-ali.jpg', 'seed/tri-ali.jpg', 'image/jpeg', 12345),
(2, 'velo-ali.jpg', 'seed/velo-ali.jpg', 'image/jpeg', 12345),
(3, 'tri-sara.jpg', 'seed/tri-sara.jpg', 'image/jpeg', 12345),
(5, 'veille-youssef.jpg', 'seed/veille-youssef.jpg', 'image/jpeg', 12345);
INSERT INTO participation_reviews (participation_id, reviewer_id, decision, comment) VALUES
(1, 2, 'APPROVED', 'Preuve claire, bravo.'),
(2, 2, 'APPROVED', 'Trajet valide.'),
(3, 2, 'APPROVED', 'Bien fait.'),
(5, 2, 'APPROVED', 'Bonne initiative.'),
(6, 2, 'REJECTED', 'Preuve insuffisante.');
INSERT INTO point_transactions (user_id, participation_id, amount, type, reference, description) VALUES
(3, 1, 50, 'EARN', 'PARTICIPATION:1:APPROVE', 'Tri selectif'),
(3, 2, 80, 'EARN', 'PARTICIPATION:2:APPROVE', 'Velo'),
(4, 3, 50, 'EARN', 'PARTICIPATION:3:APPROVE', 'Tri selectif'),
(5, 5, 60, 'EARN', 'PARTICIPATION:5:APPROVE', 'Veille');
INSERT INTO rewards (name, description, points_cost, stock, active) VALUES
('Gourde reutilisable', 'Une gourde eco-responsable', 100, 50, TRUE),
('Tote bag EcoChallenge', 'Sac en tissu recycle', 60, 100, TRUE),
('Bon d achat bio 10dt', 'Bon chez un partenaire bio', 200, 20, TRUE);
INSERT INTO teams (name, description, owner_id) VALUES
('Green Titans', 'Equipe des etudiants eco-responsables', 3),
('Eco Warriors', 'Pour un campus plus vert', 4);
INSERT INTO team_members (team_id, user_id, role) VALUES
(1, 3, 'OWNER'), (1, 5, 'MEMBER'), (2, 4, 'OWNER');
INSERT INTO favorites (user_id, challenge_id) VALUES (3, 3), (3, 5), (4, 1);
INSERT INTO notifications (user_id, type, title, message, link, is_read) VALUES
(3, 'PARTICIPATION_APPROVED', 'Participation approuvee', 'Votre participation au defi "Tri selectif a la maison" a ete approuvee. +50 points.', '/participations/1', TRUE),
(3, 'PARTICIPATION_APPROVED', 'Participation approuvee', 'Votre participation au defi "Aller au travail a velo" a ete approuvee. +80 points.', '/participations/2', TRUE),
(5, 'PARTICIPATION_REJECTED', 'Participation refusee', 'Votre participation au defi "Douche de 5 minutes" a ete refusee.', '/participations/6', FALSE);
INSERT INTO audit_logs (actor_id, action, entity_type, entity_id, details) VALUES
(1, 'SEED', 'SYSTEM', NULL, 'Initial demo data loaded'),
(2, 'APPROVE_PARTICIPATION', 'PARTICIPATION', 1, 'Approved'),
(2, 'APPROVE_PARTICIPATION', 'PARTICIPATION', 2, 'Approved'),
(2, 'REJECT_PARTICIPATION', 'PARTICIPATION', 6, 'Rejected');
INSERT INTO level_rules (level, xp_required, title) VALUES
(1, 0, 'Graine'), (2, 100, 'Pousse'), (3, 300, 'Jeune arbre'),
(4, 600, 'Bosquet'), (5, 1000, 'Gardien de la foret');
INSERT INTO badges (code, name, description, icon, criteria_type, criteria_value) VALUES
('FIRST_PARTICIPATION', 'Premier geste', 'Premiere participation approuvee', 'leaf', 'APPROVED_COUNT', 1),
('FIVE_PARTICIPATIONS', 'Cinq gestes', 'Cinq participations approuvees', 'sprout', 'APPROVED_COUNT', 5),
('POINTS_500', 'Eco engage', '500 points cumules', 'star', 'POINTS', 500),
('LEVEL_3', 'Jeune arbre', 'Atteindre le niveau 3', 'tree', 'LEVEL', 3);
INSERT INTO impact_factors (code, label, unit, source) VALUES
('BIKE_KM', 'Emissions evitees par trajet a velo', 'kgCO2e/km', 'NOT_DOCUMENTED'),
('WATER_LITRE', 'Eau economisee', 'L', 'NOT_DOCUMENTED'),
('WASTE_KG', 'Dechets evites', 'kg', 'NOT_DOCUMENTED');
SELECT 'SEED_OK' as result;