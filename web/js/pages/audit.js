(function () {
  const { html } = UI;
  const ACTIONS = {
    APPROVE_PARTICIPATION: 'Preuve approuvée', REJECT_PARTICIPATION: 'Preuve refusée', SUBMIT_PARTICIPATION: 'Preuve envoyée',
    CREATE_CHALLENGE: 'Défi créé', UPDATE_CHALLENGE: 'Défi modifié', DELETE_CHALLENGE: 'Défi supprimé', ARCHIVE_CHALLENGE: 'Défi archivé', UPDATE_CHALLENGE_IMPACT: 'Impact du défi modifié',
    CREATE_CATEGORY: 'Catégorie créée', UPDATE_CATEGORY: 'Catégorie modifiée', DELETE_CATEGORY: 'Catégorie supprimée',
    CREATE_REWARD: 'Récompense créée', UPDATE_REWARD: 'Récompense modifiée', DELETE_REWARD: 'Récompense supprimée', REDEEM_REWARD: 'Récompense échangée',
    UPDATE_ROLE: 'Rôle modifié', ENABLE_USER: 'Compte réactivé', DISABLE_USER: 'Compte désactivé', CHANGE_PASSWORD: 'Mot de passe changé', ADJUST_POINTS: 'Points ajoutés',
    UPDATE_IMPACT_FACTOR: 'Facteur d’impact modifié', CREATE_MISSION: 'Mission créée', ENABLE_MISSION: 'Mission activée', DISABLE_MISSION: 'Mission suspendue', CREATE_SEASON: 'Saison créée',
    TOKENS_INVALIDATED: 'Sessions fermées', REFRESH_TOKEN_ROTATED: 'Session prolongée', CREATE_TEAM: 'Équipe créée', JOIN_TEAM: 'Équipe rejointe', LEAVE_TEAM: 'Équipe quittée', DELETE_TEAM: 'Équipe supprimée', INVITE_TEAM: 'Invitation envoyée', ACCEPT_TEAM_INVITATION: 'Invitation acceptée', DECLINE_TEAM_INVITATION: 'Invitation déclinée',
    PASSWORD_RESET_REQUESTED: 'Réinitialisation demandée', PASSWORD_RESET_COMPLETED: 'Mot de passe réinitialisé',
    SEND_NOTIFICATION: 'Annonce envoyée', HANDLE_CONTACT: 'Message traité', REOPEN_CONTACT: 'Message rouvert', LOGOUT: 'Déconnexion', REFRESH_REUSE_DETECTED: 'Jeton réutilisé, session révoquée', SEED: 'Données de démonstration'
  };
  const SENSITIVE = /ROLE|DISABLE|DELETE|PASSWORD|REUSE|ADJUST|REVOK/;
  Pages.audit = {
    title: 'Audit et sécurité',
    render(el) {
      UI.table(el, {
        label: 'Journal d’audit', filters: [{ name: 'q', search: 'Auteur, action ou détail' }, { name: 'entity', label: 'Domaine', options: [['USER', 'Comptes'], ['PARTICIPATION', 'Participations'], ['CHALLENGE', 'Défis'], ['CATEGORY', 'Catégories'], ['REWARD', 'Récompenses'], ['TEAM', 'Équipes'], ['MISSION', 'Missions'], ['IMPACT_FACTOR', 'Impact'], ['NOTIFICATION', 'Annonces']] }],
        fetch: p => Api.get('/api/v1/admin/audit', Object.assign(p, { limit: 1000 })), sort: 'created_at,desc',
        empty: ['Journal vide', 'Chaque action d’administration sera tracée ici.'],
        columns: [
          { label: 'Action', sort: 'action', className: 'main', cell: a => html`<strong>${ACTIONS[a.action] || a.action.replace(/_/g, ' ').toLowerCase()}</strong><small>${a.details || ''}</small>` },
          { label: 'Auteur', cell: a => a.actor_name || 'Système' }, { label: 'Date', sort: 'created_at', cell: a => UI.dateTime(a.created_at) },
          { label: 'Niveau', cell: a => SENSITIVE.test(a.action) ? UI.tag('Sensible', 'warn', 'triangle-alert') : UI.tag('Courant') }
        ]
      });
    }
  };
})();
