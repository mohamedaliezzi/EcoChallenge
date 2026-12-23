// Adresse de l'API. Par défaut : le port 8080 de la machine qui sert cette page.
// En production, remplacez la valeur par l'adresse HTTPS publique de l'API.
window.ECO_API_BASE = window.ECO_API_BASE || 'http://' + (location.hostname || 'localhost') + ':8080';
// Adresse de l’espace d’administration, utilisée quand un modérateur se connecte sur le site.
window.ECO_ADMIN_URL = window.ECO_ADMIN_URL || "http://" + (location.hostname || "localhost") + ":5500";
