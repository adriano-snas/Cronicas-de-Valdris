// Core Fighting Fantasy Rules Engine, Hero Legacy Evaluator & Balance Simulator
// Pure ES module completely decoupled from DOM/UI for easy porting & testing.

import { ITEM_CATALOG } from '../i18n/strings.js';
import { createMutationProfile, generateRandomAdventureCode } from './mutation.js';

export const HERO_LEGACY_THRESHOLDS = {
  MIN_VICTORY_STAMINA: 12,
  MIN_DISTINCT_GEAR_COUNT: 7,
  MIN_FOES_VANQUISHED: 6,
  MIN_SECTIONS_EXPLORED: 24,
};

export function rollD6(rng = Math.random) {
  return Math.floor(rng() * 6) + 1;
}

export function roll2D6(rng = Math.random) {
  const d1 = rollD6(rng);
  const d2 = rollD6(rng);
  return { d1, d2, total: d1 + d2 };
}

export function rollInitialStats(rng = Math.random) {
  const skillDie = rollD6(rng);
  const staminaRoll = roll2D6(rng);
  const luckDie = rollD6(rng);
  return {
    skill: skillDie + 6,
    stamina: staminaRoll.total + 12,
    luck: luckDie + 6,
    dice: { skillDie, staminaD1: staminaRoll.d1, staminaD2: staminaRoll.d2, luckDie },
  };
}

export function getBestWeaponBonus(items = []) {
  let bonus = 0;
  for (const id of items) {
    const def = ITEM_CATALOG[id];
    if (def && def.category === 'WEAPON' && def.skillBonus > bonus) {
      bonus = def.skillBonus;
    }
  }
  return bonus;
}

export function createNewSave({
  bookId = 'book1',
  heroName = 'Aldric',
  stats,
  adventureCode,
  hasHeroLegacy = false,
}) {
  const rolled = stats || rollInitialStats();
  const isPrologue = bookId === 'book2_prologue';
  const bonusSkill = isPrologue && hasHeroLegacy ? 1 : 0;
  const bonusLuck = isPrologue && hasHeroLegacy ? 1 : 0;
  const rawCode = adventureCode || generateRandomAdventureCode();
  const now = Date.now();
  const startingItems = ['basic_sword', 'health_potion'];
  if (isPrologue && hasHeroLegacy) startingItems.push('ember_heirloom');

  return {
    id: `${bookId}_c_${rawCode}_${now.toString(36)}`,
    bookId,
    adventureCode: rawCode,
    heroName: (heroName || 'Aldric').trim() || 'Aldric',
    status: 'ACTIVE', // ACTIVE | VICTORY | DEFEAT
    currentSectionId: 1,
    initialSkill: rolled.skill + bonusSkill,
    currentSkill: rolled.skill + bonusSkill,
    initialStamina: rolled.stamina,
    currentStamina: rolled.stamina,
    initialLuck: rolled.luck + bonusLuck,
    currentLuck: rolled.luck + bonusLuck,
    gold: 10,
    provisions: 10,
    items: startingItems,
    visitedSectionIds: [1],
    appliedEffectSections: [],
    goldLedger: [
      { sectionId: 1, delta: 10, balance: 10, kind: 'initial', title: null, items: [] },
    ],
    enemiesDefeatedCount: 0,
    updatedAt: now,
  };
}

export function applySectionEntry(save, section) {
  if (!save || !section) return save;
  const existingLedger = Array.isArray(save.goldLedger)
    ? [...save.goldLedger]
    : [{ sectionId: 1, delta: 10, balance: 10, kind: 'initial', title: null, items: [] }];
  const next = {
    ...save,
    currentSectionId: section.id,
    items: [...save.items],
    visitedSectionIds: save.visitedSectionIds.includes(section.id)
      ? [...save.visitedSectionIds]
      : [...save.visitedSectionIds, section.id],
    appliedEffectSections: [...(save.appliedEffectSections || [])],
    goldLedger: existingLedger,
    updatedAt: Date.now(),
  };

  if (section.effects && !next.appliedEffectSections.includes(section.id)) {
    const ef = section.effects;
    if (Array.isArray(ef.addItems)) {
      for (const itemId of ef.addItems) {
        const def = ITEM_CATALOG[itemId];
        if (def && (def.category === 'HEALTH_POTION' || def.category === 'LUCK_POTION')) {
          next.items.push(itemId);
        } else if (!next.items.includes(itemId)) {
          next.items.push(itemId);
        }
      }
    }
    if (ef.goldDelta) {
      next.gold = Math.max(0, next.gold + ef.goldDelta);
      next.goldLedger.push({
        sectionId: section.id,
        delta: ef.goldDelta,
        balance: next.gold,
        kind: ef.goldDelta < 0 ? 'spent' : 'found',
        title: section.title || '',
        items: Array.isArray(ef.addItems) ? [...ef.addItems] : [],
      });
    }
    if (ef.provisionsDelta) next.provisions = Math.max(0, next.provisions + ef.provisionsDelta);
    if (ef.staminaDelta) {
      next.currentStamina = Math.max(0, Math.min(next.initialStamina, next.currentStamina + ef.staminaDelta));
    }
    if (ef.skillDelta) {
      next.initialSkill = Math.max(4, next.initialSkill + ef.skillDelta);
      next.currentSkill = Math.max(4, Math.min(next.initialSkill, next.currentSkill + ef.skillDelta));
    }
    if (ef.luckDelta) {
      next.currentLuck = Math.max(0, Math.min(next.initialLuck, next.currentLuck + ef.luckDelta));
    }
    next.appliedEffectSections.push(section.id);
  }

  if (next.currentStamina <= 0 || section.endingType === 'DEATH' || section.endingType === 'DEFEAT') {
    next.currentStamina = 0;
    next.status = 'DEFEAT';
  } else if (section.endingType === 'VICTORY') {
    next.status = 'VICTORY';
  }
  return next;
}

export function canTakeChoice(save, choice) {
  if (!choice) return false;
  if (choice.requiredItemId && !save.items.includes(choice.requiredItemId)) return false;
  if (choice.requiredGold && save.gold < choice.requiredGold) return false;
  return true;
}

export function applyChoiceCosts(save, choice, targetSection = null) {
  const existingLedger = Array.isArray(save.goldLedger)
    ? [...save.goldLedger]
    : [{ sectionId: 1, delta: 10, balance: 10, kind: 'initial', title: null, items: [] }];
  const next = {
    ...save,
    items: [...save.items],
    goldLedger: existingLedger,
    updatedAt: Date.now(),
  };

  // Prevent double-charging when the target section's effects.goldDelta already deducts the gold
  const targetAlreadyDeductsGold = Boolean(
    targetSection &&
    !(save.appliedEffectSections || []).includes(choice.targetSection) &&
    (targetSection.effects?.goldDelta || 0) < 0
  );

  if (choice.requiredGold > 0 && !targetAlreadyDeductsGold) {
    next.gold = Math.max(0, next.gold - choice.requiredGold);
    next.goldLedger.push({
      sectionId: choice.targetSection,
      delta: -choice.requiredGold,
      balance: next.gold,
      kind: 'spent',
      title: choice.label || '',
      items: [],
    });
  }
  if (choice.consumeItem && choice.requiredItemId) {
    const idx = next.items.indexOf(choice.requiredItemId);
    if (idx >= 0) next.items.splice(idx, 1);
  }
  return next;
}

export function buildGoldLedger(save, bookSectionsMap) {
  if (!save) return [];
  if (Array.isArray(save.goldLedger) && save.goldLedger.length > 0) {
    return save.goldLedger;
  }
  // Reconstruct ledger for saves created before goldLedger tracking
  const entries = [
    { sectionId: 1, delta: 10, balance: 10, kind: 'initial', title: null, items: [] },
  ];
  let running = 10;
  for (const secId of save.appliedEffectSections || []) {
    const sec = bookSectionsMap?.get(secId);
    const delta = sec?.effects?.goldDelta || 0;
    if (delta !== 0) {
      running = Math.max(0, running + delta);
      entries.push({
        sectionId: secId,
        delta,
        balance: running,
        kind: delta < 0 ? 'spent' : 'found',
        title: sec.title || '',
        items: Array.isArray(sec.effects?.addItems) ? [...sec.effects.addItems] : [],
      });
    }
  }
  return entries;
}

export function applyEatProvision(save) {
  if (save.provisions <= 0 || save.currentStamina >= save.initialStamina) return save;
  return {
    ...save,
    provisions: save.provisions - 1,
    currentStamina: Math.min(save.initialStamina, save.currentStamina + 4),
    updatedAt: Date.now(),
  };
}

export function applyDrinkPotion(save, potionId) {
  const idx = save.items.indexOf(potionId);
  if (idx < 0) return save;
  const items = [...save.items];
  items.splice(idx, 1);
  if (potionId === 'health_potion') {
    return { ...save, items, currentStamina: save.initialStamina, updatedAt: Date.now() };
  }
  if (potionId === 'luck_potion') {
    const newInitial = save.initialLuck + 1;
    return { ...save, items, initialLuck: newInitial, currentLuck: newInitial, updatedAt: Date.now() };
  }
  return save;
}

export function resolveCombatRound(save, enemy, rng = Math.random) {
  const heroRoll = roll2D6(rng);
  const enemyRoll = roll2D6(rng);
  const weaponBonus = getBestWeaponBonus(save.items);
  const heroPower = heroRoll.total + save.currentSkill + weaponBonus;
  const enemyPower = enemyRoll.total + enemy.skill;

  let outcome = 'TIE';
  if (heroPower > enemyPower) outcome = 'HERO_HIT';
  else if (enemyPower > heroPower) outcome = 'ENEMY_HIT';

  return {
    heroRoll,
    enemyRoll,
    weaponBonus,
    heroPower,
    enemyPower,
    outcome,
  };
}

export function applyCombatDamage({
  save,
  enemyStamina,
  outcome,
  useLuck = false,
  rng = Math.random,
}) {
  let nextSave = { ...save, updatedAt: Date.now() };
  let nextEnemyStamina = enemyStamina;
  let luckResult = null;
  let damageDealt = 0;

  if (outcome === 'HERO_HIT') {
    damageDealt = 2;
    if (useLuck && nextSave.currentLuck > 0) {
      const roll = roll2D6(rng);
      const lucky = roll.total <= nextSave.currentLuck;
      nextSave.currentLuck = Math.max(0, nextSave.currentLuck - 1);
      damageDealt = lucky ? 4 : 1;
      luckResult = { roll, lucky, mode: 'ATTACK' };
    }
    nextEnemyStamina = Math.max(0, nextEnemyStamina - damageDealt);
  } else if (outcome === 'ENEMY_HIT') {
    damageDealt = 2;
    if (useLuck && nextSave.currentLuck > 0) {
      const roll = roll2D6(rng);
      const lucky = roll.total <= nextSave.currentLuck;
      nextSave.currentLuck = Math.max(0, nextSave.currentLuck - 1);
      damageDealt = lucky ? 1 : 3;
      luckResult = { roll, lucky, mode: 'DEFEND' };
    }
    nextSave.currentStamina = Math.max(0, nextSave.currentStamina - damageDealt);
    if (nextSave.currentStamina <= 0) {
      nextSave.status = 'DEFEAT';
    }
  }

  return {
    save: nextSave,
    enemyStamina: nextEnemyStamina,
    damageDealt,
    luckResult,
  };
}

export function resolveStoryLuckTest(save, rng = Math.random) {
  const roll = roll2D6(rng);
  const lucky = save.currentLuck > 0 && roll.total <= save.currentLuck;
  const nextSave = {
    ...save,
    currentLuck: Math.max(0, save.currentLuck - 1),
    updatedAt: Date.now(),
  };
  return { save: nextSave, roll, lucky, threshold: save.currentLuck };
}

export function evaluateHeroLegacy(saves = []) {
  const victorious = saves.filter((s) => (s.bookId || 'book1') === 'book1' && s.status === 'VICTORY');
  if (victorious.length === 0) {
    return {
      beatBookOneWithVitality: false,
      gatheredRelics: false,
      masteredBattleAndTrail: false,
      completedCount: 0,
      isPerfectEarned: false,
    };
  }

  let best = null;
  for (const save of victorious) {
    const vitalityMet = save.currentStamina >= HERO_LEGACY_THRESHOLDS.MIN_VICTORY_STAMINA;
    const itemsSet = new Set(save.items || []);
    const hasLightRelic = itemsSet.has('amulet_of_dawn') || itemsSet.has('starlight_prism');
    const hasGrimoire = itemsSet.has('ancient_grimoire');
    let distinctGear = 0;
    for (const id of itemsSet) {
      const def = ITEM_CATALOG[id];
      if (def && (def.category === 'WEAPON' || def.category === 'KEY_RELIC')) distinctGear++;
    }
    const relicsMet = hasLightRelic && hasGrimoire && distinctGear >= HERO_LEGACY_THRESHOLDS.MIN_DISTINCT_GEAR_COUNT;
    const exploredCount = new Set(save.visitedSectionIds || []).size;
    const battleAndTrailMet =
      (save.enemiesDefeatedCount || 0) >= HERO_LEGACY_THRESHOLDS.MIN_FOES_VANQUISHED &&
      exploredCount >= HERO_LEGACY_THRESHOLDS.MIN_SECTIONS_EXPLORED;

    const completedCount = (vitalityMet ? 1 : 0) + (relicsMet ? 1 : 0) + (battleAndTrailMet ? 1 : 0);
    const candidate = {
      beatBookOneWithVitality: vitalityMet,
      gatheredRelics: relicsMet,
      masteredBattleAndTrail: battleAndTrailMet,
      completedCount,
      isPerfectEarned: completedCount === 3,
    };
    if (!best || candidate.completedCount > best.completedCount) {
      best = candidate;
    }
  }
  return best;
}

// 1,000-run automated Balance Simulator for Book I (hidden settings menu tool)
export function runBalanceSimulation(bookSectionsMap, runs = 1000) {
  let wins = 0;
  let deathsByStamina = 0;
  let totalSections = 0;
  let totalFoes = 0;
  let totalWinStamina = 0;
  let legacyWinners = 0;

  for (let i = 0; i < runs; i++) {
    const code = generateRandomAdventureCode();
    const profile = createMutationProfile(code, 400);
    let save = createNewSave({ bookId: 'book1', heroName: 'Sim', adventureCode: code });
    let steps = 0;

    while (save.status === 'ACTIVE' && steps < 240) {
      steps++;
      const rawSection = bookSectionsMap.get(save.currentSectionId);
      if (!rawSection) break;
      const section = profile.mutateSection(rawSection);
      save = applySectionEntry(save, section);
      if (save.status !== 'ACTIVE') break;

      // Smart healing between encounters
      while (save.provisions > 0 && save.currentStamina <= save.initialStamina - 4) {
        save = applyEatProvision(save);
      }
      if (save.currentStamina <= Math.floor(save.initialStamina * 0.45) && save.items.includes('health_potion')) {
        save = applyDrinkPotion(save, 'health_potion');
      }

      if (section.combat && section.combat.enemies?.length) {
        for (const enemy of section.combat.enemies) {
          let eStam = enemy.stamina;
          let rounds = 0;
          while (eStam > 0 && save.currentStamina > 0 && rounds < 60) {
            rounds++;
            const round = resolveCombatRound(save, enemy);
            const shouldUseLuck =
              (round.outcome === 'HERO_HIT' && eStam <= 4 && save.currentLuck >= 8) ||
              (round.outcome === 'ENEMY_HIT' && save.currentStamina <= 6 && save.currentLuck >= 7);
            const res = applyCombatDamage({
              save,
              enemyStamina: eStam,
              outcome: round.outcome,
              useLuck: shouldUseLuck,
            });
            save = res.save;
            eStam = res.enemyStamina;
          }
          if (save.currentStamina <= 0) {
            save.status = 'DEFEAT';
            break;
          }
          save.enemiesDefeatedCount += 1;
        }
        if (save.status !== 'ACTIVE') break;
        save.currentSectionId = section.combat.winNextSection;
        continue;
      }

      if (section.luckTest) {
        const res = resolveStoryLuckTest(save);
        save = res.save;
        save.currentSectionId = res.lucky ? section.luckTest.luckySection : section.luckTest.unluckySection;
        continue;
      }

      const available = (section.choices || []).filter((c) => canTakeChoice(save, c));
      if (available.length === 0) {
        save.status = 'DEFEAT';
        break;
      }
      // Prefer unvisited choices or key item choices to emulate attentive player
      const unvisited = available.filter((c) => !save.visitedSectionIds.includes(c.targetSection));
      const pool = unvisited.length ? unvisited : available;
      const keyed = pool.filter((c) => c.requiredItemId);
      const pickPool = keyed.length ? keyed : pool;
      const picked = pickPool[Math.floor(Math.random() * pickPool.length)];
      save = applyChoiceCosts(save, picked, bookSectionsMap.get(picked.targetSection));
      save.currentSectionId = picked.targetSection;
    }

    totalSections += new Set(save.visitedSectionIds).size;
    totalFoes += save.enemiesDefeatedCount;
    if (save.status === 'VICTORY') {
      wins++;
      totalWinStamina += save.currentStamina;
      if (evaluateHeroLegacy([save]).isPerfectEarned) {
        legacyWinners++;
      }
    } else if (save.currentStamina <= 0) {
      deathsByStamina++;
    }
  }

  return {
    runs,
    winPct: ((wins / runs) * 100).toFixed(1),
    deathStaminaPct: ((deathsByStamina / runs) * 100).toFixed(1),
    avgSections: (totalSections / runs).toFixed(1),
    avgFoes: (totalFoes / runs).toFixed(1),
    avgWinStamina: wins > 0 ? (totalWinStamina / wins).toFixed(1) : '0.0',
    legacyWinnerPct: wins > 0 ? ((legacyWinners / wins) * 100).toFixed(1) : '0.0',
  };
}
