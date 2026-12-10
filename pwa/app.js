// Crônicas de Valdris — Mobile-First PWA UI Layer
// Strictly separated from:
//   1) Book data (./data/*.json)
//   2) Game engine & rules (./engine/mutation.js, ./engine/rules.js, ./engine/storage.js)
//   3) Localization & Official Glossary (./i18n/strings.js)

import { PWA_BUILD_VERSION } from './version.js';
import { LANGUAGES, STRINGS, getItemInfo } from './i18n/strings.js';
import {
  createMutationProfile,
  formatAdventureCode,
  generateRandomAdventureCode,
  normalizeAdventureCode,
} from './engine/mutation.js';
import {
  applyChoiceCosts,
  applyCombatDamage,
  applyDrinkPotion,
  applyEatProvision,
  applySectionEntry,
  buildGoldLedger,
  canTakeChoice,
  createNewSave,
  evaluateHeroLegacy,
  getBestWeaponBonus,
  resolveCombatRound,
  resolveStoryLuckTest,
  rollInitialStats,
  runBalanceSimulation,
} from './engine/rules.js';
import {
  OptionalCloudSync,
  deleteLocalSave,
  loadLocalSaves,
  loadPrefs,
  savePrefs,
  upsertLocalSave,
} from './engine/storage.js';

const bookCache = new Map(); // key: `${bookId}:${lang}` -> Map<id, section>
const cloudSync = new OptionalCloudSync();

const state = {
  prefs: loadPrefs(),
  saves: loadLocalSaves(),
  screen: 'gateway', // 'gateway' | 'create' | 'reader'
  createBookId: 'book1',
  draftName: '',
  draftCode: '',
  draftCodeError: '',
  draftStats: rollInitialStats(),

  activeSave: null,
  activeProfile: null,
  activeBookMap: null,
  activeSection: null,

  // Interactive encounter state
  combatState: null, // { enemyIdx, enemy, enemyStamina, round, rolling, lastRound, pendingOutcome, summary, summaryTone, finished }
  luckState: null,   // { roll, lucky, threshold }

  // UI chrome
  modal: null, // null | 'sheet' | 'journal' | 'pause' | 'install' | 'simulator'
  aboutTaps: 0,
  simResult: null,
  simRunning: false,
  deferredInstallPrompt: null,
  cloudUser: null,
  toastTimer: null,
};

const appEl = document.getElementById('app');
const bottomNavEl = document.getElementById('bottom-nav');
const modalRootEl = document.getElementById('modal-root');
const toastRootEl = document.getElementById('toast-root');
const splashEl = document.getElementById('splash-screen');

function t() {
  return STRINGS[state.prefs.lang] || STRINGS.pt_br;
}

function escapeHtml(str) {
  return String(str ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

function applyThemeAndFont() {
  document.documentElement.setAttribute('data-theme', state.prefs.theme === 'light' ? 'light' : 'dark');
  document.documentElement.lang = LANGUAGES[state.prefs.lang]?.code || 'pt-BR';
  document.documentElement.style.setProperty('--prose-size', `${state.prefs.fontSize || 1.08}rem`);
  const metaTheme = document.querySelector('meta[name="theme-color"]');
  if (metaTheme) {
    metaTheme.setAttribute('content', state.prefs.theme === 'light' ? '#f3ead6' : '#120f0d');
  }
}

function showToast(message) {
  if (!toastRootEl) return;
  toastRootEl.innerHTML = `<div class="toast">${escapeHtml(message)}</div>`;
  if (state.toastTimer) clearTimeout(state.toastTimer);
  state.toastTimer = setTimeout(() => {
    toastRootEl.innerHTML = '';
  }, 3200);
}

function isStandaloneMode() {
  return (
    window.matchMedia?.('(display-mode: standalone)').matches ||
    window.navigator.standalone === true
  );
}

function isMobileBrowser() {
  return /android|iphone|ipad|ipod|mobile/i.test(navigator.userAgent || '') || window.innerWidth <= 768;
}

function shouldShowInstallBanner() {
  if (state.prefs.installDismissed) return false;
  if (isStandaloneMode()) return false;
  return isMobileBrowser() || Boolean(state.deferredInstallPrompt);
}

async function loadBookSections(bookId, lang) {
  const key = `${bookId}:${lang}`;
  if (bookCache.has(key)) return bookCache.get(key);

  const langInfo = LANGUAGES[lang] || LANGUAGES.pt_br;
  const url = bookId === 'book2_prologue' ? langInfo.book2File : langInfo.book1File;
  const res = await fetch(url);
  if (!res.ok) throw new Error(`Failed to load ${url}`);
  const data = await res.json();
  const map = new Map();
  for (const sec of data.sections || []) {
    map.set(sec.id, sec);
  }
  bookCache.set(key, map);
  return map;
}

function getActBannerImage(bookId, act) {
  if (bookId === 'book2_prologue') return './assets/images/book2_cover.jpg';
  if (act === 1) return './assets/images/act_oakhaven.jpg';
  if (act === 2 || act === 3) return './assets/images/act_fortress.jpg';
  return './assets/images/act_sanctum.jpg';
}

function getBossPortrait(enemyName) {
  const lower = (enemyName || '').toLowerCase();
  if (lower.includes('malakor')) return './assets/images/boss_malakor.jpg';
  if (lower.includes('general')) return './assets/images/boss_bone_general.jpg';
  if (lower.includes('troll') || lower.includes('trol')) return './assets/images/boss_troll.jpg';
  return null;
}

async function persistAndMaybeSync(save) {
  state.saves = upsertLocalSave(save);
  state.activeSave = save;
  if (state.cloudUser && navigator.onLine) {
    try {
      const synced = await cloudSync.syncSaves(state.saves);
      state.saves = synced.saves;
      const updated = state.saves.find((s) => s.id === save.id);
      if (updated) state.activeSave = updated;
      if (synced.hadConflict) showToast(t().conflictNotice);
    } catch {
      // Offline-first: silently keep local save
    }
  }
}

async function openSaveInReader(save) {
  const bookId = save.bookId || 'book1';
  const maxId = bookId === 'book2_prologue' ? 10 : 400;
  const bookMap = await loadBookSections(bookId, state.prefs.lang);
  const profile = createMutationProfile(save.adventureCode, maxId);

  state.activeBookMap = bookMap;
  state.activeProfile = profile;
  state.screen = 'reader';
  state.modal = null;

  await enterSection(save, save.currentSectionId);
}

async function enterSection(save, sectionId) {
  const raw = state.activeBookMap.get(sectionId);
  if (!raw) {
    showToast(`Section §${sectionId} not found.`);
    return;
  }
  const mutated = state.activeProfile.mutateSection(raw);
  const updatedSave = applySectionEntry(save, mutated);

  state.activeSection = mutated;
  state.luckState = null;

  if (mutated.combat && mutated.combat.enemies?.length && updatedSave.status === 'ACTIVE') {
    const first = mutated.combat.enemies[0];
    state.combatState = {
      enemyIdx: 0,
      enemy: first,
      enemyStamina: first.stamina,
      round: 0,
      rolling: false,
      lastRound: null,
      pendingOutcome: null,
      summary: '',
      summaryTone: '',
      finished: false,
    };
  } else {
    state.combatState = null;
  }

  await persistAndMaybeSync(updatedSave);
  render();
  window.scrollTo({ top: 0, behavior: 'smooth' });
}

function startCreateFlow(bookId = 'book1', prefilledCode = '') {
  state.createBookId = bookId;
  state.draftName = state.draftName || t().defaultHeroName;
  state.draftCode = prefilledCode ? formatAdventureCode(prefilledCode) : '';
  state.draftCodeError = '';
  state.draftStats = rollInitialStats();
  state.screen = 'create';
  state.modal = null;
  render();
  window.scrollTo({ top: 0, behavior: 'instant' });
}

async function embarkFromCreate() {
  let chosenCode = generateRandomAdventureCode();
  const rawInput = (state.draftCode || '').trim();
  if (rawInput.length > 0) {
    const norm = normalizeAdventureCode(rawInput);
    if (!norm) {
      state.draftCodeError = t().codeInvalid;
      render();
      return;
    }
    chosenCode = norm;
  }
  const legacy = evaluateHeroLegacy(state.saves);
  const save = createNewSave({
    bookId: state.createBookId,
    heroName: state.draftName || t().defaultHeroName,
    stats: state.draftStats,
    adventureCode: chosenCode,
    hasHeroLegacy: legacy.isPerfectEarned,
  });
  await openSaveInReader(save);
}

async function startBookTwoPrologueQuick() {
  const existing = state.saves.find((s) => s.bookId === 'book2_prologue' && s.status === 'ACTIVE');
  if (existing) {
    await openSaveInReader(existing);
    return;
  }
  const legacy = evaluateHeroLegacy(state.saves);
  const save = createNewSave({
    bookId: 'book2_prologue',
    heroName: state.activeSave?.heroName || t().defaultHeroName,
    stats: rollInitialStats(),
    adventureCode: generateRandomAdventureCode(),
    hasHeroLegacy: legacy.isPerfectEarned,
  });
  await openSaveInReader(save);
}

async function handleChoiceClick(choiceIdx) {
  const choice = state.activeSection?.choices?.[choiceIdx];
  if (!choice || !canTakeChoice(state.activeSave, choice)) return;
  const targetSection = state.activeBookMap?.get(choice.targetSection) || null;
  const afterCosts = applyChoiceCosts(state.activeSave, choice, targetSection);
  await enterSection(afterCosts, choice.targetSection);
}

function handleCombatAttack() {
  const cs = state.combatState;
  if (!cs || cs.rolling || cs.pendingOutcome || cs.finished) return;

  const executeRound = () => {
    const res = resolveCombatRound(state.activeSave, cs.enemy);
    cs.round += 1;
    cs.rolling = false;
    cs.lastRound = res;

    if (res.outcome === 'TIE') {
      cs.summary = t().tieSummary(res.heroPower, res.enemyPower);
      cs.summaryTone = '';
      cs.pendingOutcome = null;
    } else if (res.outcome === 'HERO_HIT') {
      cs.summary = t().hitEnemySummary(res.heroPower, res.enemyPower);
      cs.summaryTone = 'hero';
      if (state.activeSave.currentLuck > 0) {
        cs.pendingOutcome = 'HERO_HIT';
      } else {
        finalizeCombatDamage(false);
        return;
      }
    } else {
      cs.summary = t().hitHeroSummary(res.heroPower, res.enemyPower);
      cs.summaryTone = 'enemy';
      if (state.activeSave.currentLuck > 0) {
        cs.pendingOutcome = 'ENEMY_HIT';
      } else {
        finalizeCombatDamage(false);
        return;
      }
    }
    render();
  };

  if (state.prefs.fastCombat) {
    executeRound();
  } else {
    cs.rolling = true;
    render();
    setTimeout(executeRound, 260);
  }
}

async function finalizeCombatDamage(useLuck) {
  const cs = state.combatState;
  if (!cs) return;
  const outcome = cs.pendingOutcome || cs.lastRound?.outcome;
  if (!outcome || outcome === 'TIE') return;

  const res = applyCombatDamage({
    save: state.activeSave,
    enemyStamina: cs.enemyStamina,
    outcome,
    useLuck,
  });

  cs.pendingOutcome = null;
  cs.enemyStamina = res.enemyStamina;

  if (res.luckResult) {
    if (res.luckResult.mode === 'ATTACK') {
      cs.summary = res.luckResult.lucky ? t().luckyAttackSummary : t().unluckyAttackSummary;
      cs.summaryTone = res.luckResult.lucky ? 'hero' : '';
    } else {
      cs.summary = res.luckResult.lucky ? t().luckyDefendSummary : t().unluckyDefendSummary;
      cs.summaryTone = res.luckResult.lucky ? 'hero' : 'enemy';
    }
  }

  let nextSave = res.save;
  if (nextSave.status === 'DEFEAT') {
    await persistAndMaybeSync(nextSave);
    render();
    return;
  }

  if (cs.enemyStamina <= 0) {
    nextSave = { ...nextSave, enemiesDefeatedCount: (nextSave.enemiesDefeatedCount || 0) + 1 };
    const enemies = state.activeSection.combat.enemies;
    if (cs.enemyIdx + 1 < enemies.length) {
      const nextEnemy = enemies[cs.enemyIdx + 1];
      cs.enemyIdx += 1;
      cs.enemy = nextEnemy;
      cs.enemyStamina = nextEnemy.stamina;
      cs.round = 0;
      cs.lastRound = null;
    } else {
      cs.finished = true;
    }
  }

  await persistAndMaybeSync(nextSave);
  render();
}

async function handleCombatFlee() {
  const combat = state.activeSection?.combat;
  if (!combat || !combat.canFleeAfterRound) return;
  const nextStamina = Math.max(0, state.activeSave.currentStamina - 2);
  const nextSave = {
    ...state.activeSave,
    currentStamina: nextStamina,
    status: nextStamina <= 0 ? 'DEFEAT' : 'ACTIVE',
    updatedAt: Date.now(),
  };
  if (nextSave.status === 'DEFEAT') {
    await persistAndMaybeSync(nextSave);
    render();
    return;
  }
  await enterSection(nextSave, combat.fleeNextSection);
}

async function handleStoryLuckRoll() {
  if (state.luckState) return;
  const res = resolveStoryLuckTest(state.activeSave);
  state.luckState = { roll: res.roll, lucky: res.lucky, threshold: res.threshold };
  await persistAndMaybeSync(res.save);
  render();
}

async function handleStoryLuckContinue() {
  const lt = state.activeSection?.luckTest;
  if (!lt || !state.luckState) return;
  const target = state.luckState.lucky ? lt.luckySection : lt.unluckySection;
  await enterSection(state.activeSave, target);
}

async function handleGoogleSyncAction() {
  if (state.cloudUser) {
    await cloudSync.signOut();
    state.cloudUser = null;
    render();
    return;
  }
  try {
    const res = await cloudSync.signInWithGoogle();
    if (!res.ok && res.reason === 'NOT_CONFIGURED') {
      showToast(t().googleNotConfigured);
      return;
    }
    state.cloudUser = res.user;
    const synced = await cloudSync.syncSaves(state.saves);
    state.saves = synced.saves;
    if (synced.hadConflict) showToast(t().conflictNotice);
    else showToast(t().onlineSyncBadge);
    render();
  } catch (err) {
    showToast(err?.message || 'Google sync unavailable offline.');
  }
}

async function copyCodeToClipboard(code) {
  const formatted = formatAdventureCode(code);
  try {
    await navigator.clipboard.writeText(formatted);
    showToast(`${t().copiedToast} ${formatted}`);
  } catch {
    showToast(formatted);
  }
}

async function changeLanguage(langKey) {
  if (!LANGUAGES[langKey]) return;
  state.prefs.lang = langKey;
  savePrefs(state.prefs);
  applyThemeAndFont();
  if (state.screen === 'reader' && state.activeSave) {
    const bookId = state.activeSave.bookId || 'book1';
    state.activeBookMap = await loadBookSections(bookId, langKey);
    const raw = state.activeBookMap.get(state.activeSave.currentSectionId);
    if (raw) state.activeSection = state.activeProfile.mutateSection(raw);
  }
  render();
}

function toggleTheme() {
  state.prefs.theme = state.prefs.theme === 'dark' ? 'light' : 'dark';
  savePrefs(state.prefs);
  applyThemeAndFont();
  render();
}

function adjustFontSize(delta) {
  const next = Math.max(0.92, Math.min(1.42, Number(((state.prefs.fontSize || 1.08) + delta).toFixed(2))));
  state.prefs.fontSize = next;
  savePrefs(state.prefs);
  applyThemeAndFont();
  render();
}

// ---------- RENDERERS ----------

function renderTopControls() {
  const s = t();
  return `
    <div class="top-bar">
      <div class="lang-group" role="group" aria-label="${escapeHtml(s.languageLabel)}">
        ${Object.entries(LANGUAGES).map(([key, info]) => `
          <button class="lang-btn ${state.prefs.lang === key ? 'active' : ''}" data-action="set-lang" data-lang="${key}">
            ${info.short}
          </button>
        `).join('')}
      </div>
      <div class="top-controls">
        <button class="icon-pill" data-action="toggle-theme" aria-label="${escapeHtml(s.themeLabel)}">
          ${state.prefs.theme === 'dark' ? '🔥 ' + escapeHtml(s.themeDark) : '📜 ' + escapeHtml(s.themeLight)}
        </button>
      </div>
    </div>
  `;
}

function renderInstallBanner() {
  if (!shouldShowInstallBanner()) return '';
  const s = t();
  return `
    <section class="install-banner" aria-label="${escapeHtml(s.installTitle)}">
      <div class="install-banner-top">
        <div>
          <p class="install-banner-title">📲 ${escapeHtml(s.installTitle)}</p>
          <p class="install-banner-desc">${escapeHtml(s.installDesc)}</p>
        </div>
        <button class="icon-pill" style="min-width:40px;min-height:40px;padding:0 10px;" data-action="dismiss-install" aria-label="${escapeHtml(s.dismissBtn)}">✕</button>
      </div>
      <div class="install-banner-actions">
        ${state.deferredInstallPrompt ? `<button class="btn btn-primary" style="flex:1;" data-action="trigger-install">${escapeHtml(s.installBtn)}</button>` : ''}
        <button class="btn btn-ghost" style="flex:1;" data-action="open-modal" data-modal="install">${escapeHtml(s.installGuideBtn)}</button>
      </div>
    </section>
  `;
}

function renderGateway() {
  const s = t();
  const legacy = evaluateHeroLegacy(state.saves);
  const activeBook1 = state.saves.find((sv) => (sv.bookId || 'book1') === 'book1' && sv.status === 'ACTIVE');

  return `
    ${renderTopControls()}
    ${renderInstallBanner()}

    <header class="hero-banner">
      <img src="./assets/images/hero_peak.jpg" alt="${escapeHtml(s.book1Title)}" />
      <div class="hero-overlay">
        <span class="hero-tag">${escapeHtml(s.seriesSubtitle)}</span>
        <div style="display:flex;align-items:baseline;gap:8px;flex-wrap:wrap;">
          <h1 class="hero-title">${escapeHtml(s.appName)}</h1>
          <span style="font-family:var(--font-mono);font-size:0.74rem;font-weight:700;color:#ffe5ae;background:rgba(18,15,13,0.68);border:1px solid rgba(212,167,86,0.55);padding:2px 8px;border-radius:999px;text-transform:none;letter-spacing:0.01em;">${escapeHtml(PWA_BUILD_VERSION)}</span>
        </div>
        <p class="hero-sub">${escapeHtml(state.cloudUser ? s.onlineSyncBadge : s.offlineModeBadge)}</p>
      </div>
    </header>

    <!-- Offline-First & Optional Google Cloud Bar -->
    <div class="card">
      <div style="display:flex;align-items:center;justify-content:space-between;gap:10px;flex-wrap:wrap;">
        <span class="badge ${state.cloudUser ? 'emerald' : 'gold'}">
          ${state.cloudUser ? '☁️ ' + escapeHtml(s.onlineSyncBadge) : '⚡ ' + escapeHtml(s.offlineModeBadge)}
        </span>
        <button class="btn btn-outline" style="min-height:44px;padding:8px 14px;" data-action="google-sync">
          ${state.cloudUser ? escapeHtml(s.googleSyncOutBtn) : '☁️ ' + escapeHtml(s.googleSyncBtn)}
        </button>
      </div>
    </div>

    <!-- Book I Card -->
    <section class="card gold-border">
      <span class="badge gold">${escapeHtml(s.book1Badge)}</span>
      <h2 class="prose-title" style="margin-top:8px;">${escapeHtml(s.book1Title)}</h2>
      <p class="muted" style="margin:0 0 14px;">${escapeHtml(s.book1Sub)}</p>
      <div style="display:flex;flex-direction:column;gap:10px;">
        ${activeBook1 ? `
          <button class="btn btn-primary btn-full" data-action="resume-save" data-id="${escapeHtml(activeBook1.id)}">
            ▶ ${escapeHtml(s.continueAdventure)} — ${escapeHtml(activeBook1.heroName)} (§${createMutationProfile(activeBook1.adventureCode, 400).displayNumber(activeBook1.currentSectionId)})
          </button>
        ` : ''}
        <button class="btn ${activeBook1 ? 'btn-ghost' : 'btn-primary'} btn-full" data-action="start-create" data-book="book1">
          ⚔️ ${escapeHtml(s.newAdventure)}
        </button>
      </div>
    </section>

    <!-- Book II Prologue & Hero Legacy Card -->
    <section class="card">
      <div class="book-row">
        <img class="book-thumb" src="./assets/images/book2_cover.jpg" alt="${escapeHtml(s.book2Title)}" />
        <div style="flex:1;min-width:0;">
          <span class="badge crimson">${escapeHtml(s.book2Badge)}</span>
          <h3 class="prose-title" style="font-size:1.15rem;margin:6px 0 4px;">${escapeHtml(s.book2Title)}</h3>
          <p class="muted" style="margin:0;">${escapeHtml(s.book2Sub)}</p>
        </div>
      </div>

      <div class="divider"></div>
      <p class="section-heading" style="margin-top:0;">🏅 ${escapeHtml(s.legacyTitle)}</p>
      ${legacy.isPerfectEarned
        ? `<p style="color:var(--emerald);font-weight:700;font-size:0.86rem;margin:0 0 12px;">✓ ${escapeHtml(s.legacyUnlocked)}</p>`
        : `
          <p class="muted" style="margin:0 0 8px;">${escapeHtml(s.legacyLocked)}</p>
          <div class="check-row ${legacy.beatBookOneWithVitality ? 'done' : ''}"><span>${legacy.beatBookOneWithVitality ? '✓' : '○'}</span><span>${escapeHtml(s.legacyReq1)}</span></div>
          <div class="check-row ${legacy.gatheredRelics ? 'done' : ''}"><span>${legacy.gatheredRelics ? '✓' : '○'}</span><span>${escapeHtml(s.legacyReq2)}</span></div>
          <div class="check-row ${legacy.masteredBattleAndTrail ? 'done' : ''}"><span>${legacy.masteredBattleAndTrail ? '✓' : '○'}</span><span>${escapeHtml(s.legacyReq3)}</span></div>
        `
      }
      <button class="btn btn-crimson btn-full" style="margin-top:10px;" data-action="play-book2-prologue">
        🔥 ${escapeHtml(s.playPrologue)}
      </button>
    </section>

    <!-- Saved Bookmarks -->
    <p class="section-heading">🔖 ${escapeHtml(s.savedBookmarks)}</p>
    ${state.saves.length === 0 ? `
      <div class="card"><p class="muted" style="margin:0;">${escapeHtml(s.noBookmarks)}</p></div>
    ` : state.saves.map((sv) => {
      const isPrologue = sv.bookId === 'book2_prologue';
      const maxId = isPrologue ? 10 : 400;
      const dispSec = createMutationProfile(sv.adventureCode, maxId).displayNumber(sv.currentSectionId);
      const statusClass = sv.status === 'VICTORY' ? 'emerald' : sv.status === 'DEFEAT' ? 'crimson' : 'gold';
      const statusLabel = sv.status === 'VICTORY' ? s.statusVictory : sv.status === 'DEFEAT' ? s.statusDefeat : s.statusActive;
      return `
        <div class="card">
          <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;margin-bottom:8px;">
            <div>
              <strong>${escapeHtml(sv.heroName)}</strong>
              <span class="muted"> • ${isPrologue ? 'Livro II (Prólogo)' : 'Livro I'} • §${dispSec}</span>
            </div>
            <span class="badge ${statusClass}">${escapeHtml(statusLabel)}</span>
          </div>
          <div class="muted" style="font-family:var(--font-mono);margin-bottom:10px;">
            ${escapeHtml(s.adventureCodeTitle)}: <strong>${escapeHtml(formatAdventureCode(sv.adventureCode))}</strong> • ❤️ ${sv.currentStamina}/${sv.initialStamina}
          </div>
          <div class="btn-row">
            <button class="btn btn-primary" data-action="resume-save" data-id="${escapeHtml(sv.id)}">${escapeHtml(s.continueAdventure)}</button>
            <button class="btn btn-outline" style="flex:0 0 auto;" data-action="delete-save" data-id="${escapeHtml(sv.id)}">${escapeHtml(s.deleteBtn)}</button>
          </div>
        </div>
      `;
    }).join('')}

    <!-- Footer Actions: Install & About/Privacy -->
    <div style="display:flex;flex-direction:column;gap:10px;margin-top:12px;">
      ${!isStandaloneMode() ? `
        <button class="btn btn-ghost btn-full" data-action="open-modal" data-modal="install">📲 ${escapeHtml(s.installTitle)}</button>
      ` : ''}
      <button class="btn btn-outline btn-full" data-action="open-modal" data-modal="about">🛡️ ${escapeHtml(s.aboutPrivacyBtn)}</button>
    </div>
  `;
}

function renderCharacterCreation() {
  const s = t();
  const st = state.draftStats;
  return `
    ${renderTopControls()}
    <div class="card gold-border">
      <h1 class="prose-title">${escapeHtml(s.heroCreationTitle)}</h1>
      <p class="muted" style="margin:0 0 14px;">${escapeHtml(s.heroCreationSub)}</p>

      <div class="field-group">
        <label class="field-label" for="hero-name-input">${escapeHtml(s.heroNameLabel)}</label>
        <input id="hero-name-input" class="text-input" type="text" maxlength="28" value="${escapeHtml(state.draftName)}" placeholder="${escapeHtml(s.defaultHeroName)}" />
      </div>

      <div class="field-group">
        <label class="field-label" for="adv-code-input">${escapeHtml(s.codeLabel)}</label>
        <input id="adv-code-input" class="text-input mono" type="text" maxlength="9" value="${escapeHtml(state.draftCode)}" placeholder="${escapeHtml(s.codePlaceholder)}" />
        ${state.draftCodeError ? `<span style="color:var(--crimson);font-size:0.82rem;font-weight:700;">${escapeHtml(state.draftCodeError)}</span>` : ''}
      </div>

      <div class="stats-grid">
        <div class="stat-box">
          <span class="label">${escapeHtml(s.skill)}</span>
          <span class="value" style="color:var(--gold);">${st.skill}</span>
          <span class="muted" style="display:block;font-size:0.72rem;">1d6(${st.dice.skillDie})+6</span>
        </div>
        <div class="stat-box">
          <span class="label">${escapeHtml(s.stamina)}</span>
          <span class="value" style="color:var(--emerald);">${st.stamina}</span>
          <span class="muted" style="display:block;font-size:0.72rem;">2d6(${st.dice.staminaD1}+${st.dice.staminaD2})+12</span>
        </div>
        <div class="stat-box">
          <span class="label">${escapeHtml(s.luck)}</span>
          <span class="value" style="color:var(--text);">${st.luck}</span>
          <span class="muted" style="display:block;font-size:0.72rem;">1d6(${st.dice.luckDie})+6</span>
        </div>
      </div>

      <button class="btn btn-ghost btn-full" style="margin-bottom:12px;" data-action="reroll-stats">🎲 ${escapeHtml(s.rerollStats)}</button>

      <p class="muted" style="margin:0 0 6px;">${escapeHtml(s.startingKit)}</p>
      <p class="muted" style="margin:0 0 16px;">✦ ${escapeHtml(s.mutableNote)}</p>

      <div style="display:flex;flex-direction:column;gap:10px;">
        <button class="btn btn-primary btn-full" data-action="embark">⚔️ ${escapeHtml(s.embark)}</button>
        <button class="btn btn-outline btn-full" data-action="go-gateway">← ${escapeHtml(s.back)}</button>
      </div>
    </div>
  `;
}

function renderCombatArena() {
  const s = t();
  const cs = state.combatState;
  const save = state.activeSave;
  const combat = state.activeSection.combat;
  const weaponBonus = getBestWeaponBonus(save.items);
  const portrait = getBossPortrait(cs.enemy.name);
  const heroPct = Math.max(0, Math.min(100, Math.round((save.currentStamina / save.initialStamina) * 100)));
  const enemyMax = Math.max(cs.enemy.stamina, cs.enemyStamina, 1);
  const enemyPct = Math.max(0, Math.min(100, Math.round((cs.enemyStamina / enemyMax) * 100)));
  const canFlee = combat.canFleeAfterRound > 0 && cs.round >= combat.canFleeAfterRound && !cs.finished && !cs.pendingOutcome;

  return `
    <section class="card crimson-border">
      <div class="combat-header">
        <div>
          <span class="badge crimson">⚔️ ${escapeHtml(s.combatTitle)} • ${escapeHtml(s.roundLabel)} ${cs.round}</span>
        </div>
        <button class="fast-chip ${state.prefs.fastCombat ? 'active' : ''}" data-action="toggle-fast-combat">
          ⚡ ${escapeHtml(s.fastCombat)}
        </button>
      </div>

      ${portrait ? `
        <div class="hero-banner compact" style="margin-bottom:12px;">
          <img src="${portrait}" alt="${escapeHtml(cs.enemy.name)}" />
          <div class="hero-overlay">
            <span class="hero-tag">${escapeHtml(cs.enemy.title || '')}</span>
            <h3 class="hero-title" style="font-size:1.2rem;">${escapeHtml(cs.enemy.name)}</h3>
          </div>
        </div>
      ` : ''}

      <div class="combatants-grid">
        <div class="combatant-box">
          <strong style="display:block;font-size:0.9rem;">${escapeHtml(save.heroName)}</strong>
          <span class="muted" style="font-size:0.76rem;">${escapeHtml(s.skill)} ${save.currentSkill}${weaponBonus > 0 ? `+${weaponBonus}` : ''}</span>
          <div style="font-weight:800;margin-top:4px;color:var(--emerald);">❤️ ${save.currentStamina}/${save.initialStamina}</div>
          <div class="bar-track"><div class="bar-fill" style="width:${heroPct}%;background:var(--emerald);"></div></div>
        </div>
        <div class="combatant-box">
          <strong style="display:block;font-size:0.9rem;">${escapeHtml(cs.enemy.name)}</strong>
          <span class="muted" style="font-size:0.76rem;">${escapeHtml(s.skill)} ${cs.enemy.skill}</span>
          <div style="font-weight:800;margin-top:4px;color:var(--crimson);">💀 ${cs.enemyStamina}/${enemyMax}</div>
          <div class="bar-track"><div class="bar-fill" style="width:${enemyPct}%;background:var(--crimson);"></div></div>
        </div>
      </div>

      ${cs.lastRound ? `
        <div class="dice-row" aria-label="Dados da rodada">
          <div style="text-align:center;">
            <span class="muted" style="display:block;font-size:0.72rem;margin-bottom:4px;">${escapeHtml(s.heroLabel)} (${cs.lastRound.heroPower})</span>
            <span class="die emerald">${cs.lastRound.heroRoll.d1}</span>
            <span class="die emerald">${cs.lastRound.heroRoll.d2}</span>
          </div>
          <span style="font-weight:800;color:var(--muted);">VS</span>
          <div style="text-align:center;">
            <span class="muted" style="display:block;font-size:0.72rem;margin-bottom:4px;">${escapeHtml(cs.enemy.name)} (${cs.lastRound.enemyPower})</span>
            <span class="die crimson">${cs.lastRound.enemyRoll.d1}</span>
            <span class="die crimson">${cs.lastRound.enemyRoll.d2}</span>
          </div>
        </div>
      ` : ''}

      ${cs.summary ? `
        <div class="round-summary ${cs.summaryTone}">${escapeHtml(cs.summary)}</div>
      ` : ''}

      ${cs.finished ? `
        <button class="btn btn-emerald btn-full" data-action="combat-advance">
          ✓ ${escapeHtml(s.combatVictory)} (§${state.activeProfile.displayNumber(combat.winNextSection)})
        </button>
      ` : cs.pendingOutcome ? `
        <div style="display:flex;flex-direction:column;gap:8px;">
          <button class="btn btn-primary btn-full" data-action="combat-luck" data-use="1">
            🍀 ${escapeHtml(cs.pendingOutcome === 'HERO_HIT' ? s.luckAttackOffer : s.luckDefendOffer)} (${save.currentLuck})
          </button>
          <button class="btn btn-ghost btn-full" data-action="combat-luck" data-use="0">
            ${escapeHtml(s.skipLuckBtn)}
          </button>
        </div>
      ` : `
        <div style="display:flex;flex-direction:column;gap:8px;">
          <button class="btn btn-crimson btn-full" data-action="combat-attack" ${cs.rolling ? 'disabled' : ''}>
            ⚔️ ${cs.rolling ? '...' : escapeHtml(s.attackBtn)}
          </button>
          ${canFlee ? `
            <button class="btn btn-outline btn-full" data-action="combat-flee">
              🏃 ${escapeHtml(s.fleeBtn)}
            </button>
          ` : ''}
        </div>
      `}
    </section>
  `;
}

function renderStoryLuckTest() {
  const s = t();
  const lt = state.activeSection.luckTest;
  const ls = state.luckState;
  return `
    <section class="card gold-border">
      <span class="badge gold">🍀 ${escapeHtml(s.luckTestTitle)}</span>
      <p style="margin:10px 0 12px;font-weight:600;">${escapeHtml(lt.prompt)}</p>
      ${!ls ? `
        <button class="btn btn-primary btn-full" data-action="story-luck-roll">
          🎲 ${escapeHtml(s.luckTestBtn)} (${state.activeSave.currentLuck})
        </button>
      ` : `
        <div class="dice-row">
          <span class="die ${ls.lucky ? 'emerald' : 'crimson'}">${ls.roll.d1}</span>
          <span class="die ${ls.lucky ? 'emerald' : 'crimson'}">${ls.roll.d2}</span>
        </div>
        <button class="btn ${ls.lucky ? 'btn-emerald' : 'btn-crimson'} btn-full" data-action="story-luck-continue">
          ${escapeHtml(ls.lucky ? s.luckTestLucky(ls.roll.total, ls.threshold) : s.luckTestUnlucky(ls.roll.total, ls.threshold))}
        </button>
      `}
    </section>
  `;
}

function renderVictoryOrDefeat() {
  const s = t();
  const save = state.activeSave;
  const isPrologue = save.bookId === 'book2_prologue';
  const legacy = evaluateHeroLegacy(state.saves);

  if (save.status === 'DEFEAT') {
    return `
      <section class="card crimson-border">
        <h2 class="prose-title" style="color:var(--crimson);">💀 ${escapeHtml(s.defeatTitle)}</h2>
        <p class="muted" style="margin:0 0 14px;">${escapeHtml(s.defeatBody)}</p>
        <div style="display:flex;flex-direction:column;gap:10px;">
          <button class="btn btn-primary btn-full" data-action="retry-same-code">
            🔁 ${escapeHtml(s.retrySameCode)} (${escapeHtml(formatAdventureCode(save.adventureCode))})
          </button>
          <button class="btn btn-outline btn-full" data-action="go-gateway">${escapeHtml(s.returnShelf)}</button>
        </div>
      </section>
    `;
  }

  if (save.status === 'VICTORY' && isPrologue) {
    // Book II DLC Lock Screen
    return `
      <section class="card gold-border">
        <div class="book-row" style="margin-bottom:14px;">
          <img class="book-thumb" src="./assets/images/book2_cover.jpg" alt="${escapeHtml(s.book2Title)}" />
          <div style="flex:1;min-width:0;">
            <span class="badge crimson">${escapeHtml(s.book2DlcBadge)}</span>
            <h2 class="prose-title" style="font-size:1.2rem;margin:6px 0 4px;">${escapeHtml(s.book2DlcTitle)}</h2>
            <p class="muted" style="margin:0;">${escapeHtml(s.book2Title)}</p>
          </div>
        </div>
        <p style="margin:0 0 12px;font-size:0.94rem;">${escapeHtml(s.book2Synopsis)}</p>
        <p class="muted" style="margin:0 0 12px;">${escapeHtml(s.book2DlcHook)}</p>
        <div class="card ${legacy.isPerfectEarned ? 'emerald-border' : ''}" style="margin-bottom:14px;">
          <p class="section-heading" style="margin-top:0;">🏅 ${escapeHtml(s.legacyTitle)}</p>
          <p style="margin:0;font-size:0.86rem;color:${legacy.isPerfectEarned ? 'var(--emerald)' : 'var(--muted)'};">
            ${escapeHtml(legacy.isPerfectEarned ? s.legacyUnlocked : s.legacyLocked)}
          </p>
        </div>
        <div style="display:flex;flex-direction:column;gap:10px;">
          <button class="btn btn-ghost btn-full" disabled>🔒 ${escapeHtml(s.book2DlcLockedBtn)}</button>
          <button class="btn btn-primary btn-full" data-action="go-gateway">${escapeHtml(s.returnShelf)}</button>
        </div>
      </section>
    `;
  }

  if (save.status === 'VICTORY') {
    // Book I §400 Post-Victory Hook to Book II Prologue
    return `
      <section class="card emerald-border">
        <span class="badge emerald">🏆 ${escapeHtml(s.victoryTitle)}</span>
        <div class="divider"></div>
        <div class="book-row" style="margin-bottom:12px;">
          <img class="book-thumb" src="./assets/images/book2_cover.jpg" alt="${escapeHtml(s.book2Title)}" />
          <div style="flex:1;min-width:0;">
            <span class="badge crimson">${escapeHtml(s.book2Badge)}</span>
            <h3 class="prose-title" style="font-size:1.18rem;margin:6px 0 4px;">${escapeHtml(s.book2VictoryHookTitle)}</h3>
            <p class="muted" style="margin:0;">${escapeHtml(s.book2VictoryHookBody)}</p>
          </div>
        </div>
        <div style="display:flex;flex-direction:column;gap:10px;">
          <button class="btn btn-crimson btn-full" data-action="play-book2-prologue">
            🔥 ${escapeHtml(s.playPrologue)}
          </button>
          <button class="btn btn-outline btn-full" data-action="go-gateway">${escapeHtml(s.returnShelf)}</button>
        </div>
      </section>
    `;
  }

  return '';
}

function renderReader() {
  const s = t();
  const save = state.activeSave;
  const sec = state.activeSection;
  const dispNum = state.activeProfile.displayNumber(sec.id);
  const actName = save.bookId === 'book2_prologue'
    ? s.book2Title
    : (s.actNames[sec.act] || s.book1Title);
  const bannerImg = getActBannerImage(save.bookId, sec.act);
  const stamPct = Math.max(0, Math.min(100, Math.round((save.currentStamina / save.initialStamina) * 100)));

  const showCombat = Boolean(state.combatState && save.status === 'ACTIVE');
  const showLuck = Boolean(sec.luckTest && !showCombat && save.status === 'ACTIVE');
  const showChoices = !showCombat && !showLuck && save.status === 'ACTIVE' && (sec.choices?.length > 0);

  return `
    <header class="hero-banner compact">
      <img src="${bannerImg}" alt="${escapeHtml(sec.location || actName)}" />
      <div class="hero-overlay">
        <span class="hero-tag">${escapeHtml(actName)} • §${dispNum}</span>
        <h1 class="hero-title" style="font-size:1.3rem;">${escapeHtml(sec.title)}</h1>
        <p class="hero-sub">${escapeHtml(sec.location || '')} • ${escapeHtml(formatAdventureCode(save.adventureCode))}</p>
      </div>
    </header>

    <!-- Compact Hero Status Bar -->
    <div class="stats-grid" style="grid-template-columns:repeat(4,1fr);">
      <div class="stat-box">
        <span class="label">${escapeHtml(s.skill)}</span>
        <span class="value" style="color:var(--gold);">${save.currentSkill}${getBestWeaponBonus(save.items) > 0 ? `+${getBestWeaponBonus(save.items)}` : ''}</span>
      </div>
      <div class="stat-box">
        <span class="label">${escapeHtml(s.stamina)}</span>
        <span class="value" style="color:var(--emerald);">${save.currentStamina}/${save.initialStamina}</span>
        <div class="bar-track"><div class="bar-fill" style="width:${stamPct}%;background:var(--emerald);"></div></div>
      </div>
      <div class="stat-box">
        <span class="label">${escapeHtml(s.luck)}</span>
        <span class="value">${save.currentLuck}/${save.initialLuck}</span>
      </div>
      <button class="stat-box" style="cursor:pointer;color:inherit;font-family:inherit;" data-action="open-modal" data-modal="sheet" aria-label="${escapeHtml(s.goldLedgerTitle)}">
        <span class="label">🪙 ${escapeHtml(s.gold)}</span>
        <span class="value" style="color:var(--gold);">${save.gold}</span>
      </button>
    </div>

    <!-- Narrative Prose -->
    <article class="card">
      ${sec.effects?.goldDelta ? `
        <div style="margin-bottom:10px;">
          <span class="badge ${sec.effects.goldDelta < 0 ? 'crimson' : 'emerald'}">
            ${escapeHtml(sec.effects.goldDelta < 0 ? s.goldSpentBadge(sec.effects.goldDelta, save.gold) : s.goldFoundBadge(sec.effects.goldDelta, save.gold))}
          </span>
        </div>
      ` : ''}
      <p class="prose-body">${escapeHtml(sec.narrative)}</p>
    </article>

    ${showCombat ? renderCombatArena() : ''}
    ${showLuck ? renderStoryLuckTest() : ''}
    ${save.status !== 'ACTIVE' ? renderVictoryOrDefeat() : ''}

    ${showChoices ? `
      <section class="choice-list" aria-label="Escolhas">
        ${sec.choices.map((ch, idx) => {
          const allowed = canTakeChoice(save, ch);
          const targetDisp = state.activeProfile.displayNumber(ch.targetSection);
          let metaHtml = '';
          if (ch.requiredItemId) {
            const info = getItemInfo(ch.requiredItemId, state.prefs.lang);
            const hasIt = save.items.includes(ch.requiredItemId);
            metaHtml += `<span class="choice-meta ${hasIt ? 'ok' : 'locked'}">${escapeHtml(hasIt ? s.hasReq(info.name) : s.requiresItem(info.name))}</span>`;
          }
          if (ch.requiredGold > 0) {
            const hasGold = save.gold >= ch.requiredGold;
            metaHtml += `<span class="choice-meta ${hasGold ? 'ok' : 'locked'}">${escapeHtml(s.requiresGold(ch.requiredGold))}</span>`;
          }
          return `
            <button class="choice-btn" data-action="choose" data-idx="${idx}" ${allowed ? '' : 'disabled'}>
              <div>
                <span>${escapeHtml(ch.label)}</span>
                ${metaHtml}
              </div>
              <span class="section-badge">§${targetDisp}</span>
            </button>
          `;
        }).join('')}
      </section>
    ` : ''}
  `;
}

function renderBottomNav() {
  if (state.screen !== 'reader') {
    bottomNavEl.style.display = 'none';
    appEl.classList.remove('with-bottom-nav');
    return;
  }
  const s = t();
  bottomNavEl.style.display = 'flex';
  appEl.classList.add('with-bottom-nav');
  bottomNavEl.innerHTML = `
    <div class="bottom-nav-inner">
      <button class="nav-tab ${state.modal === 'sheet' ? 'active' : ''}" data-action="open-modal" data-modal="sheet">
        <span>🛡️</span><span>${escapeHtml(s.navSheet)}</span>
      </button>
      <button class="nav-tab ${state.modal === 'journal' ? 'active' : ''}" data-action="open-modal" data-modal="journal">
        <span>📖</span><span>${escapeHtml(s.navJournal)}</span>
      </button>
      <button class="nav-tab ${state.modal === 'pause' ? 'active' : ''}" data-action="open-modal" data-modal="pause">
        <span>⏸️</span><span>${escapeHtml(s.navPause)}</span>
      </button>
    </div>
  `;
}

function renderModal() {
  if (!state.modal) {
    modalRootEl.innerHTML = '';
    return;
  }
  const s = t();
  let title = '';
  let body = '';

  if (state.modal === 'sheet' && state.activeSave) {
    const save = state.activeSave;
    const potions = save.items.filter((id) => id === 'health_potion' || id === 'luck_potion');
    const gearIds = Array.from(new Set(save.items.filter((id) => id !== 'health_potion' && id !== 'luck_potion')));
    const canEat = save.provisions > 0 && save.currentStamina < save.initialStamina && !state.combatState;

    title = `🛡️ ${save.heroName}`;
    body = `
      <div class="code-box">
        <div class="code-value">${escapeHtml(formatAdventureCode(save.adventureCode))}</div>
        <button class="btn btn-primary" data-action="copy-code" data-code="${escapeHtml(save.adventureCode)}">${escapeHtml(s.copyCode)}</button>
      </div>
      <div class="stats-grid">
        <div class="stat-box"><span class="label">${escapeHtml(s.skill)}</span><span class="value">${save.currentSkill}/${save.initialSkill}</span></div>
        <div class="stat-box"><span class="label">${escapeHtml(s.stamina)}</span><span class="value">${save.currentStamina}/${save.initialStamina}</span></div>
        <div class="stat-box"><span class="label">${escapeHtml(s.luck)}</span><span class="value">${save.currentLuck}/${save.initialLuck}</span></div>
      </div>
      <div class="list-item">
        <span>🪙 ${escapeHtml(s.gold)}: <strong>${save.gold}</strong></span>
        <span>🍞 ${escapeHtml(s.provisions)}: <strong>${save.provisions}</strong></span>
      </div>
      <button class="btn btn-emerald btn-full" style="margin-bottom:12px;" data-action="eat-provision" ${canEat ? '' : 'disabled'}>
        🍞 ${escapeHtml(s.eatProvision)}
      </button>

      ${(() => {
        const ledger = buildGoldLedger(save, state.activeBookMap);
        const totalSpent = ledger.filter((e) => e.delta < 0).reduce((acc, e) => acc + Math.abs(e.delta), 0);
        const totalEarned = ledger.filter((e) => e.delta > 0).reduce((acc, e) => acc + e.delta, 0);
        const rows = [...ledger].reverse();
        return `
          <p class="section-heading">🪙 ${escapeHtml(s.goldLedgerTitle)}</p>
          <div class="stats-grid" style="margin-bottom:10px;">
            <div class="stat-box">
              <span class="label">${escapeHtml(s.goldTotalEarned)}</span>
              <span class="value" style="color:var(--emerald);font-size:1rem;">+${totalEarned}</span>
            </div>
            <div class="stat-box">
              <span class="label">${escapeHtml(s.goldTotalSpent)}</span>
              <span class="value" style="color:var(--crimson);font-size:1rem;">−${totalSpent}</span>
            </div>
            <div class="stat-box">
              <span class="label">${escapeHtml(s.goldBalanceLabel)}</span>
              <span class="value" style="color:var(--gold);font-size:1rem;">${save.gold}</span>
            </div>
          </div>
          ${rows.map((entry) => {
            const disp = state.activeProfile?.displayNumber(entry.sectionId) ?? entry.sectionId;
            const rawSec = state.activeBookMap?.get(entry.sectionId);
            const itemNames = (entry.items || []).map((id) => getItemInfo(id, state.prefs.lang).name).join(', ');
            const label = entry.kind === 'initial'
              ? s.goldInitialLabel
              : `§${disp} · ${rawSec?.title || entry.title || ''}${itemNames ? ` (${itemNames})` : ''}`;
            const badgeClass = entry.kind === 'initial' ? 'gold' : (entry.delta < 0 ? 'crimson' : 'emerald');
            const deltaText = entry.delta > 0 ? `+${entry.delta}` : `${entry.delta}`;
            return `
              <div class="list-item">
                <div style="min-width:0;flex:1;">
                  <strong style="display:block;font-size:0.86rem;">${escapeHtml(label)}</strong>
                  <span class="muted" style="font-size:0.78rem;">${escapeHtml(s.goldBalanceLabel)}: ${entry.balance} ${escapeHtml(s.gold)}</span>
                </div>
                <span class="badge ${badgeClass}" style="flex-shrink:0;font-size:0.8rem;">${deltaText} ${escapeHtml(s.gold)}</span>
              </div>
            `;
          }).join('')}
        `;
      })()}

      <p class="section-heading">🧪 ${escapeHtml(s.potions)}</p>
      ${potions.length === 0 ? `<p class="muted">${escapeHtml(s.noPotions)}</p>` : potions.map((pid) => {
        const info = getItemInfo(pid, state.prefs.lang);
        return `
          <div class="list-item">
            <div><strong>${escapeHtml(info.name)}</strong><div class="muted">${escapeHtml(info.desc)}</div></div>
            <button class="btn btn-primary" style="min-height:44px;padding:6px 12px;" data-action="drink-potion" data-potion="${pid}">${escapeHtml(s.drinkPotion)}</button>
          </div>
        `;
      }).join('')}

      <p class="section-heading">⚔️ ${escapeHtml(s.equipment)}</p>
      ${gearIds.map((gid) => {
        const info = getItemInfo(gid, state.prefs.lang);
        return `
          <div class="list-item">
            <div><strong>${escapeHtml(info.name)}</strong><div class="muted">${escapeHtml(info.desc)}</div></div>
          </div>
        `;
      }).join('')}
    `;
  } else if (state.modal === 'journal' && state.activeSave) {
    const save = state.activeSave;
    const visited = [...(save.visitedSectionIds || [])].reverse();
    title = `📖 ${s.journalTitle}`;
    body = `
      <div class="list-item">
        <span>${escapeHtml(s.journalMeta)}: <strong>${visited.length}</strong></span>
        <span>${escapeHtml(s.foesDefeated)}: <strong>${save.enemiesDefeatedCount || 0}</strong></span>
      </div>
      ${visited.map((secId) => {
        const raw = state.activeBookMap?.get(secId);
        const disp = state.activeProfile?.displayNumber(secId) ?? secId;
        return `
          <div class="list-item">
            <div>
              <strong>§${disp} — ${escapeHtml(raw?.title || `${s.sectionWord} ${disp}`)}</strong>
              <div class="muted">${escapeHtml(raw?.location || '')}</div>
            </div>
          </div>
        `;
      }).join('')}
    `;
  } else if (state.modal === 'pause' && state.activeSave) {
    const save = state.activeSave;
    title = `⏸️ ${s.pauseTitle}`;
    body = `
      <p class="section-heading" style="margin-top:0;">${escapeHtml(s.adventureCodeTitle)}</p>
      <div class="code-box">
        <div class="code-value">${escapeHtml(formatAdventureCode(save.adventureCode))}</div>
        <button class="btn btn-primary" data-action="copy-code" data-code="${escapeHtml(save.adventureCode)}">${escapeHtml(s.copyCode)}</button>
      </div>

      <p class="section-heading">${escapeHtml(s.fontSizeLabel)}</p>
      <div class="btn-row" style="margin-bottom:12px;">
        <button class="btn btn-ghost" data-action="font-dec">A−</button>
        <button class="btn btn-ghost" data-action="font-inc">A+</button>
      </div>

      <p class="section-heading">${escapeHtml(s.themeLabel)}</p>
      <button class="btn btn-ghost btn-full" style="margin-bottom:12px;" data-action="toggle-theme">
        ${state.prefs.theme === 'dark' ? '🔥 ' + escapeHtml(s.themeDark) : '📜 ' + escapeHtml(s.themeLight)}
      </button>

      <p class="section-heading">${escapeHtml(s.languageLabel)}</p>
      <div class="btn-row" style="margin-bottom:16px;">
        ${Object.entries(LANGUAGES).map(([key, info]) => `
          <button class="btn ${state.prefs.lang === key ? 'btn-primary' : 'btn-ghost'}" data-action="set-lang" data-lang="${key}">${info.short}</button>
        `).join('')}
      </div>

      <div style="display:flex;flex-direction:column;gap:10px;">
        <button class="btn btn-primary btn-full" data-action="close-modal">▶ ${escapeHtml(s.resumeBtn)}</button>
        <button class="btn btn-ghost btn-full" data-action="open-modal" data-modal="about">🛡️ ${escapeHtml(s.aboutPrivacyBtn)}</button>
        <button class="btn btn-outline btn-full" data-action="go-gateway">🏠 ${escapeHtml(s.saveAndExit)}</button>
      </div>

      <div class="divider"></div>
      <p class="muted" style="text-align:center;margin:0;cursor:pointer;user-select:none;" data-action="about-tap">
        ${escapeHtml(s.aboutTapHint)}
      </p>
    `;
  } else if (state.modal === 'about') {
    title = `🛡️ ${s.aboutPrivacyTitle}`;
    body = `
      <p class="muted" style="margin:0 0 14px;color:var(--gold);font-weight:700;cursor:pointer;user-select:none;" data-action="about-tap">
        ${escapeHtml(s.aboutVersionSubtitle)}
      </p>
      <div class="card">
        <p class="section-heading" style="margin-top:0;">☁️ ${escapeHtml(s.privacyDataTitle)}</p>
        <p style="margin:0;font-size:0.9rem;">${escapeHtml(s.privacyDataBody)}</p>
      </div>
      <div class="card emerald-border">
        <p class="section-heading" style="margin-top:0;color:var(--emerald);">✓ ${escapeHtml(s.privacyUsageTitle)}</p>
        <p style="margin:0;font-size:0.9rem;">${escapeHtml(s.privacyUsageBody)}</p>
      </div>
      <div class="card">
        <p class="section-heading" style="margin-top:0;">🗑️ ${escapeHtml(s.privacyControlTitle)}</p>
        <p style="margin:0;font-size:0.9rem;">${escapeHtml(s.privacyControlBody)}</p>
      </div>
      <div style="display:flex;flex-direction:column;gap:10px;margin-top:12px;">
        <a class="btn btn-ghost btn-full" href="./privacidade.html" target="_blank" rel="noopener noreferrer">
          📄 ${escapeHtml(s.privacyFullPageLink)}
        </a>
        <button class="btn btn-primary btn-full" data-action="close-modal">${escapeHtml(s.closeBtn)}</button>
      </div>
    `;
  } else if (state.modal === 'install') {
    title = `📲 ${s.installModalTitle}`;
    body = `
      ${state.deferredInstallPrompt ? `
        <button class="btn btn-primary btn-full" style="margin-bottom:14px;" data-action="trigger-install">
          📲 ${escapeHtml(s.installBtn)}
        </button>
      ` : ''}
      <div class="card">
        <p class="section-heading" style="margin-top:0;">🤖 ${escapeHtml(s.installAndroidTitle)}</p>
        ${s.installAndroidSteps.map((step) => `<p style="margin:0 0 8px;font-size:0.9rem;">${escapeHtml(step)}</p>`).join('')}
      </div>
      <div class="card">
        <p class="section-heading" style="margin-top:0;">🍎 ${escapeHtml(s.installIosTitle)}</p>
        ${s.installIosSteps.map((step) => `<p style="margin:0 0 8px;font-size:0.9rem;">${escapeHtml(step)}</p>`).join('')}
      </div>
    `;
  } else if (state.modal === 'simulator') {
    const r = state.simResult;
    title = `📊 ${s.simTitle}`;
    body = `
      <button class="btn btn-primary btn-full" style="margin-bottom:14px;" data-action="run-sim" ${state.simRunning ? 'disabled' : ''}>
        ${state.simRunning ? escapeHtml(s.simRunning) : '▶ ' + escapeHtml(s.simRunBtn)}
      </button>
      ${r ? `
        <div class="list-item"><span>${escapeHtml(s.simWinRate)}</span><strong>${r.winPct}%</strong></div>
        <div class="list-item"><span>${escapeHtml(s.simDeathRate)}</span><strong>${r.deathStaminaPct}%</strong></div>
        <div class="list-item"><span>${escapeHtml(s.simAvgSections)}</span><strong>${r.avgSections}</strong></div>
        <div class="list-item"><span>${escapeHtml(s.simAvgFoes)}</span><strong>${r.avgFoes}</strong></div>
        <div class="list-item"><span>${escapeHtml(s.simAvgWinStamina)}</span><strong>${r.avgWinStamina}</strong></div>
        <div class="list-item"><span>${escapeHtml(s.simLegacyRate)}</span><strong style="color:var(--gold);">${r.legacyWinnerPct}%</strong></div>
      ` : ''}
    `;
  }

  modalRootEl.innerHTML = `
    <div class="modal-backdrop" data-action="backdrop-close">
      <div class="modal-sheet" role="dialog" aria-modal="true">
        <div class="modal-header">
          <h2 class="modal-title">${escapeHtml(title)}</h2>
          <button class="icon-pill" style="min-width:44px;min-height:44px;" data-action="close-modal" aria-label="${escapeHtml(s.closeBtn)}">✕</button>
        </div>
        ${body}
      </div>
    </div>
  `;
}

function render() {
  if (state.screen === 'gateway') appEl.innerHTML = renderGateway();
  else if (state.screen === 'create') appEl.innerHTML = renderCharacterCreation();
  else if (state.screen === 'reader') appEl.innerHTML = renderReader();

  renderBottomNav();
  renderModal();
}

// ---------- EVENT DELEGATION ----------

document.addEventListener('input', (e) => {
  if (e.target.id === 'hero-name-input') {
    state.draftName = e.target.value;
  } else if (e.target.id === 'adv-code-input') {
    state.draftCode = e.target.value.toUpperCase();
    state.draftCodeError = '';
  }
});

document.addEventListener('click', async (e) => {
  const el = e.target.closest('[data-action]');
  if (!el) return;
  const action = el.dataset.action;

  if (action === 'backdrop-close' && e.target !== el) return;

  switch (action) {
    case 'set-lang':
      await changeLanguage(el.dataset.lang);
      break;
    case 'toggle-theme':
      toggleTheme();
      break;
    case 'dismiss-install':
      state.prefs.installDismissed = true;
      savePrefs(state.prefs);
      render();
      break;
    case 'trigger-install':
      if (state.deferredInstallPrompt) {
        state.deferredInstallPrompt.prompt();
        await state.deferredInstallPrompt.userChoice;
        state.deferredInstallPrompt = null;
        state.modal = null;
        render();
      }
      break;
    case 'google-sync':
      await handleGoogleSyncAction();
      break;
    case 'start-create':
      startCreateFlow(el.dataset.book || 'book1');
      break;
    case 'play-book2-prologue':
      await startBookTwoPrologueQuick();
      break;
    case 'resume-save': {
      const target = state.saves.find((sv) => sv.id === el.dataset.id);
      if (target) await openSaveInReader(target);
      break;
    }
    case 'delete-save':
      state.saves = deleteLocalSave(el.dataset.id);
      render();
      break;
    case 'reroll-stats':
      state.draftStats = rollInitialStats();
      render();
      break;
    case 'embark':
      await embarkFromCreate();
      break;
    case 'go-gateway':
      state.screen = 'gateway';
      state.modal = null;
      render();
      window.scrollTo({ top: 0, behavior: 'instant' });
      break;
    case 'choose':
      await handleChoiceClick(Number(el.dataset.idx));
      break;
    case 'toggle-fast-combat':
      state.prefs.fastCombat = !state.prefs.fastCombat;
      savePrefs(state.prefs);
      render();
      break;
    case 'combat-attack':
      handleCombatAttack();
      break;
    case 'combat-luck':
      await finalizeCombatDamage(el.dataset.use === '1');
      break;
    case 'combat-flee':
      await handleCombatFlee();
      break;
    case 'combat-advance':
      await enterSection(state.activeSave, state.activeSection.combat.winNextSection);
      break;
    case 'story-luck-roll':
      await handleStoryLuckRoll();
      break;
    case 'story-luck-continue':
      await handleStoryLuckContinue();
      break;
    case 'retry-same-code':
      startCreateFlow(state.activeSave?.bookId || 'book1', state.activeSave?.adventureCode || '');
      break;
    case 'open-modal':
      state.modal = el.dataset.modal;
      renderModal();
      renderBottomNav();
      break;
    case 'close-modal':
    case 'backdrop-close':
      state.modal = null;
      renderModal();
      renderBottomNav();
      break;
    case 'copy-code':
      await copyCodeToClipboard(el.dataset.code);
      break;
    case 'eat-provision': {
      const updated = applyEatProvision(state.activeSave);
      await persistAndMaybeSync(updated);
      render();
      break;
    }
    case 'drink-potion': {
      const updated = applyDrinkPotion(state.activeSave, el.dataset.potion);
      await persistAndMaybeSync(updated);
      render();
      break;
    }
    case 'font-inc':
      adjustFontSize(0.08);
      break;
    case 'font-dec':
      adjustFontSize(-0.08);
      break;
    case 'about-tap':
      state.aboutTaps += 1;
      if (state.aboutTaps >= 7) {
        state.aboutTaps = 0;
        state.modal = 'simulator';
        renderModal();
      }
      break;
    case 'run-sim': {
      state.simRunning = true;
      renderModal();
      const map = await loadBookSections('book1', state.prefs.lang);
      setTimeout(() => {
        state.simResult = runBalanceSimulation(map, 1000);
        state.simRunning = false;
        renderModal();
      }, 30);
      break;
    }
  }
});

// ---------- BOOTSTRAP & PWA LIFECYCLE ----------

window.addEventListener('beforeinstallprompt', (e) => {
  e.preventDefault();
  state.deferredInstallPrompt = e;
  render();
});

window.addEventListener('online', async () => {
  if (state.cloudUser) {
    try {
      const synced = await cloudSync.syncSaves(state.saves);
      state.saves = synced.saves;
      if (synced.hadConflict) showToast(t().conflictNotice);
      render();
    } catch {
      // ignore transient sync failure
    }
  }
});

async function bootstrap() {
  applyThemeAndFont();
  render();

  if ('serviceWorker' in navigator) {
    navigator.serviceWorker.register('./sw.js').catch(() => {});
  }

  // Preload Book I in current language in the background for instant start
  loadBookSections('book1', state.prefs.lang).catch(() => {});

  setTimeout(() => {
    if (splashEl) splashEl.classList.add('hidden');
  }, 450);
}

bootstrap();
