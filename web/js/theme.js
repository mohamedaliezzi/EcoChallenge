// Chargé avant l'affichage pour éviter un éclair de couleur. Sombre par défaut (cahier §3.1).
document.documentElement.dataset.theme = localStorage.getItem('eco_theme') === 'light' ? 'light' : 'dark';
