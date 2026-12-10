// Offline-First Local Storage + Conflict Resolver + Optional Firebase Web Google Sync
// - Guest Mode works 100% offline with zero login required.
// - Local saves are ALWAYS preserved on Google Sign-In.
// - On sync conflict, keeps whichever save has greater progress and surfaces a notice.
// - Never hardcodes API keys: optional Firebase Web config is read from window.VALDRIS_FIREBASE_CONFIG.

import { detectDefaultLanguage } from '../i18n/strings.js';

const SAVES_KEY = 'valdris_pwa_saves_v1';
const PREFS_KEY = 'valdris_pwa_prefs_v1';

const DEFAULT_PREFS = {
  lang: detectDefaultLanguage(),
  theme: 'dark', // 'dark' (Tocha) | 'light' (Pergaminho)
  fontSize: 1.08, // rem
  fastCombat: false,
  installDismissed: false,
};

function hasStorage() {
  try {
    return typeof localStorage !== 'undefined';
  } catch {
    return false;
  }
}

export function loadPrefs() {
  if (!hasStorage()) return { ...DEFAULT_PREFS };
  try {
    const raw = localStorage.getItem(PREFS_KEY);
    if (!raw) return { ...DEFAULT_PREFS };
    return { ...DEFAULT_PREFS, ...JSON.parse(raw) };
  } catch {
    return { ...DEFAULT_PREFS };
  }
}

export function savePrefs(prefs) {
  if (!hasStorage()) return;
  try {
    localStorage.setItem(PREFS_KEY, JSON.stringify(prefs));
  } catch {
    // Ignore storage quota issues gracefully
  }
}

export function loadLocalSaves() {
  if (!hasStorage()) return [];
  try {
    const raw = localStorage.getItem(SAVES_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed)
      ? parsed.sort((a, b) => (b.updatedAt || 0) - (a.updatedAt || 0))
      : [];
  } catch {
    return [];
  }
}

export function persistLocalSaves(saves) {
  if (!hasStorage()) return;
  try {
    const sorted = [...saves].sort((a, b) => (b.updatedAt || 0) - (a.updatedAt || 0));
    localStorage.setItem(SAVES_KEY, JSON.stringify(sorted));
  } catch {
    // Ignore quota failures
  }
}

export function upsertLocalSave(save) {
  const saves = loadLocalSaves();
  const idx = saves.findIndex((s) => s.id === save.id);
  if (idx >= 0) saves[idx] = save;
  else saves.unshift(save);
  persistLocalSaves(saves);
  return loadLocalSaves();
}

export function deleteLocalSave(saveId) {
  const saves = loadLocalSaves().filter((s) => s.id !== saveId);
  persistLocalSaves(saves);
  return saves;
}

// Conflict resolution mirroring SaveConflictResolver.kt:
// Higher progress score wins (VICTORY > visited sections > enemies defeated > items > timestamp).
export function progressScore(save) {
  if (!save) return 0;
  const victoryBonus = save.status === 'VICTORY' ? 100000 : 0;
  const visited = new Set(save.visitedSectionIds || []).size;
  const foes = save.enemiesDefeatedCount || 0;
  const items = new Set(save.items || []).size;
  return victoryBonus + visited * 100 + foes * 25 + items * 10;
}

export function mergeLocalAndCloudSaves(localSaves, cloudSaves) {
  const merged = new Map();
  let hadConflict = false;

  for (const s of localSaves) {
    merged.set(s.id, s);
  }
  for (const c of cloudSaves) {
    const existing = merged.get(c.id);
    if (!existing) {
      merged.set(c.id, c);
    } else {
      const localScore = progressScore(existing);
      const cloudScore = progressScore(c);
      if (localScore !== cloudScore || (existing.currentSectionId !== c.currentSectionId)) {
        hadConflict = true;
      }
      if (cloudScore > localScore || (cloudScore === localScore && (c.updatedAt || 0) > (existing.updatedAt || 0))) {
        merged.set(c.id, c);
      }
    }
  }

  return {
    saves: Array.from(merged.values()).sort((a, b) => (b.updatedAt || 0) - (a.updatedAt || 0)),
    hadConflict,
  };
}

// Optional Firebase Web Cloud Sync (loaded dynamically only when window.VALDRIS_FIREBASE_CONFIG is provided)
export class OptionalCloudSync {
  constructor() {
    this.user = null;
    this.app = null;
    this.auth = null;
    this.db = null;
  }

  isConfigured() {
    const cfg = typeof window !== 'undefined' ? window.VALDRIS_FIREBASE_CONFIG : null;
    return Boolean(cfg && cfg.apiKey && cfg.projectId && cfg.authDomain);
  }

  async initIfConfigured() {
    if (!this.isConfigured()) return false;
    if (this.app) return true;
    const cfg = window.VALDRIS_FIREBASE_CONFIG;
    const [{ initializeApp }, authMod, fsMod] = await Promise.all([
      import('https://www.gstatic.com/firebasejs/11.0.2/firebase-app.js'),
      import('https://www.gstatic.com/firebasejs/11.0.2/firebase-auth.js'),
      import('https://www.gstatic.com/firebasejs/11.0.2/firebase-firestore.js'),
    ]);
    this.authMod = authMod;
    this.fsMod = fsMod;
    this.app = initializeApp(cfg);
    this.auth = authMod.getAuth(this.app);
    this.db = fsMod.getFirestore(this.app);
    return true;
  }

  async signInWithGoogle() {
    const ready = await this.initIfConfigured();
    if (!ready) return { ok: false, reason: 'NOT_CONFIGURED' };
    const provider = new this.authMod.GoogleAuthProvider();
    const res = await this.authMod.signInWithPopup(this.auth, provider);
    this.user = res.user;
    return { ok: true, user: this.user };
  }

  async signOut() {
    if (this.auth && this.authMod) {
      await this.authMod.signOut(this.auth);
    }
    this.user = null;
  }

  async syncSaves(localSaves) {
    if (!this.user || !this.db || !this.fsMod || (typeof navigator !== 'undefined' && !navigator.onLine)) {
      return { saves: localSaves, hadConflict: false, synced: false };
    }
    const { collection, getDocs, doc, setDoc } = this.fsMod;
    const colRef = collection(this.db, 'users', this.user.uid, 'saves');
    const snap = await getDocs(colRef);
    const cloudSaves = [];
    snap.forEach((d) => cloudSaves.push({ id: d.id, ...d.data() }));

    const { saves: merged, hadConflict } = mergeLocalAndCloudSaves(localSaves, cloudSaves);
    persistLocalSaves(merged);

    // Push merged saves back to Firestore
    await Promise.all(
      merged.map((save) => setDoc(doc(this.db, 'users', this.user.uid, 'saves', save.id), save, { merge: true }))
    );

    return { saves: merged, hadConflict, synced: true };
  }
}
