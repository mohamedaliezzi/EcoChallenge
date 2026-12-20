const APP = document.getElementById('app');
const MODAL = document.getElementById('modal');
const BACKDROP = document.getElementById('modal-backdrop');
let route = location.hash.replace('#','') || (TOKEN ? 'dashboard' : 'login');

function esc(s){ return String(s==null?'':s).replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c])); }
function fmtDate(s){ if(!s) return '-'; return String(s).replace('T',' ').slice(0,16); }
function nav(){ 
  const u = currentUser(); if(!u) return '';
  const links = [
    ['dashboard','Dashboard'],['challenges','Défis'],['participations','Modération'],
    ['categories','Catégories'],['users','Utilisateurs'],['rewards','Récompenses'],['audit','Journal d’audit']
  ];
  return `<header class="topbar">
    <div class="brand"><div class="logo">🌱</div> EcoChallenge <span class="pill">Admin</span></div>
    <nav class="nav">${links.map(([r,l])=>`<a href="#${r}" class="${route===r?'active':''}">${l}</a>`).join('')}</nav>
    <div class="row"><span class="muted">${esc(u.fullName)}</span><button class="btn outline small" onclick="logout()">Déconnexion</button></div>
  </header>`;
}
function shell(title, subtitle, content, actions=''){
  APP.innerHTML = nav() + `<main class="container"><div class="page-header"><div><h1>${title}</h1><p>${subtitle}</p></div><div class="row">${actions}</div></div><div id="flash"></div>${content}</main>`;
}
function flash(msg, type='success'){
  const el = document.getElementById('flash'); if(!el) return;
  el.innerHTML = `<div class="alert ${type}">${esc(msg)}</div>`;
  setTimeout(()=>{ if(el) el.innerHTML=''; }, 4000);
}
function openModal(html){ MODAL.innerHTML = html; BACKDROP.classList.add('show'); }
function closeModal(){ BACKDROP.classList.remove('show'); MODAL.innerHTML=''; }
BACKDROP.addEventListener('click', e => { if(e.target === BACKDROP) closeModal(); });

function logout(){ clearAuth(); location.hash='login'; render(); }

async function render(){
  route = location.hash.replace('#','') || (TOKEN ? 'dashboard' : 'login');
  if(route === 'login') return renderLogin();
  if(!TOKEN){ location.hash='login'; return; }
  try {
    if(route === 'dashboard') return await renderDashboard();
    if(route === 'challenges') return await renderChallenges();
    if(route === 'participations') return await renderParticipations();
    if(route === 'categories') return await renderCategories();
    if(route === 'users') return await renderUsers();
    if(route === 'rewards') return await renderRewards();
    if(route === 'audit') return await renderAudit();
  } catch (e) {
    if(e.status === 401){ clearAuth(); location.hash='login'; return; }
    shell('Erreur', 'Une erreur est survenue', `<div class="alert error">${esc(e.message)}</div>`);
  }
}

function renderLogin(){
  APP.innerHTML = `<div class="login-wrap"><div class="card login-card">
    <h1>🌱 EcoChallenge</h1><p>Administration & modération</p>
    <div id="err"></div>
    <form id="login-form">
      <div class="field"><label>Email</label><input id="email" type="email" value="admin@ecochallenge.local" required></div>
      <div class="field"><label>Mot de passe</label><input id="password" type="password" value="Password123!" required></div>
      <button class="btn" type="submit" style="width:100%">Se connecter</button>
    </form>
    <div class="small-note">Comptes démo : admin@ / moderator@ecochallenge.local — mot de passe Password123!</div>
  </div></div>`;
  document.getElementById('login-form').onsubmit = async e => {
    e.preventDefault();
    const err = document.getElementById('err'); err.innerHTML = '';
    try {
      const r = await api('/api/auth/login', { method:'POST', body: { email: document.getElementById('email').value, password: document.getElementById('password').value } });
      setToken(r.token); setUser(r.user); location.hash = isAdmin() ? 'dashboard' : 'challenges'; render();
    } catch(ex){ err.innerHTML = `<div class="alert error">${esc(ex.message)}</div>`; }
  };
}

async function renderDashboard(){
  const d = await api('/api/admin/dashboard');
  const cats = (d.byCategory || []).map(c=>`<tr><td>${esc(c.category)}</td><td>${c.participations}</td></tr>`).join('') || '<tr><td colspan="2" class="muted">Aucune donnée</td></tr>';
  const recent = (d.recentParticipations || []).map(p=>`<tr><td>#${p.id}</td><td>${esc(p.user_name)}</td><td>${esc(p.challenge_title)}</td><td><span class="badge ${p.status}">${p.status}</span></td><td>${fmtDate(p.submitted_at)}</td></tr>`).join('') || '<tr><td colspan="5" class="empty">Aucune activité récente</td></tr>';
  shell('Tableau de bord', 'Vue d’ensemble de la plateforme', `
    <div class="grid grid-4">
      <div class="card stat"><div class="label">Utilisateurs</div><div class="value">${d.users}</div></div>
      <div class="card stat"><div class="label">Défis</div><div class="value">${d.challenges}</div></div>
      <div class="card stat"><div class="label">Participations</div><div class="value">${d.participations}</div></div>
      <div class="card stat"><div class="label">En attente</div><div class="value">${d.pendingParticipations}</div></div>
      <div class="card stat"><div class="label">Approuvées</div><div class="value">${d.approvedParticipations}</div></div>
      <div class="card stat"><div class="label">Refusées</div><div class="value">${d.rejectedParticipations}</div></div>
      <div class="card stat"><div class="label">Points distribués</div><div class="value">${d.pointsDistributed}</div></div>
      <div class="card stat"><div class="label">Catégories</div><div class="value">${(d.byCategory||[]).length}</div></div>
    </div>
    <div class="spacer"></div>
    <div class="split">
      <div class="card"><h3>Activité récente</h3><div class="table-wrap"><table><thead><tr><th>ID</th><th>Utilisateur</th><th>Défi</th><th>Statut</th><th>Date</th></tr></thead><tbody>${recent}</tbody></table></div></div>
      <div class="card"><h3>Participations par catégorie</h3><div class="table-wrap"><table><thead><tr><th>Catégorie</th><th>Nombre</th></tr></thead><tbody>${cats}</tbody></table></div></div>
    </div>`);
}

async function renderChallenges(){
  const [list, cats] = await Promise.all([api('/api/challenges'), api('/api/categories')]);
  const rows = list.map(c=>`<tr>
    <td>#${c.id}</td><td><strong>${esc(c.title)}</strong><br><span class="muted">${esc((c.description||'').slice(0,80))}</span></td>
    <td>${esc(c.categoryName||'')}</td><td><span class="badge ${c.difficulty}">${c.difficulty}</span></td><td>${c.points} pts</td>
    <td><span class="badge ${c.status}">${c.status}</span></td><td>${fmtDate(c.startDate)} → ${fmtDate(c.endDate)}</td>
    <td><button class="btn small outline" onclick="challengeForm(${c.id})">Modifier</button> <button class="btn small danger" onclick="deleteChallenge(${c.id})">Supprimer</button></td>
  </tr>`).join('') || '<tr><td colspan="8" class="empty">Aucun défi. Créez-en un.</td></tr>';
  shell('Gestion des défis', `${list.length} défi(s) disponible(s)`, `
    <div class="toolbar"><div class="field"><label>Recherche</label><input id="q" placeholder="Titre ou description" oninput="filterChallenges()"></div>
    <div class="field"><label>Catégorie</label><select id="cat-filter" onchange="filterChallenges()"><option value="">Toutes</option>${cats.map(c=>`<option value="${c.id}">${esc(c.name)}</option>`).join('')}</select></div>
    <div class="field"><label>Difficulté</label><select id="diff-filter" onchange="filterChallenges()"><option value="">Toutes</option><option>EASY</option><option>MEDIUM</option><option>HARD</option></select></div></div>
    <div class="card table-wrap"><table id="ch-table"><thead><tr><th>ID</th><th>Titre</th><th>Catégorie</th><th>Difficulté</th><th>Points</th><th>Statut</th><th>Période</th><th>Actions</th></tr></thead><tbody>${rows}</tbody></table></div>`,
    `<button class="btn" onclick="challengeForm()">+ Nouveau défi</button>`);
}
async function filterChallenges(){
  const q = document.getElementById('q').value;
  const cat = document.getElementById('cat-filter').value;
  const diff = document.getElementById('diff-filter').value;
  const params = new URLSearchParams(); if(q) params.set('q',q); if(cat) params.set('categoryId',cat); if(diff) params.set('difficulty',diff);
  const list = await api('/api/challenges?' + params.toString());
  const tbody = document.querySelector('#ch-table tbody');
  tbody.innerHTML = list.map(c=>`<tr><td>#${c.id}</td><td><strong>${esc(c.title)}</strong><br><span class="muted">${esc((c.description||'').slice(0,80))}</span></td><td>${esc(c.categoryName||'')}</td><td>${c.difficulty}</td><td>${c.points} pts</td><td><span class="badge ${c.status}">${c.status}</span></td><td>${fmtDate(c.startDate)} → ${fmtDate(c.endDate)}</td><td><button class="btn small outline" onclick="challengeForm(${c.id})">Modifier</button> <button class="btn small danger" onclick="deleteChallenge(${c.id})">Supprimer</button></td></tr>`).join('') || '<tr><td colspan="8" class="empty">Aucun résultat</td></tr>';
}
async function challengeForm(id){
  const cats = await api('/api/categories');
  let c = { categoryId: cats[0]?.id, title:'', description:'', instructions:'', imageUrl:'', points:50, difficulty:'EASY', startDate:'2026-01-01', endDate:'2026-12-31', status:'ACTIVE' };
  if(id) c = await api('/api/challenges/'+id);
  openModal(`<h2>${id?'Modifier':'Créer'} un défi</h2><div id="merr"></div><form id="ch-form">
    <div class="grid grid-2">
      <div class="field"><label>Titre</label><input name="title" value="${esc(c.title)}" required></div>
      <div class="field"><label>Catégorie</label><select name="categoryId">${cats.map(x=>`<option value="${x.id}" ${x.id==c.categoryId?'selected':''}>${esc(x.name)}</option>`).join('')}</select></div>
      <div class="field"><label>Points</label><input name="points" type="number" min="0" value="${c.points}" required></div>
      <div class="field"><label>Difficulté</label><select name="difficulty">${['EASY','MEDIUM','HARD'].map(x=>`<option ${x===c.difficulty?'selected':''}>${x}</option>`).join('')}</select></div>
      <div class="field"><label>Date début</label><input name="startDate" type="date" value="${c.startDate}" required></div>
      <div class="field"><label>Date fin</label><input name="endDate" type="date" value="${c.endDate}" required></div>
      <div class="field"><label>Statut</label><select name="status">${['DRAFT','ACTIVE','INACTIVE','ARCHIVED'].map(x=>`<option ${x===c.status?'selected':''}>${x}</option>`).join('')}</select></div>
      <div class="field"><label>Image (URL)</label><input name="imageUrl" value="${esc(c.imageUrl||'')}"></div>
    </div>
    <div class="field"><label>Description</label><textarea name="description" rows="3" required>${esc(c.description)}</textarea></div>
    <div class="field"><label>Consignes</label><textarea name="instructions" rows="2">${esc(c.instructions||'')}</textarea></div>
    <div class="row"><button class="btn" type="submit">Enregistrer</button><button type="button" class="btn outline" onclick="closeModal()">Annuler</button></div>
  </form>`);
  document.getElementById('ch-form').onsubmit = async e => {
    e.preventDefault(); const f = new FormData(e.target);
    const body = { title:f.get('title'), categoryId:Number(f.get('categoryId')), points:Number(f.get('points')), difficulty:f.get('difficulty'), startDate:f.get('startDate'), endDate:f.get('endDate'), status:f.get('status'), imageUrl:f.get('imageUrl')||null, description:f.get('description'), instructions:f.get('instructions')||null };
    try { if(id) await api('/api/admin/challenges/'+id, {method:'PUT', body}); else await api('/api/admin/challenges', {method:'POST', body}); closeModal(); flash('Défi enregistré'); renderChallenges(); }
    catch(ex){ document.getElementById('merr').innerHTML=`<div class="alert error">${esc(ex.message)}</div>`; }
  };
}
async function deleteChallenge(id){
  if(!confirm('Supprimer ce défi ? Cette action est irréversible.')) return;
  try { await api('/api/admin/challenges/'+id, {method:'DELETE'}); flash('Défi supprimé'); renderChallenges(); }
  catch(ex){ flash(ex.message,'error'); }
}

async function renderParticipations(){
  const list = await api('/api/admin/participations');
  const rows = list.map(p=>`<tr><td>#${p.id}</td><td>${esc(p.userFullName)}<br><span class="muted">${esc(p.userEmail)}</span></td><td>${esc(p.challengeTitle)}</td><td>${esc(p.description||'')}</td><td>${(p.media||[]).map(m=>`<a href="${esc(m.url)}" target="_blank">📎 ${esc(m.fileName)}</a>`).join('<br>')||'<span class="muted">Aucune preuve</span>'}</td><td><span class="badge ${p.status}">${p.status}</span></td><td>${fmtDate(p.submittedAt)}</td><td>${p.status==='PENDING'?`<button class="btn small" onclick="review(${p.id},'approve')">Approuver</button> <button class="btn small danger" onclick="review(${p.id},'reject')">Refuser</button>`:''}</td></tr>`).join('') || '<tr><td colspan="8" class="empty">Aucune participation</td></tr>';
  shell('Modération', `${list.filter(p=>p.status==='PENDING').length} participation(s) en attente`, `<div class="card table-wrap"><table><thead><tr><th>ID</th><th>Participant</th><th>Défi</th><th>Description</th><th>Preuves</th><th>Statut</th><th>Date</th><th>Actions</th></tr></thead><tbody>${rows}</tbody></table></div>`);
}
function review(id, action){
  openModal(`<h2>${action==='approve'?'Approuver':'Refuser'} la participation #${id}</h2><div id="merr"></div><form id="review-form"><div class="field"><label>Commentaire de modération</label><textarea name="comment" rows="3" placeholder="Motif ou remarque"></textarea></div><div class="row"><button class="btn ${action==='reject'?'danger':''}" type="submit">Confirmer</button><button type="button" class="btn outline" onclick="closeModal()">Annuler</button></div></form>`);
  document.getElementById('review-form').onsubmit = async e => {
    e.preventDefault(); const comment = new FormData(e.target).get('comment');
    try { await api(`/api/admin/participations/${id}/${action}`, {method:'POST', body:{comment}}); closeModal(); flash('Décision enregistrée'); renderParticipations(); }
    catch(ex){ document.getElementById('merr').innerHTML=`<div class="alert error">${esc(ex.message)}</div>`; }
  };
}

async function renderCategories(){
  const list = await api('/api/categories');
  const rows = list.map(c=>`<tr><td>#${c.id}</td><td>${esc(c.name)}</td><td>${esc(c.description||'')}</td><td>${esc(c.icon||'')}</td><td><button class="btn small outline" onclick="categoryForm(${c.id})">Modifier</button> <button class="btn small danger" onclick="deleteCategory(${c.id})">Supprimer</button></td></tr>`).join('') || '<tr><td colspan="5" class="empty">Aucune catégorie</td></tr>';
  shell('Catégories', `${list.length} catégorie(s)`, `<div class="card table-wrap"><table><thead><tr><th>ID</th><th>Nom</th><th>Description</th><th>Icône</th><th>Actions</th></tr></thead><tbody>${rows}</tbody></table></div>`, `<button class="btn" onclick="categoryForm()">+ Nouvelle catégorie</button>`);
}
async function categoryForm(id){
  let c={name:'',description:'',icon:''}; if(id){ const l=await api('/api/categories'); c=l.find(x=>x.id===id)||c; }
  openModal(`<h2>${id?'Modifier':'Créer'} une catégorie</h2><div id="merr"></div><form id="cat-form">
    <div class="field"><label>Nom</label><input name="name" value="${esc(c.name)}" required></div>
    <div class="field"><label>Description</label><textarea name="description" rows="2">${esc(c.description||'')}</textarea></div>
    <div class="field"><label>Icône</label><input name="icon" value="${esc(c.icon||'')}"></div>
    <div class="row"><button class="btn" type="submit">Enregistrer</button><button type="button" class="btn outline" onclick="closeModal()">Annuler</button></div></form>`);
  document.getElementById('cat-form').onsubmit = async e => {
    e.preventDefault(); const f=new FormData(e.target); const body={name:f.get('name'),description:f.get('description'),icon:f.get('icon')};
    try{ if(id) await api('/api/admin/categories/'+id,{method:'PUT',body}); else await api('/api/admin/categories',{method:'POST',body}); closeModal(); flash('Catégorie enregistrée'); renderCategories(); }
    catch(ex){ document.getElementById('merr').innerHTML=`<div class="alert error">${esc(ex.message)}</div>`; }
  };
}
async function deleteCategory(id){ if(!confirm('Supprimer cette catégorie ?')) return; try{ await api('/api/admin/categories/'+id,{method:'DELETE'}); flash('Catégorie supprimée'); renderCategories(); }catch(ex){ flash(ex.message,'error'); } }

async function renderUsers(){
  const list = await api('/api/users');
  const rows = list.map(u=>`<tr><td>#${u.id}</td><td>${esc(u.fullName)}</td><td>${esc(u.email)}</td><td>${esc(u.city||'-')}</td><td>${u.totalPoints} pts</td><td>${(u.roles||[]).map(r=>`<span class="badge ACTIVE">${r}</span>`).join(' ')}</td></tr>`).join('') || '<tr><td colspan="6" class="empty">Aucun utilisateur</td></tr>';
  shell('Utilisateurs', `${list.length} compte(s)`, `<div class="card table-wrap"><table><thead><tr><th>ID</th><th>Nom</th><th>Email</th><th>Ville</th><th>Points</th><th>Rôles</th></tr></thead><tbody>${rows}</tbody></table></div>`);
}

async function renderRewards(){
  const rewards = await api('/api/rewards');
  const rows = rewards.map(r=>`<tr><td>#${r.id}</td><td>${esc(r.name)}</td><td>${esc(r.description||'')}</td><td>${r.points_cost} pts</td><td>${r.stock==null?'∞':r.stock}</td></tr>`).join('') || '<tr><td colspan="5" class="empty">Aucune récompense active</td></tr>';
  shell('Récompenses', `${rewards.length} récompense(s) active(s)`, `<div class="card table-wrap"><table><thead><tr><th>ID</th><th>Nom</th><th>Description</th><th>Coût</th><th>Stock</th></tr></thead><tbody>${rows}</tbody></table></div>`);
}

async function renderAudit(){
  const list = await api('/api/admin/audit-logs');
  const rows = list.map(a=>`<tr><td>${fmtDate(a.created_at)}</td><td>${esc(a.actor_name||'Système')}</td><td>${esc(a.action)}</td><td>${esc(a.entity_type)} #${a.entity_id||'-'}</td><td>${esc(a.details||'')}</td></tr>`).join('') || '<tr><td colspan="5" class="empty">Aucune entrée</td></tr>';
  shell('Journal d’audit', `${list.length} opération(s) journalisée(s)`, `<div class="card table-wrap"><table><thead><tr><th>Date</th><th>Acteur</th><th>Action</th><th>Entité</th><th>Détails</th></tr></thead><tbody>${rows}</tbody></table></div>`);
}

window.addEventListener('hashchange', render);
render();
