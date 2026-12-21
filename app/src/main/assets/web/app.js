// Panel web de K'Os. Todo nombre de archivo se pone con textContent, nunca como HTML.
'use strict';

const $ = (id) => document.getElementById(id);
let T = {};
let csrf = null;
let current = null;
let apkTimer = null;

// Entrada por QR: el PIN llega en el fragmento (#pin=123456). Se borra de la barra de direcciones nada más cargar el
// script, antes de cualquier otra cosa, y solo vive en esta variable: no se guarda en ningún almacenamiento.
const scannedPin = takeScannedPin();

function takeScannedPin() {
  const value = new URLSearchParams(location.hash.slice(1)).get('pin');
  if (value === null) return null;
  history.replaceState(null, '', location.pathname + location.search);
  return /^\d{6}$/.test(value) ? value : null;
}

function t(key, ...args) {
  let s = T[key] || key;
  args.forEach((v, i) => { s = s.split('{' + i + '}').join(String(v)); });
  return s;
}

function el(tag, cls, text) {
  const e = document.createElement(tag);
  if (cls) e.className = cls;
  if (text != null) e.textContent = text;
  return e;
}

function bytes(n) {
  const units = ['B', 'KB', 'MB', 'GB', 'TB'];
  let i = 0;
  while (n >= 1024 && i < units.length - 1) { n /= 1024; i++; }
  return (i === 0 ? n : n.toFixed(n < 10 ? 1 : 0)) + ' ' + units[i];
}

class Expired extends Error {}

async function api(method, path, body) {
  const headers = {};
  if (method !== 'GET' && csrf) headers['X-KOS-Token'] = csrf;
  const res = await fetch(path, { method, headers, body, credentials: 'same-origin', cache: 'no-store' });
  if (res.status === 401 && path !== '/api/login') { expire(); throw new Expired(); }
  return res;
}

async function getJson(path) {
  const res = await api('GET', path);
  if (!res.ok) throw new Error(String(res.status));
  return res.json();
}

function expire() {
  csrf = null;
  showLogin(t('expired'));
}

function problem(status, text) {
  // Un APK rechazado dice por qué (no válido, o hecho para otro procesador).
  if (status === 422 && text) { try { const s = JSON.parse(text).state; if (s && s !== 'none') return t(s); } catch (e) { /* sin detalle */ } }
  if (status === 409) return t('exists');
  if (status === 507) return t('noSpace');
  if (status === 413) return t('tooBig');
  if (status === 422) return t('invalid');
  return t('error');
}

// --- Entrada ---

function showLogin(message) {
  $('app').hidden = true;
  $('logout').hidden = true;
  $('login').hidden = false;
  $('login-msg').textContent = message || '';
  $('pin').value = '';
  $('pin').focus();
  if (apkTimer) { clearInterval(apkTimer); apkTimer = null; }
}

function login(event) {
  event.preventDefault();
  return signIn($('pin').value.trim());
}

// Mismo camino para el formulario y para el QR.
async function signIn(pin) {
  const res = await fetch('/api/login', { method: 'POST', body: pin, headers: { 'Content-Type': 'text/plain' }, credentials: 'same-origin' }).catch(() => null);
  if (res && res.ok) {
    csrf = (await res.json()).csrf;
    showApp();
    return;
  }
  $('pin').value = '';
  $('login-msg').textContent = !res ? t('error') : res.status === 429 ? t('pinLocked') : t('pinWrong');
}

async function logout() {
  try { await api('POST', '/api/logout'); } catch (e) { /* ya fuera */ }
  csrf = null;
  showLogin('');
}

// --- Aplicación ---

function showApp() {
  $('login').hidden = true;
  $('app').hidden = false;
  $('logout').hidden = false;
  selectTab('systems');
  loadSpace();
}

function selectTab(name) {
  document.querySelectorAll('.tab').forEach((b) => b.setAttribute('aria-selected', String(b.dataset.tab === name)));
  ['systems', 'bios', 'apk', 'settings'].forEach((n) => { $('tab-' + n).hidden = n !== name; });
  if (name === 'systems') { closeSystem(); loadSystems(); }
  if (name === 'bios') loadBios();
  if (name === 'apk') pollApk();
  if (name === 'settings') backupMessage('', true);
}

async function loadSpace() {
  const box = $('space');
  try {
    const vols = await getJson('/api/storage');
    box.replaceChildren(...vols.map((v) => {
      const card = el('div', 'volume');
      card.append(el('div', 'name', v.internal ? t('internal') : (v.name || '—')));
      card.append(el('div', 'free', t('freeOf', bytes(v.free), bytes(v.total))));
      const meter = el('div', 'meter');
      const fill = el('i');
      fill.style.width = (v.total > 0 ? Math.round(100 * (v.total - v.free) / v.total) : 0) + '%';
      meter.append(fill);
      card.append(meter);
      return card;
    }));
  } catch (e) { if (!(e instanceof Expired)) box.replaceChildren(); }
}

async function loadSystems() {
  const list = await getJson('/api/systems').catch(() => null);
  if (!list) return;
  list.sort((a, b) => (b.games > 0) - (a.games > 0));
  $('systems').replaceChildren(...list.map((s) => {
    const b = el('button', 'system' + (s.games ? '' : ' empty'));
    b.type = 'button';
    b.append(el('span', 'name', s.name));
    b.append(el('span', 'count', s.games ? t('games', s.games) + ' · ' + bytes(s.bytes) : t('noGames')));
    b.addEventListener('click', () => openSystem(s));
    return b;
  }));
}

function openSystem(s) {
  current = s;
  $('systems').hidden = true;
  $('system').hidden = false;
  $('system-name').textContent = s.name;
  $('game-uploads').replaceChildren();
  loadGames();
}

function closeSystem() {
  current = null;
  $('system').hidden = true;
  $('systems').hidden = false;
}

function fileList(box, items, remove) {
  if (!items.length) { box.replaceChildren(el('li', 'none', t('noGames'))); return; }
  box.replaceChildren(...items.map((f) => {
    const li = el('li');
    li.append(el('span', 'name', f.name), el('span', 'size', bytes(f.size)));
    const del = el('button', 'ghost danger', t('delete'));
    del.type = 'button';
    del.addEventListener('click', async () => {
      if (!window.confirm(t('deleteSure', f.name))) return;
      del.disabled = true;
      try {
        const res = await api('DELETE', remove(f));
        if (!res.ok) window.alert(problem(res.status));
      } catch (e) { if (!(e instanceof Expired)) window.alert(t('error')); }
      refreshAfterChange();
    });
    li.append(del);
    return li;
  }));
}

async function loadGames() {
  if (!current) return;
  const id = current.id;
  const games = await getJson('/api/games?system=' + encodeURIComponent(id)).catch(() => null);
  if (!games || !current || current.id !== id) return;
  fileList($('games'), games, (f) => '/api/games?system=' + encodeURIComponent(id) + '&dir=' + f.dir + '&name=' + encodeURIComponent(f.name));
}

async function loadBios() {
  const files = await getJson('/api/bios').catch(() => null);
  if (files) fileList($('bios'), files, (f) => '/api/bios?name=' + encodeURIComponent(f.name));
}

function refreshAfterChange() {
  loadSpace();
  if (!$('tab-bios').hidden) loadBios();
  else if (current) loadGames();
}

// --- Subidas: cada archivo va tal cual en el cuerpo, uno detrás de otro ---

function put(url, file, onProgress) {
  return new Promise((resolve) => {
    const xhr = new XMLHttpRequest();
    xhr.open('PUT', url);
    xhr.setRequestHeader('X-KOS-Token', csrf || '');
    xhr.upload.onprogress = (e) => { if (e.lengthComputable) onProgress(e.loaded / e.total); };
    xhr.onload = () => resolve({ status: xhr.status, text: xhr.responseText });
    xhr.onerror = () => resolve({ status: 0, text: '' });
    xhr.send(file);
  });
}

async function uploadAll(input, box, urlOf) {
  const files = Array.from(input.files || []);
  input.value = '';
  for (const file of files) {
    const li = el('li');
    const name = el('span', 'name', file.name);
    const state = el('span', 'size', bytes(file.size));
    const bar = el('progress');
    bar.max = 1;
    bar.value = 0;
    li.append(name, state, bar);
    box.prepend(li);
    const res = await put(urlOf(file), file, (p) => { bar.value = p; });
    bar.remove();
    if (res.status === 401) { expire(); return; }
    if (res.status >= 200 && res.status < 300) { state.textContent = t('done'); state.className = 'size ok'; } else { state.textContent = problem(res.status, res.text); state.className = 'size bad'; }
  }
  refreshAfterChange();
}

// --- APK: se sube y se confirma en la tele; aquí solo se ve el estado ---

function showApk(info) {
  const box = $('apk-state');
  if (!info || info.state === 'none') { box.hidden = true; return; }
  box.hidden = false;
  $('apk-label').textContent = info.label || '';
  $('apk-package').textContent = info.package || '';
  $('apk-version').textContent = info.version || '';
  const status = $('apk-status');
  status.textContent = t(info.state);
  status.className = 'status' + (info.state === 'installed' ? ' ok' : ['rejected', 'failed', 'invalid', 'incompatible'].includes(info.state) ? ' bad' : '');
}

let lastApk = null;

async function loadApps() {
  const apps = await getJson('/api/apps').catch(() => null);
  if (!apps) return;
  $('apps').replaceChildren(...apps.map((a) => {
    const li = el('li');
    const name = el('span', 'name', a.name);
    name.append(el('code', 'pkg', a.package));
    li.append(name, el('span', 'size', [a.version, bytes(a.size)].filter(Boolean).join(' · ')));
    if (a.removable) {
      const del = el('button', 'ghost danger', t('uninstall'));
      del.type = 'button';
      del.addEventListener('click', async () => {
        if (!window.confirm(t('uninstallSure', a.name))) return;
        del.disabled = true;
        try {
          const res = await api('DELETE', '/api/apps?package=' + encodeURIComponent(a.package));
          if (res.status === 202) {
            // Se confirma en el aparato: la lista se vuelve a pedir un par de veces mientras tanto.
            del.textContent = t('uninstallAsked');
            [4000, 10000, 20000].forEach((ms) => setTimeout(() => { if (!$('tab-apk').hidden) { loadApps(); loadSpace(); } }, ms));
          } else { window.alert(problem(res.status)); del.disabled = false; }
        } catch (e) { if (!(e instanceof Expired)) window.alert(t('error')); }
      });
      li.append(del);
    }
    return li;
  }));
}

async function pollApk() {
  if (apkTimer) clearInterval(apkTimer);
  const tick = async () => {
    if ($('tab-apk').hidden) { clearInterval(apkTimer); apkTimer = null; return; }
    const info = await getJson('/api/apk').catch(() => null);
    if (info) showApk(info);
    if (info && info.state !== lastApk) { lastApk = info.state; if (info.state === 'installed') { loadApps(); loadSpace(); } }
  };
  loadApps();
  await tick();
  apkTimer = setInterval(tick, 1500);
}

// --- Ajustes: se bajan a un archivo y se suben en otro aparato; el servidor decide qué viaja ---

function backupMessage(text, ok) {
  const box = $('backup-msg');
  box.textContent = text;
  box.className = 'msg' + (ok ? ' ok' : '');
}

async function exportSettings() {
  try {
    const res = await api('GET', '/api/settings');
    if (!res.ok) { backupMessage(problem(res.status), false); return; }
    const url = URL.createObjectURL(await res.blob());
    const link = el('a');
    link.href = url;
    link.download = 'kos-settings.json';
    document.body.append(link);
    link.click();
    link.remove();
    setTimeout(() => URL.revokeObjectURL(url), 10000);
    backupMessage(t('backupExported'), true);
  } catch (e) { if (!(e instanceof Expired)) backupMessage(t('error'), false); }
}

async function importSettings(input) {
  const file = input.files && input.files[0];
  input.value = '';
  if (!file) return;
  // Mismo tope que el servidor, que es quien manda: así se ahorra subir un archivo que no es.
  if (file.size > 256 * 1024) { backupMessage(t('tooBig'), false); return; }
  if (!window.confirm(t('backupSure'))) return;
  try {
    const res = await api('PUT', '/api/settings', file);
    if (res.ok) {
      const done = await res.json();
      backupMessage(t('backupImported', done.applied, done.skipped), true);
      return;
    }
    let why = '';
    if (res.status === 422) { try { why = (await res.json()).error; } catch (e) { /* sin detalle */ } }
    backupMessage(res.status !== 422 ? problem(res.status) : why === 'version' ? t('backupVersion') : t('backupBad'), false);
  } catch (e) { if (!(e instanceof Expired)) backupMessage(t('error'), false); }
}

// --- Arranque ---

async function start() {
  try { T = await (await fetch('/api/i18n', { cache: 'no-store' })).json(); } catch (e) { T = {}; }
  document.querySelectorAll('[data-t]').forEach((n) => { n.textContent = t(n.dataset.t); });
  document.title = "K'Os · " + t('title');
  $('login-form').addEventListener('submit', login);
  $('logout').addEventListener('click', logout);
  $('back').addEventListener('click', () => { closeSystem(); loadSystems(); });
  document.querySelectorAll('.tab').forEach((b) => b.addEventListener('click', () => selectTab(b.dataset.tab)));
  $('game-files').addEventListener('change', (e) => {
    if (!current) return;
    const id = current.id;
    uploadAll(e.target, $('game-uploads'), (f) => '/api/games?system=' + encodeURIComponent(id) + '&name=' + encodeURIComponent(f.name));
  });
  $('bios-files').addEventListener('change', (e) => uploadAll(e.target, $('bios-uploads'), (f) => '/api/bios?name=' + encodeURIComponent(f.name)));
  $('apk-file').addEventListener('change', async (e) => {
    await uploadAll(e.target, $('apk-uploads'), (f) => '/api/apk?name=' + encodeURIComponent(f.name));
    pollApk();
  });
  $('backup-export').addEventListener('click', exportSettings);
  $('backup-file').addEventListener('change', (e) => importSettings(e.target));
  const res = await fetch('/api/session', { credentials: 'same-origin', cache: 'no-store' }).catch(() => null);
  if (res && res.ok) { csrf = (await res.json()).csrf; showApp(); return; }
  showLogin('');
  // Si el PIN del QR ya no vale, el formulario queda a la vista con su error.
  if (scannedPin) await signIn(scannedPin);
}

document.addEventListener('DOMContentLoaded', start);
