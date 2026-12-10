// Crônica Mutável — Deterministic Adventure Code (XXXX-XXXX) & Bijection Engine
// Mirrors RunMutationEngine.kt:
//  - Base32 unambiguous alphabet (32 chars, no I/O/0/1)
//  - §1 and §400 anchored; §2..§399 bijectively remapped per code
//  - Choice order deterministically shuffled per (seed, sectionId)
//  - Non-boss enemies receive seeded variance (±1 SKILL in [5..11], ±2 STAMINA in [4..16])

const CODE_ALPHABET = '23456789ABCDEFGHJKLMNPQRSTUVWXYZ';
const CODE_LENGTH = 8;
const MAX_SECTION_ID = 400;

function fnv1a32(str) {
  let h = 0x811c9dc5;
  for (let i = 0; i < str.length; i++) {
    h ^= str.charCodeAt(i);
    h = Math.imul(h, 0x01000193);
  }
  return h >>> 0;
}

function mulberry32(seed) {
  let a = seed >>> 0;
  return function next() {
    a |= 0;
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

function mixSeed(baseSeed, sectionId, salt) {
  let z = (baseSeed ^ Math.imul(sectionId, 0x9e3779b1) ^ salt) >>> 0;
  z = Math.imul(z ^ (z >>> 16), 0x85ebca6b) >>> 0;
  z = Math.imul(z ^ (z >>> 13), 0xc2b2ae35) >>> 0;
  return (z ^ (z >>> 16)) >>> 0;
}

export function normalizeAdventureCode(input) {
  if (!input || typeof input !== 'string') return null;
  const stripped = input.trim().toUpperCase().replace(/[-\s]/g, '');
  if (stripped.length !== CODE_LENGTH) return null;
  for (let i = 0; i < stripped.length; i++) {
    if (!CODE_ALPHABET.includes(stripped[i])) return null;
  }
  return stripped;
}

export function formatAdventureCode(rawCode8) {
  const clean = normalizeAdventureCode(rawCode8);
  if (!clean) return String(rawCode8 || '').toUpperCase();
  return `${clean.slice(0, 4)}-${clean.slice(4, 8)}`;
}

export function generateRandomAdventureCode() {
  let out = '';
  for (let i = 0; i < CODE_LENGTH; i++) {
    out += CODE_ALPHABET[Math.floor(Math.random() * CODE_ALPHABET.length)];
  }
  return out;
}

export function isMajorBoss(enemy) {
  const lower = (enemy?.name || '').toLowerCase();
  return lower.includes('malakor') || lower.includes('general') || lower.includes('troll');
}

export function createMutationProfile(codeInput, maxSectionId = MAX_SECTION_ID) {
  const rawCode = normalizeAdventureCode(codeInput) || generateRandomAdventureCode();
  const seed = fnv1a32(`VALDRIS_CODE_V1:${rawCode}`);

  // Build bijective mapping over 2..(maxSectionId - 1), keeping 1 and maxSectionId anchored
  const canonicalToDisplay = new Array(maxSectionId + 1);
  for (let i = 0; i <= maxSectionId; i++) canonicalToDisplay[i] = i;

  if (maxSectionId >= 4) {
    const interior = [];
    for (let i = 2; i < maxSectionId; i++) interior.push(i);
    const rng = mulberry32(seed);
    for (let i = interior.length - 1; i > 0; i--) {
      const j = Math.floor(rng() * (i + 1));
      const tmp = interior[i];
      interior[i] = interior[j];
      interior[j] = tmp;
    }
    for (let idx = 0; idx < interior.length; idx++) {
      canonicalToDisplay[idx + 2] = interior[idx];
    }
    canonicalToDisplay[1] = 1;
    canonicalToDisplay[maxSectionId] = maxSectionId;
  }

  return {
    rawCode,
    adventureCode: formatAdventureCode(rawCode),
    seed,
    maxSectionId,

    displayNumber(canonicalId) {
      if (canonicalId >= 1 && canonicalId <= maxSectionId) {
        return canonicalToDisplay[canonicalId];
      }
      return canonicalId;
    },

    mutateSection(section) {
      if (!section) return null;
      let choices = Array.isArray(section.choices) ? [...section.choices] : [];
      if (choices.length > 1) {
        const choiceRng = mulberry32(mixSeed(seed, section.id, 0x51a79e37));
        for (let i = choices.length - 1; i > 0; i--) {
          const j = Math.floor(choiceRng() * (i + 1));
          const tmp = choices[i];
          choices[i] = choices[j];
          choices[j] = tmp;
        }
      }

      let combat = section.combat || null;
      if (combat && Array.isArray(combat.enemies)) {
        const combatRng = mulberry32(mixSeed(seed, section.id, 0x2c1b3c6d));
        const enemies = combat.enemies.map((enemy) => {
          if (isMajorBoss(enemy)) return { ...enemy };
          const skillDelta = Math.floor(combatRng() * 3) - 1; // -1, 0, +1
          const staminaDelta = Math.floor(combatRng() * 5) - 2; // -2..+2
          return {
            ...enemy,
            skill: Math.max(5, Math.min(11, enemy.skill + skillDelta)),
            stamina: Math.max(4, Math.min(16, enemy.stamina + staminaDelta)),
          };
        });
        combat = { ...combat, enemies };
      }

      return { ...section, choices, combat };
    },
  };
}
