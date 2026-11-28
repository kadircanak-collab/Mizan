/* ==========================================================================
   Mizan Web UI — Live Client for FastAPI /api/v1/...
   ========================================================================== */

const CUSTOM_ICON_KEYS = new Set([
  "ic_food_cheese",
  "ic_food_olive",
  "ic_food_egg",
  "ic_food_bread",
  "ic_food_vegetable",
  "ic_food_fruit",
  "ic_food_dairy",
  "ic_food_drink",
]);

const FALLBACK_ICON_EMOJI = {
  ic_food_meat: "🥩",
  ic_food_oil: "🫒",
  ic_food_default: "🍽️",
};

const MEAL_SLOTS = [
  { key: "breakfast", label: "Sabah" },
  { key: "lunch", label: "Öğle" },
  { key: "dinner", label: "Akşam" },
  { key: "snack", label: "Ara Öğün" },
];

const MONTHS_TR = [
  "Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
  "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık",
];

const DAYS_SHORT_TR = ["Paz", "Pzt", "Sal", "Çar", "Per", "Cum", "Cmt"];
const DAYS_FULL_TR = ["Pazar", "Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi"];

const MICRO_LABELS = [
  { key: "fiber_g", label: "Lif", unit: "g", dec: 1 },
  { key: "sugar_g", label: "Şeker", unit: "g", dec: 1 },
  { key: "sodium_mg", label: "Sodyum", unit: "mg", dec: 0 },
  { key: "calcium_mg", label: "Kalsiyum", unit: "mg", dec: 0 },
  { key: "iron_mg", label: "Demir", unit: "mg", dec: 2 },
  { key: "vitamin_c_mg", label: "C Vit", unit: "mg", dec: 1 },
  { key: "vitamin_d_mcg", label: "D Vit", unit: "mcg", dec: 2 },
  { key: "vitamin_b12_mcg", label: "B12 Vit", unit: "mcg", dec: 2 },
];

const nfInt = new Intl.NumberFormat("tr-TR", { maximumFractionDigits: 0 });
const nf1 = new Intl.NumberFormat("tr-TR", { maximumFractionDigits: 1 });
const nf2 = new Intl.NumberFormat("tr-TR", { maximumFractionDigits: 2 });

function fmtInt(n) { return nfInt.format(Math.round(Number(n) || 0)); }
function fmtDec(n, dec = 1) { return (dec === 0 ? nfInt : dec === 2 ? nf2 : nf1).format(Number(n) || 0); }

function escapeHtml(str) {
  return String(str ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function toIsoDate(d) {
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, "0");
  const day = String(d.getDate()).padStart(2, "0");
  return `${y}-${m}-${day}`;
}

function parseIsoDate(iso) {
  const [y, m, d] = iso.split("-").map(Number);
  return new Date(y, m - 1, d);
}

function addDays(iso, delta) {
  const dt = parseIsoDate(iso);
  dt.setDate(dt.getDate() + delta);
  return toIsoDate(dt);
}

function getMondayOfWeek(iso) {
  const dt = parseIsoDate(iso);
  const dow = dt.getDay(); // 0=Sun..6=Sat
  const diff = dow === 0 ? -6 : 1 - dow;
  dt.setDate(dt.getDate() + diff);
  return toIsoDate(dt);
}

function formatLongDateTr(iso) {
  const dt = parseIsoDate(iso);
  return `${dt.getDate()} ${MONTHS_TR[dt.getMonth()]} ${DAYS_FULL_TR[dt.getDay()]}`;
}

function defaultSlotForNow() {
  const h = new Date().getHours();
  if (h >= 5 && h < 11) return "breakfast";
  if (h >= 11 && h < 16) return "lunch";
  if (h >= 16 && h < 21) return "dinner";
  return "snack";
}

function renderFoodThumbHtml(iconKey, extraClass = "") {
  if (CUSTOM_ICON_KEYS.has(iconKey)) {
    return `<div class="food-thumb ${extraClass}"><img src="/static/icons/${escapeHtml(iconKey)}.jpg" alt="" loading="lazy" /></div>`;
  }
  const emoji = FALLBACK_ICON_EMOJI[iconKey] || FALLBACK_ICON_EMOJI.ic_food_default;
  return `<div class="food-thumb ${extraClass}" aria-hidden="true">${emoji}</div>`;
}

function lightStatusVars(status, consumed, remaining) {
  if (status === "ideal_deficit") {
    return {
      core: "var(--cl-ideal-core)",
      glow: "var(--cl-ideal-glow)",
      fill: "var(--cl-ideal-fill)",
      bg: "var(--cl-ideal-badge-bg)",
      text: "var(--cl-ideal-badge-text)",
      badge: "İdeal Açıkta",
    };
  }
  if (status === "near_target") {
    const exact = Math.round(remaining) === 0;
    return {
      core: "var(--cl-near-core)",
      glow: "var(--cl-near-glow)",
      fill: "var(--cl-near-fill)",
      bg: "var(--cl-near-badge-bg)",
      text: "var(--cl-near-badge-text)",
      badge: exact ? "Tam Hedefte" : "Hedefe Yakın",
    };
  }
  if (status === "over_target") {
    return {
      core: "var(--cl-over-core)",
      glow: "var(--cl-over-glow)",
      fill: "var(--cl-over-fill)",
      bg: "var(--cl-over-badge-bg)",
      text: "var(--cl-over-badge-text)",
      badge: "Hedef Aşıldı",
    };
  }
  return {
    core: "var(--cl-under-core)",
    glow: "var(--cl-under-glow)",
    fill: "var(--cl-under-fill)",
    bg: "var(--cl-under-badge-bg)",
    text: "var(--cl-under-badge-text)",
    badge: consumed <= 0 ? "Yeni Gün" : "Düşük Alım",
  };
}

// ---------------------------------------------------------------------------
// API Helper
// ---------------------------------------------------------------------------

async function apiFetch(url, options = {}) {
  const res = await fetch(url, {
    headers: { "Content-Type": "application/json", ...(options.headers || {}) },
    ...options,
  });
  if (!res.ok) {
    let msg = `İstek hatası (${res.status})`;
    try {
      const err = await res.json();
      if (typeof err.detail === "string") msg = err.detail;
      else if (Array.isArray(err.detail) && err.detail[0]?.msg) msg = err.detail[0].msg;
    } catch (_) {}
    throw new Error(msg);
  }
  return res.json();
}

// ---------------------------------------------------------------------------
// Application State
// ---------------------------------------------------------------------------

const state = {
  today: toIsoDate(new Date()),
  selectedDate: toIsoDate(new Date()),
  dailySummary: null,
  weekHistoryMap: {},
  profile: null,
  expandedMealIds: new Set(),

  // Add Meal Modal state
  addSlot: defaultSlotForNow(),
  addTab: "nlp",
  manualMode: "simple",
  nlpParsedMeals: [],
  nlpBaseMeals: [],
  nlpMealMultipliers: {},
  nlpUnrecognized: [],
  nlpParserSource: null,
  nlpAiNote: null,
  aiSettings: {
    configured: false,
    masked_api_key: null,
    model: "gemini-2.5-flash",
    enable_search_grounding: true,
    cached_recipes_count: 0,
  },
  simpleSearchItems: [],
  selectedSimpleFood: null,
  compIngredients: [], // [{ food, quantity, unit }]
  templates: [],
  templateServings: {},

  // Simple Food Detail Modal
  detailMeal: null,

  // Profile Modal
  profileSex: "male",
  profileActivity: "moderate",
};

let toastTimer = null;
function showToast(msg) {
  const el = document.getElementById("toast");
  el.textContent = msg;
  el.classList.add("is-visible");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => el.classList.remove("is-visible"), 3000);
}

// ---------------------------------------------------------------------------
// Theme Management
// ---------------------------------------------------------------------------

function applyTheme(theme) {
  document.documentElement.setAttribute("data-theme", theme);
  localStorage.setItem("mizan_theme", theme);
  document.getElementById("themeIconSun").classList.toggle("hidden", theme !== "dark");
  document.getElementById("themeIconMoon").classList.toggle("hidden", theme === "dark");
}

function initTheme() {
  const saved = localStorage.getItem("mizan_theme");
  const prefersDark = window.matchMedia && window.matchMedia("(prefers-color-scheme: dark)").matches;
  applyTheme(saved || (prefersDark ? "dark" : "light"));
}

// ---------------------------------------------------------------------------
// Modal Helpers
// ---------------------------------------------------------------------------

function openModal(id) {
  document.getElementById(id).classList.add("is-open");
}

function closeModal(id) {
  document.getElementById(id).classList.remove("is-open");
}

// ---------------------------------------------------------------------------
// Dashboard Rendering
// ---------------------------------------------------------------------------

async function loadDashboard() {
  const errBanner = document.getElementById("errorBanner");
  errBanner.classList.add("hidden");

  const monday = getMondayOfWeek(state.selectedDate);
  const sunday = addDays(monday, 6);

  try {
    const [summary, weekHist] = await Promise.all([
      apiFetch(`/api/v1/days/${state.selectedDate}`),
      apiFetch(`/api/v1/days/history?end_date=${sunday}&days=7`),
    ]);

    state.dailySummary = summary;
    state.weekHistoryMap = {};
    for (const d of weekHist.days || []) {
      state.weekHistoryMap[d.log_date] = d;
    }

    renderTopMonth();
    renderWeekStrip(monday);
    renderHeroCard(summary);
    renderMealSections(summary);
  } catch (err) {
    document.getElementById("errorBannerText").textContent = err.message || "Günlük veriler yüklenemedi.";
    errBanner.classList.remove("hidden");
  }
}

function renderTopMonth() {
  const dt = parseIsoDate(state.selectedDate);
  document.getElementById("monthLabel").textContent = `${MONTHS_TR[dt.getMonth()]} ${dt.getFullYear()}`;
}

function renderWeekStrip(mondayIso) {
  const strip = document.getElementById("weekStrip");
  let html = "";
  for (let i = 0; i < 7; i++) {
    const iso = addDays(mondayIso, i);
    const dt = parseIsoDate(iso);
    const isSel = iso === state.selectedDate;
    const isToday = iso === state.today;
    const hist = state.weekHistoryMap[iso];
    let dotStyle = "";
    let dotCls = "day-dot";
    if (hist && hist.meal_count > 0) {
      const pal = lightStatusVars(hist.light_status, hist.consumed_kcal, hist.remaining_kcal);
      dotStyle = `style="background:${pal.core}"`;
      dotCls += " has-data";
    }
    html += `
      <button type="button" class="day-cell ${isSel ? "is-selected" : ""} ${isToday ? "is-today" : ""}" data-date="${iso}">
        <span class="day-abbr">${DAYS_SHORT_TR[dt.getDay()]}</span>
        <span class="day-num tnum">${dt.getDate()}</span>
        <span class="${dotCls}" ${dotStyle}></span>
      </button>`;
  }
  strip.innerHTML = html;
}

function renderHeroCard(summary) {
  const cs = summary.calorie_status;
  const totals = summary.totals;
  const mt = summary.macro_targets;
  const pal = lightStatusVars(cs.light_status, cs.consumed_kcal, cs.remaining_kcal);

  const hero = document.getElementById("heroCard");
  hero.style.setProperty("--orb-core", pal.core);
  hero.style.setProperty("--orb-glow", pal.glow);
  hero.style.setProperty("--status-fill", pal.fill);
  hero.style.setProperty("--status-bg", pal.bg);
  hero.style.setProperty("--status-text", pal.text);

  document.getElementById("heroConsumed").textContent = fmtInt(cs.consumed_kcal);
  document.getElementById("heroTarget").textContent = `/ ${fmtInt(cs.daily_calorie_target)} kcal`;
  document.getElementById("heroBadge").textContent = pal.badge;

  let feedback = cs.status_message_tr;
  if (cs.consumed_kcal <= 0) {
    feedback = `Güne başlamaya hazırsın • ${fmtInt(cs.daily_calorie_target)} kcal hedefin`;
  } else if (cs.light_status === "over_target") {
    feedback = `${fmtInt(cs.excess_kcal)} kcal fazla tükettin`;
  } else if (Math.round(cs.remaining_kcal) === 0) {
    feedback = "Günlük hedefine tam ulaştın!";
  } else {
    feedback = `${fmtInt(cs.remaining_kcal)} kcal açığın kaldı`;
  }
  document.getElementById("heroFeedback").textContent = feedback;

  const pct = Math.min(100, Math.max(0, cs.progress_ratio * 100));
  document.getElementById("heroProgressFill").style.width = `${pct.toFixed(1)}%`;

  const notch = document.getElementById("heroTargetNotch");
  if (cs.progress_ratio > 1.0 && cs.consumed_kcal > 0) {
    const markerPos = Math.min(96, Math.max(12, (cs.daily_calorie_target / cs.consumed_kcal) * 100));
    notch.style.left = `${markerPos.toFixed(1)}%`;
    notch.classList.add("visible");
  } else {
    notch.classList.remove("visible");
  }

  // Macros
  const setMacro = (valId, barId, cur, target) => {
    document.getElementById(valId).textContent = `${fmtInt(cur)} / ${fmtInt(target)}g`;
    const ratio = target > 0 ? Math.min(100, (cur / target) * 100) : 0;
    document.getElementById(barId).style.width = `${ratio.toFixed(1)}%`;
  };
  setMacro("macroProteinVal", "macroProteinBar", totals.protein_g, mt.protein_g);
  setMacro("macroCarbsVal", "macroCarbsBar", totals.carbs_g, mt.carbs_g);
  setMacro("macroFatVal", "macroFatBar", totals.fat_g, mt.fat_g);

  // Quick micro highlights
  const micros = summary.micronutrients || [];
  const fiber = micros.find((m) => m.key === "fiber_g");
  const iron = micros.find((m) => m.key === "iron_mg");
  const previewText = fiber && iron
    ? `Lif %${fmtInt(fiber.percent_of_daily)} • Demir %${fmtInt(iron.percent_of_daily)}`
    : "Detayları Gör";
  document.getElementById("heroMicroPreview").textContent = previewText;
}

function renderIngredientMicroChips(nutrition) {
  const chips = [];
  for (const m of MICRO_LABELS) {
    const val = Number(nutrition[m.key] || 0);
    if (val > 0) {
      chips.push(`<span class="micro-chip-mini tnum">${m.label} ${fmtDec(val, m.dec)} ${m.unit}</span>`);
    }
  }
  return chips.length ? `<div class="ingredient-micro-chips">${chips.join("")}</div>` : "";
}

function renderMicroGrid2x4(nutrition) {
  return MICRO_LABELS.map((m) => `
    <div class="micro-grid-item">
      <span>${m.label}</span>
      <span class="tnum">${fmtDec(nutrition[m.key] || 0, m.dec)} ${m.unit}</span>
    </div>`).join("");
}

function renderMealCard(meal) {
  const n = meal.nutrition;
  if (meal.is_composite) {
    const expanded = state.expandedMealIds.has(meal.id);
    const ingHtml = (meal.ingredients || []).map((ing) => {
      const inu = ing.nutrition;
      return `
        <div class="ingredient-row">
          <div class="ingredient-top">
            <span class="ingredient-title">
              ${fmtDec(ing.quantity, 1)} ${escapeHtml(ing.unit)} ${escapeHtml(ing.name)}
              <span class="ingredient-grams tnum">(${fmtInt(ing.grams)} g)</span>
            </span>
            <span class="ingredient-kcal tnum">${fmtInt(inu.calories)} kcal</span>
          </div>
          <div class="ingredient-macros tnum">P ${fmtDec(inu.protein_g, 1)}g • K ${fmtDec(inu.carbs_g, 1)}g • Y ${fmtDec(inu.fat_g, 1)}g</div>
          ${renderIngredientMicroChips(inu)}
        </div>`;
    }).join("");

    return `
      <article class="meal-card ${expanded ? "is-expanded" : ""}" data-meal-id="${meal.id}">
        <button type="button" class="composite-head-btn" data-toggle-composite="${meal.id}">
          ${renderFoodThumbHtml(meal.icon_key, "composite")}
          <div class="meal-card-mid">
            <div class="meal-card-name-row">
              <span class="meal-card-name">${escapeHtml(meal.name)}</span>
              <span class="ingredient-count-badge tnum">${(meal.ingredients || []).length} malzeme</span>
            </div>
            <div class="macro-pills tnum">
              <span class="macro-pill p">P ${fmtInt(n.protein_g)}g</span>
              <span class="macro-pill c">K ${fmtInt(n.carbs_g)}g</span>
              <span class="macro-pill f">Y ${fmtInt(n.fat_g)}g</span>
            </div>
          </div>
          <div class="composite-right">
            <span class="meal-card-kcal tnum">${fmtInt(n.calories)} kcal</span>
            <svg class="chevron-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><polyline points="6 9 12 15 18 9"></polyline></svg>
          </div>
        </button>
        <div class="composite-body">
          <div class="ingredient-list">${ingHtml}</div>
          <div class="dish-micros-box">
            <div class="dish-micros-title">Yemeğin Toplam 8 Mikro Besini</div>
            <div class="micro-grid-2x4">${renderMicroGrid2x4(n)}</div>
          </div>
          <div class="dish-actions">
            <button type="button" class="text-action-btn primary" data-save-template="${meal.id}">Tarife Kaydet</button>
            <button type="button" class="text-action-btn danger" data-delete-meal="${meal.id}">Sil</button>
          </div>
        </div>
      </article>`;
  }

  // Simple food card
  const portionText = meal.unit === "g"
    ? `${fmtInt(meal.grams)} g`
    : `${fmtDec(meal.quantity, 1)} ${escapeHtml(meal.unit)} (${fmtInt(meal.grams)} g)`;

  return `
    <article class="meal-card" data-meal-id="${meal.id}">
      <button type="button" class="simple-meal-btn" data-open-detail="${meal.id}">
        ${renderFoodThumbHtml(meal.icon_key)}
        <div class="meal-card-mid">
          <div class="meal-card-name">${escapeHtml(meal.name)}</div>
          <div class="meal-card-sub tnum">${portionText}</div>
        </div>
        <div class="meal-card-right">
          <div class="meal-card-kcal tnum">${fmtInt(n.calories)} kcal</div>
          <div class="meal-card-macros-inline tnum">
            <span class="mp">P</span> ${fmtInt(n.protein_g)}g ·
            <span class="mc">K</span> ${fmtInt(n.carbs_g)}g ·
            <span class="mf">Y</span> ${fmtInt(n.fat_g)}g
          </div>
        </div>
      </button>
    </article>`;
}

function renderMealSections(summary) {
  const container = document.getElementById("mealSectionsContainer");
  let html = "";
  for (const slot of MEAL_SLOTS) {
    const entries = summary.meals_by_type[slot.key] || [];
    const slotKcal = summary.meal_type_calories[slot.key] || 0;
    html += `
      <section class="meal-section">
        <div class="meal-section-header">
          <div class="meal-slot-title-group">
            <h2 class="meal-slot-title">${slot.label}</h2>
            <span class="meal-slot-kcal tnum">${fmtInt(slotKcal)} kcal</span>
          </div>
          <button type="button" class="slot-add-btn" data-open-add-slot="${slot.key}">+ Ekle</button>
        </div>
        ${
          entries.length === 0
            ? `<button type="button" class="empty-slot-card" data-open-add-slot="${slot.key}"><span>Henüz kayıt yok</span><span>+ Ekle</span></button>`
            : entries.map(renderMealCard).join("")
        }
      </section>`;
  }
  container.innerHTML = html;
}

function findMealById(id) {
  if (!state.dailySummary) return null;
  for (const slot of MEAL_SLOTS) {
    const found = (state.dailySummary.meals_by_type[slot.key] || []).find((m) => m.id === id);
    if (found) return found;
  }
  return null;
}

// ---------------------------------------------------------------------------
// Simple Food Detail Modal
// ---------------------------------------------------------------------------

function openFoodDetailModal(meal) {
  state.detailMeal = meal;
  const thumb = document.getElementById("detailThumb");
  if (CUSTOM_ICON_KEYS.has(meal.icon_key)) {
    thumb.innerHTML = `<img src="/static/icons/${escapeHtml(meal.icon_key)}.jpg" alt="" />`;
  } else {
    thumb.textContent = FALLBACK_ICON_EMOJI[meal.icon_key] || "🍽️";
  }
  document.getElementById("foodDetailTitle").textContent = meal.name;
  document.getElementById("detailUnitLabel").textContent = meal.unit;
  document.getElementById("detailQtyInput").value = meal.quantity;
  renderDetailNutritionPreview(meal.quantity);
  openModal("foodDetailModal");
}

function renderDetailNutritionPreview(newQty) {
  const meal = state.detailMeal;
  if (!meal) return;
  const ratio = meal.quantity > 0 ? Math.max(0.05, Number(newQty) || 0) / meal.quantity : 1;
  const n = meal.nutrition;
  const scaled = {};
  for (const k of Object.keys(n)) scaled[k] = Number(n[k]) * ratio;

  document.getElementById("detailSubKcal").textContent = `${fmtInt(scaled.calories)} kcal • ${fmtInt(meal.grams * ratio)} g`;
  document.getElementById("detailP").textContent = `${fmtDec(scaled.protein_g, 1)}g`;
  document.getElementById("detailC").textContent = `${fmtDec(scaled.carbs_g, 1)}g`;
  document.getElementById("detailF").textContent = `${fmtDec(scaled.fat_g, 1)}g`;
  document.getElementById("detailMicrosGrid").innerHTML = renderMicroGrid2x4(scaled);
}

// ---------------------------------------------------------------------------
// Hybrid Add Meal Modal (NLP / Manual / Templates)
// ---------------------------------------------------------------------------

function openAddMealModal(slot = null) {
  state.addSlot = slot || defaultSlotForNow();
  document.getElementById("addMealDateSub").textContent = formatLongDateTr(state.selectedDate);
  syncAddSlotChips();
  setAddTab("nlp");
  // Reset NLP preview
  state.nlpParsedMeals = [];
  state.nlpBaseMeals = [];
  state.nlpMealMultipliers = {};
  state.nlpUnrecognized = [];
  state.nlpParserSource = null;
  state.nlpAiNote = null;
  renderNlpPreview();
  loadAiSettings();
  openModal("addMealModal");
}

function syncAddSlotChips() {
  document.querySelectorAll("#addMealSlotChips .chip-btn").forEach((btn) => {
    btn.classList.toggle("is-active", btn.dataset.slot === state.addSlot);
  });
}

function setAddTab(tab) {
  state.addTab = tab;
  document.querySelectorAll("[data-add-tab]").forEach((b) => {
    b.classList.toggle("is-active", b.dataset.addTab === tab);
  });
  document.getElementById("tabNlp").classList.toggle("hidden", tab !== "nlp");
  document.getElementById("tabManual").classList.toggle("hidden", tab !== "manual");
  document.getElementById("tabTemplates").classList.toggle("hidden", tab !== "templates");

  if (tab === "manual") {
    loadFoodSearch(document.getElementById("simpleSearchInput").value, "simple");
    loadFoodSearch(document.getElementById("compIngSearch").value, "composite");
  } else if (tab === "templates") {
    loadTemplates();
  }
}

function setManualMode(mode) {
  state.manualMode = mode;
  document.querySelectorAll("[data-manual-mode]").forEach((b) => {
    b.classList.toggle("is-active", b.dataset.manualMode === mode);
  });
  document.getElementById("manualSimplePane").classList.toggle("hidden", mode !== "simple");
  document.getElementById("manualCompositePane").classList.toggle("hidden", mode !== "composite");
}

// --- Tab 1: Turkish NLP + Recipe DB + Gemini AI ---

function parserSourceBadgeText(source) {
  const map = {
    gemini: "✨ Gemini AI Tahmini",
    ai_cache: "💾 AI Tarif Önbelleği",
    recipe_db: "📖 Yerleşik Türk Tarifi",
    hybrid: "✨ Karma Analiz",
    deterministic: "⚡ Katalog Hesabı",
  };
  return map[source] || "⚡ Hesaplama";
}

async function loadAiSettings() {
  try {
    const s = await apiFetch("/api/v1/settings/ai");
    state.aiSettings = s;
    renderAiSettingsUi();
  } catch (_) {}
}

function renderAiSettingsUi() {
  const s = state.aiSettings;
  const linkBtn = document.getElementById("nlpOpenAiSettingsBtn");
  if (linkBtn) {
    linkBtn.textContent = s.configured ? `Gemini Hazır (${s.cached_recipes_count} önbellek)` : "API Anahtarı Ekle";
  }
  const badge = document.getElementById("aiStatusBadge");
  if (badge) {
    badge.textContent = s.configured ? `Aktif (${s.masked_api_key || ""})` : "Anahtar Yok";
    badge.style.background = s.configured ? "var(--cl-ideal-badge-bg)" : "var(--surface-high)";
    badge.style.color = s.configured ? "var(--cl-ideal-badge-text)" : "var(--on-surface-variant)";
  }
  const cacheLbl = document.getElementById("aiCacheCountLabel");
  if (cacheLbl) {
    cacheLbl.textContent = s.configured
      ? `Gemini aktif • ${s.cached_recipes_count} AI tarifi önbellekte kayıtlı`
      : "Ücretsiz Gemini anahtarı ekleyerek istediğin her yemeği hesaplat";
  }
  const modelSel = document.getElementById("aiModelSelect");
  if (modelSel && s.model) {
    if (![...modelSel.options].some((o) => o.value === s.model)) {
      const opt = document.createElement("option");
      opt.value = s.model;
      opt.textContent = s.model;
      modelSel.appendChild(opt);
    }
    modelSel.value = s.model;
  }
  const groundEl = document.getElementById("aiGroundingToggle");
  if (groundEl) groundEl.checked = Boolean(s.enable_search_grounding);
}

function applyNlpPortionMultiplier(mIdx, mult) {
  const base = state.nlpBaseMeals[mIdx];
  if (!base) return;
  state.nlpMealMultipliers[mIdx] = mult;
  const clone = JSON.parse(JSON.stringify(base));
  clone.quantity = Math.round(Number(base.quantity || 1) * mult * 100) / 100;
  clone.ingredients = (base.ingredients || []).map((ing) => {
    const c = JSON.parse(JSON.stringify(ing));
    c.quantity = Math.round(Number(ing.quantity || 1) * mult * 100) / 100;
    c.grams = Math.round(Number(ing.grams || 0) * mult * 10) / 10;
    for (const k of Object.keys(c.nutrition || {})) {
      c.nutrition[k] = Number(ing.nutrition[k] || 0) * mult;
    }
    return c;
  });
  if (clone.ingredients.length) {
    for (const k of Object.keys(clone.nutrition || {})) {
      clone.nutrition[k] = clone.ingredients.reduce((acc, x) => acc + Number(x.nutrition[k] || 0), 0);
    }
    clone.grams = Math.round(clone.ingredients.reduce((acc, x) => acc + Number(x.grams || 0), 0) * 10) / 10;
  } else {
    clone.grams = Math.round(Number(base.grams || 0) * mult * 10) / 10;
    for (const k of Object.keys(clone.nutrition || {})) {
      clone.nutrition[k] = Number(base.nutrition[k] || 0) * mult;
    }
  }
  state.nlpParsedMeals[mIdx] = clone;
  renderNlpPreview();
}

async function handleNlpAnalyze() {
  const text = document.getElementById("nlpInput").value.trim();
  if (!text) {
    showToast("Lütfen ne yediğini yaz veya örneklerden birini seç.");
    return;
  }
  const useAiChecked = document.getElementById("nlpUseAiToggle").checked;
  const btn = document.getElementById("nlpAnalyzeBtn");
  btn.disabled = true;
  btn.textContent = useAiChecked ? "✨ Yapay zeka ile analiz ediliyor..." : "Besin değerleri hesaplanıyor...";
  try {
    const res = await apiFetch("/api/v1/meals/parse", {
      method: "POST",
      body: JSON.stringify({
        text,
        log_date: state.selectedDate,
        meal_type: state.addSlot,
        save: false,
        use_ai: useAiChecked ? true : null,
      }),
    });
    state.nlpParsedMeals = res.parsed_meals || [];
    state.nlpBaseMeals = JSON.parse(JSON.stringify(state.nlpParsedMeals));
    state.nlpMealMultipliers = {};
    state.nlpUnrecognized = res.unrecognized_items || [];
    state.nlpParserSource = res.parser_source || null;
    state.nlpAiNote = res.ai_note_tr || null;
    if (res.gemini_configured !== undefined) {
      state.aiSettings.configured = res.gemini_configured;
      renderAiSettingsUi();
    }
    renderNlpPreview();
  } catch (err) {
    showToast(err.message || "Analiz sırasında hata oluştu.");
  } finally {
    btn.disabled = false;
    btn.textContent = "Analiz Et";
  }
}

function renderNlpPreview() {
  const noteBox = document.getElementById("nlpAiNoteBox");
  const warnBox = document.getElementById("nlpUnrecognizedBox");
  const area = document.getElementById("nlpPreviewArea");
  const saveRow = document.getElementById("nlpSaveTemplateRow");
  const confirmBtn = document.getElementById("nlpConfirmBtn");

  if (state.nlpAiNote || (state.nlpParsedMeals.length > 0 && state.nlpParserSource && state.nlpParserSource !== "deterministic")) {
    noteBox.classList.remove("hidden");
    const badgeHtml = state.nlpParserSource
      ? `<span class="ai-source-badge">${parserSourceBadgeText(state.nlpParserSource)}</span>`
      : "";
    const noteText = state.nlpAiNote ? `<div>${escapeHtml(state.nlpAiNote)}</div>` : "";
    noteBox.innerHTML = `${badgeHtml}${noteText}`;
  } else {
    noteBox.classList.add("hidden");
  }

  if (state.nlpUnrecognized.length > 0) {
    warnBox.classList.remove("hidden");
    warnBox.innerHTML = `<strong>Tam eşleştirilemeyen ifadeler:</strong> ${escapeHtml(state.nlpUnrecognized.join(", "))}. Miktarları aşağıdan düzenleyebilir, Gemini AI anahtarı ekleyebilir veya Manuel Ekle sekmesini kullanabilirsin.`;
  } else {
    warnBox.classList.add("hidden");
  }

  if (state.nlpParsedMeals.length === 0) {
    area.innerHTML = "";
    saveRow.classList.add("hidden");
    confirmBtn.classList.add("hidden");
    return;
  }

  let totalKcal = 0;
  let hasComposite = false;

  area.innerHTML = state.nlpParsedMeals.map((meal, mIdx) => {
    totalKcal += Number(meal.nutrition.calories || 0);
    if (meal.is_composite) {
      hasComposite = true;
      const curMult = state.nlpMealMultipliers[mIdx] || 1;
      const ingsHtml = meal.ingredients.map((ing, iIdx) => `
        <div style="display:flex;align-items:center;gap:6px;padding:6px 0;border-bottom:1px solid var(--outline-variant);">
          <div style="flex:1;min-width:0;">
            <div style="font-size:13px;font-weight:600;">${escapeHtml(ing.name)}</div>
            <div class="meal-card-sub tnum">${fmtInt(ing.grams)} g • ${fmtInt(ing.nutrition.calories)} kcal</div>
          </div>
          <input type="number" step="any" min="0.1" value="${ing.quantity}" data-nlp-ing-qty="${mIdx}:${iIdx}" class="input tnum" style="width:68px;padding:6px 8px;font-size:13px;" />
          <span class="meal-card-sub" style="min-width:34px;">${escapeHtml(ing.unit)}</span>
          <button type="button" class="text-action-btn danger" style="height:28px;padding:0 8px;" data-nlp-remove-ing="${mIdx}:${iIdx}">&times;</button>
        </div>`).join("");

      return `
        <div class="preview-card">
          <div style="display:flex;align-items:center;gap:10px;">
            ${renderFoodThumbHtml(meal.icon_key, "composite")}
            <input type="text" class="input" value="${escapeHtml(meal.name)}" data-nlp-meal-name="${mIdx}" style="font-weight:600;padding:8px 10px;" />
          </div>
          <div class="portion-mult-row">
            <span class="meal-card-sub tnum">Porsiyon: <strong>${fmtDec(meal.quantity, 2)} ${escapeHtml(meal.unit)}</strong> (${fmtInt(meal.grams)} g)</span>
            <div class="portion-mult-chips">
              ${[0.5, 1, 1.5, 2].map((m) => `
                <button type="button" class="chip-btn tnum ${curMult === m ? "is-active" : ""}" style="height:26px;padding:0 8px;font-size:11px;" data-nlp-mult="${mIdx}:${m}">${m}x</button>`).join("")}
            </div>
          </div>
          <div style="display:flex;justify-content:space-between;align-items:center;">
            <div class="macro-pills tnum" style="margin:0;">
              <span class="macro-pill p">P ${fmtInt(meal.nutrition.protein_g)}g</span>
              <span class="macro-pill c">K ${fmtInt(meal.nutrition.carbs_g)}g</span>
              <span class="macro-pill f">Y ${fmtInt(meal.nutrition.fat_g)}g</span>
            </div>
            <strong class="tnum">${fmtInt(meal.nutrition.calories)} kcal</strong>
          </div>
          <div>${ingsHtml}</div>
          <details>
            <summary style="font-size:12px;font-weight:600;color:var(--primary);cursor:pointer;">8 Mikro Besin Önizlemesi</summary>
            <div class="micro-grid-2x4" style="margin-top:8px;">${renderMicroGrid2x4(meal.nutrition)}</div>
          </details>
        </div>`;
    }

    return `
      <div class="preview-card">
        <div style="display:flex;align-items:center;gap:10px;">
          ${renderFoodThumbHtml(meal.icon_key)}
          <div style="flex:1;min-width:0;">
            <div class="meal-card-name">${escapeHtml(meal.name)}</div>
            <div class="meal-card-sub tnum">${fmtInt(meal.grams)} g • ${fmtInt(meal.nutrition.calories)} kcal • P ${fmtInt(meal.nutrition.protein_g)}g K ${fmtInt(meal.nutrition.carbs_g)}g Y ${fmtInt(meal.nutrition.fat_g)}g</div>
          </div>
          <input type="number" step="any" min="0.1" value="${meal.quantity}" data-nlp-simple-qty="${mIdx}" class="input tnum" style="width:68px;padding:6px 8px;font-size:13px;" />
          <span class="meal-card-sub">${escapeHtml(meal.unit)}</span>
          <button type="button" class="text-action-btn danger" style="height:28px;padding:0 8px;" data-nlp-remove-meal="${mIdx}">&times;</button>
        </div>
      </div>`;
  }).join("");

  saveRow.classList.toggle("hidden", !hasComposite);
  confirmBtn.classList.remove("hidden");
  confirmBtn.textContent = `Günlüğe Ekle (+${fmtInt(totalKcal)} kcal)`;
}

function roundNutritionPayload(n) {
  return {
    calories: Math.round(Number(n.calories || 0) * 10) / 10,
    protein_g: Math.round(Number(n.protein_g || 0) * 10) / 10,
    carbs_g: Math.round(Number(n.carbs_g || 0) * 10) / 10,
    fat_g: Math.round(Number(n.fat_g || 0) * 10) / 10,
    fiber_g: Math.round(Number(n.fiber_g || 0) * 10) / 10,
    sugar_g: Math.round(Number(n.sugar_g || 0) * 10) / 10,
    sodium_mg: Math.round(Number(n.sodium_mg || 0) * 10) / 10,
    calcium_mg: Math.round(Number(n.calcium_mg || 0) * 10) / 10,
    iron_mg: Math.round(Number(n.iron_mg || 0) * 100) / 100,
    vitamin_c_mg: Math.round(Number(n.vitamin_c_mg || 0) * 100) / 100,
    vitamin_d_mcg: Math.round(Number(n.vitamin_d_mcg || 0) * 100) / 100,
    vitamin_b12_mcg: Math.round(Number(n.vitamin_b12_mcg || 0) * 100) / 100,
  };
}

async function handleNlpConfirm() {
  if (state.nlpParsedMeals.length === 0) return;
  const btn = document.getElementById("nlpConfirmBtn");
  const saveTemplate = document.getElementById("nlpSaveTemplateToggle").checked;
  btn.disabled = true;

  try {
    for (const meal of state.nlpParsedMeals) {
      if (meal.is_composite) {
        if (!meal.ingredients.length) continue;
        const created = await apiFetch("/api/v1/meals", {
          method: "POST",
          body: JSON.stringify({
            log_date: state.selectedDate,
            meal_type: state.addSlot,
            is_composite: true,
            name: meal.name.trim() || "Bileşik Yemek",
            icon_key: meal.icon_key,
            quantity: Number(meal.quantity || 1),
            unit: meal.unit || "tabak",
            ingredients: meal.ingredients.map((ing) => ({
              food_item_id: ing.food_item_id ?? null,
              name: ing.name,
              icon_key: ing.icon_key,
              quantity: Number(ing.quantity),
              unit: ing.unit,
              grams: Number(ing.grams),
              nutrition: roundNutritionPayload(ing.nutrition),
            })),
          }),
        });
        if (saveTemplate) {
          await apiFetch("/api/v1/templates", {
            method: "POST",
            body: JSON.stringify({ source_meal_id: created.id, name: created.name }),
          });
        }
      } else {
        await apiFetch("/api/v1/meals", {
          method: "POST",
          body: JSON.stringify({
            log_date: state.selectedDate,
            meal_type: state.addSlot,
            is_composite: false,
            food_item_id: meal.food_item_id ?? null,
            name: meal.name,
            icon_key: meal.icon_key,
            quantity: Number(meal.quantity),
            unit: meal.unit,
            grams: Number(meal.grams),
            nutrition: meal.food_item_id ? null : roundNutritionPayload(meal.nutrition),
          }),
        });
      }
    }
    document.getElementById("nlpInput").value = "";
    document.getElementById("nlpSaveTemplateToggle").checked = false;
    closeModal("addMealModal");
    showToast(saveTemplate ? "Öğün günlüğe ve tariflerine kaydedildi!" : "Öğün günlüğe eklendi!");
    await loadDashboard();
  } catch (err) {
    showToast(err.message || "Öğün eklenemedi.");
  } finally {
    btn.disabled = false;
  }
}

// --- Tab 2: Manual Add (Simple & Composite) ---

async function loadFoodSearch(query, target) {
  try {
    const qParam = query && query.trim() ? `q=${encodeURIComponent(query.trim())}&` : "";
    const res = await apiFetch(`/api/v1/foods?${qParam}limit=30`);
    const items = res.items || [];
    if (target === "simple") {
      state.simpleSearchItems = items;
      renderSimpleSearchResults(items);
    } else {
      renderCompIngSearchResults(items);
    }
  } catch (_) {}
}

function renderSimpleSearchResults(items) {
  const list = document.getElementById("simpleSearchResults");
  if (!items.length) {
    list.innerHTML = `<div class="muted-center" style="padding:12px;">Besin bulunamadı.</div>`;
    return;
  }
  list.innerHTML = items.map((f) => {
    const isSel = state.selectedSimpleFood && state.selectedSimpleFood.id === f.id;
    return `
      <button type="button" class="search-item ${isSel ? "is-selected" : ""}" data-pick-simple-food="${f.id}">
        ${renderFoodThumbHtml(f.icon_key, "sm")}
        <div style="flex:1;min-width:0;">
          <div class="meal-card-name" style="font-size:13.5px;">${escapeHtml(f.name_tr)}</div>
          <div class="meal-card-sub tnum">100 g • ${fmtInt(f.nutrition_per_100g.calories)} kcal • P ${fmtDec(f.nutrition_per_100g.protein_g, 1)}g</div>
        </div>
      </button>`;
  }).join("");
}

function selectSimpleFood(food) {
  state.selectedSimpleFood = food;
  const panel = document.getElementById("simpleSelectedPanel");
  panel.classList.remove("hidden");

  const thumb = document.getElementById("simpleSelectedThumb");
  if (CUSTOM_ICON_KEYS.has(food.icon_key)) {
    thumb.innerHTML = `<img src="/static/icons/${escapeHtml(food.icon_key)}.jpg" alt="" />`;
  } else {
    thumb.textContent = FALLBACK_ICON_EMOJI[food.icon_key] || "🍽️";
  }
  document.getElementById("simpleSelectedName").textContent = food.name_tr;

  const units = Object.keys(food.unit_grams_map || { g: 1 });
  const select = document.getElementById("simpleUnitSelect");
  select.innerHTML = units.map((u) => `<option value="${escapeHtml(u)}" ${u === food.default_unit ? "selected" : ""}>${escapeHtml(u)}</option>`).join("");
  document.getElementById("simpleQtyInput").value = food.default_unit === "g" ? 100 : 1;
  updateSimpleFoodPreview();
  renderSimpleSearchResults(state.simpleSearchItems);
}

function updateSimpleFoodPreview() {
  const food = state.selectedSimpleFood;
  if (!food) return;
  const qty = Math.max(0, Number(document.getElementById("simpleQtyInput").value) || 0);
  const unit = document.getElementById("simpleUnitSelect").value;
  const perUnit = Number((food.unit_grams_map || {})[unit] || 1);
  const grams = qty * perUnit;
  const factor = grams / 100;
  const n = food.nutrition_per_100g;

  document.getElementById("simpleGramsLabel").textContent = `= ${fmtInt(grams)} g`;
  document.getElementById("simpleSelectedCalPreview").textContent = `${fmtInt(n.calories * factor)} kcal`;
  document.getElementById("simpleMacroPreview").innerHTML = `
    <span class="macro-pill p tnum">P ${fmtDec(n.protein_g * factor, 1)}g</span>
    <span class="macro-pill c tnum">K ${fmtDec(n.carbs_g * factor, 1)}g</span>
    <span class="macro-pill f tnum">Y ${fmtDec(n.fat_g * factor, 1)}g</span>`;
}

async function handleSimpleAddConfirm() {
  const food = state.selectedSimpleFood;
  if (!food) return;
  const qty = Number(document.getElementById("simpleQtyInput").value);
  const unit = document.getElementById("simpleUnitSelect").value;
  if (!(qty > 0)) return showToast("Geçerli bir miktar girin.");

  try {
    await apiFetch("/api/v1/meals", {
      method: "POST",
      body: JSON.stringify({
        log_date: state.selectedDate,
        meal_type: state.addSlot,
        is_composite: false,
        food_item_id: food.id,
        quantity: qty,
        unit,
      }),
    });
    closeModal("addMealModal");
    showToast(`${food.name_tr} eklendi.`);
    await loadDashboard();
  } catch (err) {
    showToast(err.message || "Besin eklenemedi.");
  }
}

// Manual Composite Dish Builder
let compSearchCache = [];
function renderCompIngSearchResults(items) {
  compSearchCache = items;
  const list = document.getElementById("compIngSearchResults");
  list.innerHTML = items.slice(0, 12).map((f) => `
    <button type="button" class="search-item" data-add-comp-ing="${f.id}">
      ${renderFoodThumbHtml(f.icon_key, "sm")}
      <div style="flex:1;min-width:0;">
        <div class="meal-card-name" style="font-size:13px;">${escapeHtml(f.name_tr)}</div>
        <div class="meal-card-sub tnum">100 g • ${fmtInt(f.nutrition_per_100g.calories)} kcal</div>
      </div>
      <span style="color:var(--primary);font-weight:700;font-size:13px;">+ Ekle</span>
    </button>`).join("");
}

function renderCompBuilderState() {
  const list = document.getElementById("compIngredientsList");
  const totalBox = document.getElementById("compTotalSummary");
  const btn = document.getElementById("compAddConfirmBtn");
  const dishName = document.getElementById("compDishName").value.trim();

  if (state.compIngredients.length === 0) {
    list.innerHTML = `<div class="muted-center" style="padding:10px;border:1px dashed var(--outline-variant);border-radius:12px;">Aşağıdan malzeme arayarak ekleyin.</div>`;
    totalBox.classList.add("hidden");
    btn.disabled = true;
    return;
  }

  let totKcal = 0, totP = 0, totC = 0, totF = 0, totG = 0;
  list.innerHTML = state.compIngredients.map((item, idx) => {
    const f = item.food;
    const units = Object.keys(f.unit_grams_map || { g: 1 });
    const gPerU = Number((f.unit_grams_map || {})[item.unit] || 1);
    const grams = item.quantity * gPerU;
    const fac = grams / 100;
    const kcal = f.nutrition_per_100g.calories * fac;
    totKcal += kcal;
    totP += f.nutrition_per_100g.protein_g * fac;
    totC += f.nutrition_per_100g.carbs_g * fac;
    totF += f.nutrition_per_100g.fat_g * fac;
    totG += grams;

    return `
      <div class="preview-card" style="padding:10px 12px;gap:8px;">
        <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;">
          <strong style="font-size:13.5px;">${escapeHtml(f.name_tr)}</strong>
          <div style="display:flex;align-items:center;gap:8px;">
            <span class="meal-card-sub tnum">${fmtInt(kcal)} kcal</span>
            <button type="button" class="text-action-btn danger" style="height:26px;padding:0 7px;" data-remove-comp-ing="${idx}">&times;</button>
          </div>
        </div>
        <div class="inline-qty-row">
          <input type="number" step="any" min="0.1" value="${item.quantity}" data-comp-ing-qty="${idx}" class="input tnum" style="padding:7px 9px;" />
          <select class="select" data-comp-ing-unit="${idx}" style="padding:7px 9px;">
            ${units.map((u) => `<option value="${escapeHtml(u)}" ${u === item.unit ? "selected" : ""}>${escapeHtml(u)}</option>`).join("")}
          </select>
          <span class="meal-card-sub tnum">${fmtInt(grams)} g</span>
        </div>
      </div>`;
  }).join("");

  totalBox.classList.remove("hidden");
  totalBox.innerHTML = `
    <div style="display:flex;justify-content:space-between;align-items:center;">
      <span style="font-size:13px;font-weight:600;">Toplam (${fmtInt(totG)} g)</span>
      <strong class="tnum" style="font-size:16px;color:var(--primary);">${fmtInt(totKcal)} kcal</strong>
    </div>
    <div class="macro-pills tnum" style="margin:0;">
      <span class="macro-pill p">P ${fmtInt(totP)}g</span>
      <span class="macro-pill c">K ${fmtInt(totC)}g</span>
      <span class="macro-pill f">Y ${fmtInt(totF)}g</span>
    </div>`;

  btn.disabled = !(dishName && state.compIngredients.length > 0);
}

async function handleCompAddConfirm() {
  const dishName = document.getElementById("compDishName").value.trim();
  const saveTemplate = document.getElementById("compSaveTemplateToggle").checked;
  if (!dishName || !state.compIngredients.length) return;

  try {
    const created = await apiFetch("/api/v1/meals", {
      method: "POST",
      body: JSON.stringify({
        log_date: state.selectedDate,
        meal_type: state.addSlot,
        is_composite: true,
        name: dishName,
        ingredients: state.compIngredients.map((i) => ({
          food_item_id: i.food.id,
          quantity: Number(i.quantity),
          unit: i.unit,
        })),
      }),
    });
    if (saveTemplate) {
      await apiFetch("/api/v1/templates", {
        method: "POST",
        body: JSON.stringify({ source_meal_id: created.id, name: created.name }),
      });
    }
    state.compIngredients = [];
    document.getElementById("compDishName").value = "";
    document.getElementById("compSaveTemplateToggle").checked = false;
    renderCompBuilderState();
    closeModal("addMealModal");
    showToast(`${dishName} günlüğe eklendi!`);
    await loadDashboard();
  } catch (err) {
    showToast(err.message || "Bileşik yemek eklenemedi.");
  }
}

// --- Tab 3: Saved Meal Templates ---

async function loadTemplates() {
  try {
    state.templates = await apiFetch("/api/v1/templates");
    renderTemplatesList();
  } catch (err) {
    showToast(err.message || "Tarifler yüklenemedi.");
  }
}

function renderTemplatesList() {
  const q = (document.getElementById("templateSearchInput").value || "").trim().toLowerCase();
  const container = document.getElementById("templatesList");
  const filtered = state.templates.filter((t) => !q || t.name.toLowerCase().includes(q));

  if (!filtered.length) {
    container.innerHTML = `
      <div class="muted-center">
        <strong>Henüz kayıtlı tarifin yok</strong><br />
        Bileşik yemek eklerken "Tariflerime kaydet" seçeneğini açarak sık yediğin yemekleri tek dokunuşla ekleyebilirsin.
      </div>`;
    return;
  }

  container.innerHTML = filtered.map((t) => {
    const srv = state.templateServings[t.id] || 1;
    const n = t.nutrition;
    return `
      <div class="template-card">
        <div class="template-top">
          ${renderFoodThumbHtml(t.icon_key, "composite")}
          <div style="flex:1;min-width:0;">
            <div class="meal-card-name">${escapeHtml(t.name)}</div>
            <div class="meal-card-sub tnum">${(t.ingredients || []).length} malzeme • ${fmtInt(n.calories * srv)} kcal</div>
          </div>
          <button type="button" class="template-add-btn" data-apply-template="${t.id}">+ Ekle</button>
        </div>
        <div style="display:flex;align-items:center;justify-content:space-between;gap:8px;">
          <div style="display:flex;gap:4px;">
            ${[0.5, 1, 1.5, 2].map((s) => `
              <button type="button" class="chip-btn tnum ${srv === s ? "is-active" : ""}" style="height:26px;padding:0 8px;font-size:11px;" data-tmpl-srv="${t.id}:${s}">${s}x</button>`).join("")}
          </div>
          <button type="button" class="text-action-btn danger" style="height:26px;padding:0 9px;font-size:11.5px;" data-delete-template="${t.id}">Sil</button>
        </div>
      </div>`;
  }).join("");
}

// ---------------------------------------------------------------------------
// Profile & BMR / TDEE Modal
// ---------------------------------------------------------------------------

async function openProfileModal(scrollToAi = false) {
  try {
    const [p] = await Promise.all([apiFetch("/api/v1/profile"), loadAiSettings()]);
    state.profile = p;
    state.profileSex = p.sex;
    state.profileActivity = p.activity_level;

    document.getElementById("profAge").value = p.age;
    document.getElementById("profHeight").value = p.height_cm;
    document.getElementById("profWeight").value = p.weight_kg;
    document.getElementById("profDeficitSlider").value = Math.min(1000, Math.max(0, p.target_deficit_kcal));
    document.getElementById("aiApiKeyInput").value = "";
    document.getElementById("aiTestResultBox").classList.add("hidden");

    syncProfileSelectors();
    renderProfilePreview(p);
    openModal("profileModal");
    if (scrollToAi) {
      setTimeout(() => {
        document.getElementById("aiSettingsSection")?.scrollIntoView({ behavior: "smooth", block: "center" });
      }, 150);
    }
  } catch (err) {
    showToast(err.message || "Profil yüklenemedi.");
  }
}

async function handleSaveAiSettings() {
  const keyVal = document.getElementById("aiApiKeyInput").value.trim();
  const modelVal = document.getElementById("aiModelSelect").value;
  const grounding = document.getElementById("aiGroundingToggle").checked;
  const btn = document.getElementById("aiSaveBtn");
  btn.disabled = true;
  try {
    const payload = { model: modelVal, enable_search_grounding: grounding };
    if (keyVal !== "") payload.api_key = keyVal;
    const res = await apiFetch("/api/v1/settings/ai", {
      method: "PUT",
      body: JSON.stringify(payload),
    });
    state.aiSettings = res;
    document.getElementById("aiApiKeyInput").value = "";
    renderAiSettingsUi();
    showToast("Gemini AI ayarları kaydedildi!");
  } catch (err) {
    showToast(err.message || "AI ayarları kaydedilemedi.");
  } finally {
    btn.disabled = false;
  }
}

async function handleTestAiSettings() {
  const box = document.getElementById("aiTestResultBox");
  const btn = document.getElementById("aiTestBtn");
  const typedKey = document.getElementById("aiApiKeyInput").value.trim();
  btn.disabled = true;
  btn.textContent = "Test ediliyor...";
  try {
    if (typedKey) {
      await apiFetch("/api/v1/settings/ai", {
        method: "PUT",
        body: JSON.stringify({
          api_key: typedKey,
          model: document.getElementById("aiModelSelect").value,
          enable_search_grounding: document.getElementById("aiGroundingToggle").checked,
        }),
      });
      document.getElementById("aiApiKeyInput").value = "";
      await loadAiSettings();
    }
    const res = await apiFetch("/api/v1/settings/ai/test", { method: "POST" });
    box.classList.remove("hidden");
    box.textContent = res.ok ? `✅ ${res.message_tr}` : `⚠️ ${res.message_tr}`;
  } catch (err) {
    box.classList.remove("hidden");
    box.textContent = `⚠️ ${err.message || "Test başarısız."}`;
  } finally {
    btn.disabled = false;
    btn.textContent = "Bağlantıyı Test Et";
  }
}

function syncProfileSelectors() {
  document.querySelectorAll("[data-sex]").forEach((b) => {
    b.classList.toggle("is-active", b.dataset.sex === state.profileSex);
  });
  document.querySelectorAll("[data-activity]").forEach((b) => {
    b.classList.toggle("is-active", b.dataset.activity === state.profileActivity);
  });
  const defVal = Number(document.getElementById("profDeficitSlider").value);
  document.getElementById("profDeficitBadge").textContent = defVal === 0 ? "Koruma (0 kcal)" : `-${defVal} kcal/gün`;
  const weeklyKg = ((defVal * 7) / 7700).toFixed(2).replace(".", ",");
  document.getElementById("profWeeklyEst").textContent = defVal === 0
    ? "Tahmini haftalık değişim: Kilo koruma"
    : `Tahmini haftalık değişim: ~${weeklyKg} kg / hafta`;
  document.querySelectorAll("[data-deficit]").forEach((b) => {
    b.classList.toggle("is-active", Number(b.dataset.deficit) === defVal);
  });
}

function collectProfilePayload() {
  return {
    age: Number(document.getElementById("profAge").value),
    height_cm: Number(document.getElementById("profHeight").value),
    weight_kg: Number(document.getElementById("profWeight").value),
    sex: state.profileSex,
    activity_level: state.profileActivity,
    target_deficit_kcal: Number(document.getElementById("profDeficitSlider").value),
  };
}

function renderProfilePreview(m) {
  document.getElementById("profPreviewTarget").textContent = `${fmtInt(m.daily_calorie_target)} kcal`;
  document.getElementById("profPreviewBmr").textContent = `${fmtInt(m.bmr)} kcal`;
  document.getElementById("profPreviewTdee").textContent = `${fmtInt(m.tdee)} kcal`;
  document.getElementById("profPreviewDeficit").textContent = m.effective_deficit_kcal === 0
    ? "0 kcal"
    : `-${fmtInt(m.effective_deficit_kcal)} kcal`;
  document.getElementById("profPreviewMacros").textContent =
    `Protein ${fmtInt(m.macro_targets.protein_g)}g • Karb ${fmtInt(m.macro_targets.carbs_g)}g • Yağ ${fmtInt(m.macro_targets.fat_g)}g`;

  const warn = document.getElementById("profSafetyWarn");
  if (m.safety_warning && m.safety_warning_message_tr) {
    warn.textContent = m.safety_warning_message_tr;
    warn.classList.remove("hidden");
  } else {
    warn.classList.add("hidden");
  }
}

let profPreviewTimer = null;
function scheduleProfilePreview() {
  syncProfileSelectors();
  clearTimeout(profPreviewTimer);
  profPreviewTimer = setTimeout(async () => {
    const payload = collectProfilePayload();
    if (!(payload.age >= 13 && payload.age <= 120 && payload.height_cm >= 100 && payload.weight_kg >= 30)) {
      return;
    }
    try {
      const preview = await apiFetch("/api/v1/profile/preview", {
        method: "POST",
        body: JSON.stringify(payload),
      });
      renderProfilePreview(preview);
    } catch (_) {}
  }, 160);
}

async function handleSaveProfile() {
  const payload = collectProfilePayload();
  const btn = document.getElementById("saveProfileBtn");
  btn.disabled = true;
  try {
    await apiFetch("/api/v1/profile", {
      method: "PUT",
      body: JSON.stringify(payload),
    });
    closeModal("profileModal");
    showToast("Profil ve günlük kalori hedefin güncellendi!");
    await loadDashboard();
  } catch (err) {
    showToast(err.message || "Profil kaydedilemedi.");
  } finally {
    btn.disabled = false;
  }
}

// ---------------------------------------------------------------------------
// Micro & 7-Day History Modal
// ---------------------------------------------------------------------------

async function openMicroHistoryModal(targetDate = state.selectedDate) {
  document.getElementById("microHistoryDateSub").textContent = formatLongDateTr(targetDate);
  openModal("microHistoryModal");
  await renderMicroHistoryData(targetDate);
}

async function renderMicroHistoryData(targetDate) {
  try {
    const [hist, daySum] = await Promise.all([
      apiFetch(`/api/v1/days/history?end_date=${state.selectedDate}&days=7`),
      targetDate === state.selectedDate && state.dailySummary
        ? Promise.resolve(state.dailySummary)
        : apiFetch(`/api/v1/days/${targetDate}`),
    ]);

    document.getElementById("microHistoryDateSub").textContent = formatLongDateTr(targetDate);
    const badge = document.getElementById("historyOnTargetBadge");
    badge.textContent = `${hist.days_on_target}/${hist.days_count} gün hedefte`;
    badge.style.background = "var(--cl-ideal-badge-bg)";
    badge.style.color = "var(--cl-ideal-badge-text)";

    const days = hist.days || [];
    const targetVal = daySum.calorie_status.daily_calorie_target || 2000;
    const maxVal = Math.max(targetVal * 1.25, ...days.map((d) => d.consumed_kcal || 0), 100);

    const selDayItem = days.find((d) => d.log_date === targetDate) || days[days.length - 1];
    if (selDayItem) {
      const diffTxt = selDayItem.remaining_kcal >= 0
        ? `${fmtInt(selDayItem.remaining_kcal)} kcal açık`
        : `${fmtInt(Math.abs(selDayItem.remaining_kcal))} kcal fazla`;
      document.getElementById("historySelectedSummary").textContent =
        `${formatLongDateTr(selDayItem.log_date)} • ${fmtInt(selDayItem.consumed_kcal)} / ${fmtInt(selDayItem.daily_calorie_target)} kcal (${diffTxt})`;
    }

    const targetBottomPct = Math.min(92, (targetVal / maxVal) * 100);
    const chartEl = document.getElementById("historyChartArea");
    chartEl.innerHTML = `
      <div class="chart-target-line" style="bottom: calc(22px + ${(targetBottomPct * 0.78).toFixed(1)}%);">
        <span class="chart-target-tag tnum">${fmtInt(targetVal)}</span>
      </div>
      ${days.map((d) => {
        const dt = parseIsoDate(d.log_date);
        const pal = lightStatusVars(d.light_status, d.consumed_kcal, d.remaining_kcal);
        const hPct = d.consumed_kcal > 0 ? Math.max(6, Math.min(100, (d.consumed_kcal / maxVal) * 100)) : 0;
        const isSel = d.log_date === targetDate;
        return `
          <button type="button" class="chart-col ${isSel ? "is-selected" : ""}" data-hist-date="${d.log_date}">
            <div class="chart-bar-wrap">
              <div class="chart-bar-fill" style="height:${hPct.toFixed(1)}%;background:${pal.fill};"></div>
            </div>
            <span class="chart-day-label">${DAYS_SHORT_TR[dt.getDay()]}</span>
          </button>`;
      }).join("")}`;

    // Render 8 micronutrient cards
    const microList = document.getElementById("microCardsList");
    microList.innerHTML = (daySum.micronutrients || []).map((m) => {
      const pct = Number(m.percent_of_daily || 0);
      const barPct = Math.min(100, Math.max(0, pct));
      let barCls = "micro-bar-fill";
      if (m.is_upper_limit) {
        if (pct > 100) barCls += " over";
        else if (pct > 80) barCls += " warn";
      } else if (pct >= 100) {
        barCls += " ideal";
      }
      const dec = m.unit === "mcg" || m.key === "iron_mg" ? 2 : m.unit === "mg" ? 0 : 1;
      return `
        <div class="micro-card">
          <div class="micro-card-top">
            <div class="micro-name-group">
              <span>${escapeHtml(m.label_tr)}</span>
              ${m.is_upper_limit ? `<span class="upper-limit-badge">Üst Sınır</span>` : ""}
            </div>
            <div class="micro-nums tnum">
              <strong>${fmtDec(m.consumed, dec)}</strong> / ${fmtDec(m.daily_reference, dec)} ${m.unit}
              <span style="margin-left:6px;font-weight:700;color:${m.is_upper_limit && pct > 100 ? "var(--cl-over-core)" : "var(--on-surface)"};">%${fmtInt(pct)}</span>
            </div>
          </div>
          <div class="micro-bar-track"><div class="${barCls}" style="width:${barPct.toFixed(1)}%"></div></div>
        </div>`;
    }).join("");
  } catch (err) {
    showToast(err.message || "Geçmiş veriler yüklenemedi.");
  }
}

// ---------------------------------------------------------------------------
// Event Wiring
// ---------------------------------------------------------------------------

function bindEvents() {
  // Theme toggle
  document.getElementById("themeToggleBtn").addEventListener("click", () => {
    const cur = document.documentElement.getAttribute("data-theme");
    applyTheme(cur === "dark" ? "light" : "dark");
  });

  // Top actions & dashboard buttons
  document.getElementById("openProfileBtn").addEventListener("click", openProfileModal);
  document.getElementById("openMicroHistoryBtn").addEventListener("click", () => openMicroHistoryModal(state.selectedDate));
  document.getElementById("fabAddMealBtn").addEventListener("click", () => openAddMealModal(null));
  document.getElementById("retryDashboardBtn").addEventListener("click", loadDashboard);

  // Weekly strip navigation
  document.getElementById("prevWeekBtn").addEventListener("click", () => {
    state.selectedDate = addDays(state.selectedDate, -7);
    loadDashboard();
  });
  document.getElementById("nextWeekBtn").addEventListener("click", () => {
    state.selectedDate = addDays(state.selectedDate, 7);
    loadDashboard();
  });
  document.getElementById("weekStrip").addEventListener("click", (e) => {
    const cell = e.target.closest("[data-date]");
    if (!cell) return;
    state.selectedDate = cell.dataset.date;
    loadDashboard();
  });

  // Meal section interactions (delegated)
  document.getElementById("mealSectionsContainer").addEventListener("click", async (e) => {
    const addBtn = e.target.closest("[data-open-add-slot]");
    if (addBtn) return openAddMealModal(addBtn.dataset.openAddSlot);

    const toggleBtn = e.target.closest("[data-toggle-composite]");
    if (toggleBtn) {
      const id = Number(toggleBtn.dataset.toggleComposite);
      if (state.expandedMealIds.has(id)) state.expandedMealIds.delete(id);
      else state.expandedMealIds.add(id);
      const card = toggleBtn.closest(".meal-card");
      if (card) card.classList.toggle("is-expanded");
      return;
    }

    const detailBtn = e.target.closest("[data-open-detail]");
    if (detailBtn) {
      const meal = findMealById(Number(detailBtn.dataset.openDetail));
      if (meal) openFoodDetailModal(meal);
      return;
    }

    const saveTmplBtn = e.target.closest("[data-save-template]");
    if (saveTmplBtn) {
      const id = Number(saveTmplBtn.dataset.saveTemplate);
      try {
        const res = await apiFetch("/api/v1/templates", {
          method: "POST",
          body: JSON.stringify({ source_meal_id: id }),
        });
        showToast(`"${res.name}" tariflerine kaydedildi!`);
      } catch (err) {
        showToast(err.message || "Tarif kaydedilemedi.");
      }
      return;
    }

    const delBtn = e.target.closest("[data-delete-meal]");
    if (delBtn) {
      const id = Number(delBtn.dataset.deleteMeal);
      try {
        await apiFetch(`/api/v1/meals/${id}`, { method: "DELETE" });
        state.expandedMealIds.delete(id);
        showToast("Öğün silindi.");
        await loadDashboard();
      } catch (err) {
        showToast(err.message || "Silme başarısız.");
      }
    }
  });

  // Modal close buttons & backdrop click & Escape
  document.querySelectorAll("[data-close-modal]").forEach((btn) => {
    btn.addEventListener("click", () => closeModal(btn.dataset.closeModal));
  });
  document.querySelectorAll(".modal-backdrop").forEach((bd) => {
    bd.addEventListener("click", (e) => {
      if (e.target === bd) closeModal(bd.id);
    });
  });
  document.addEventListener("keydown", (e) => {
    if (e.key === "Escape") {
      document.querySelectorAll(".modal-backdrop.is-open").forEach((m) => closeModal(m.id));
    }
  });

  // Add Meal Modal: Slot & Tab selectors
  document.getElementById("addMealSlotChips").addEventListener("click", (e) => {
    const btn = e.target.closest("[data-slot]");
    if (!btn) return;
    state.addSlot = btn.dataset.slot;
    syncAddSlotChips();
  });
  document.querySelectorAll("[data-add-tab]").forEach((btn) => {
    btn.addEventListener("click", () => setAddTab(btn.dataset.addTab));
  });
  document.querySelectorAll("[data-manual-mode]").forEach((btn) => {
    btn.addEventListener("click", () => setManualMode(btn.dataset.manualMode));
  });

  // NLP Tab events
  document.getElementById("nlpOpenAiSettingsBtn").addEventListener("click", () => {
    closeModal("addMealModal");
    openProfileModal(true);
  });
  document.querySelectorAll("[data-nlp-example]").forEach((chip) => {
    chip.addEventListener("click", () => {
      document.getElementById("nlpInput").value = chip.dataset.nlpExample;
      handleNlpAnalyze();
    });
  });
  document.getElementById("nlpAnalyzeBtn").addEventListener("click", handleNlpAnalyze);
  document.getElementById("nlpConfirmBtn").addEventListener("click", handleNlpConfirm);
  document.getElementById("nlpPreviewArea").addEventListener("input", (e) => {
    if (e.target.dataset.nlpMealName !== undefined) {
      state.nlpParsedMeals[Number(e.target.dataset.nlpMealName)].name = e.target.value;
    } else if (e.target.dataset.nlpIngQty !== undefined) {
      const [mIdx, iIdx] = e.target.dataset.nlpIngQty.split(":").map(Number);
      const ing = state.nlpParsedMeals[mIdx].ingredients[iIdx];
      const newQ = Math.max(0.1, Number(e.target.value) || 0.1);
      const ratio = ing.quantity > 0 ? newQ / ing.quantity : 1;
      ing.quantity = newQ;
      ing.grams = Math.round(ing.grams * ratio * 10) / 10;
      for (const k of Object.keys(ing.nutrition)) ing.nutrition[k] = Number(ing.nutrition[k]) * ratio;
      // Re-sum parent composite nutrition
      const meal = state.nlpParsedMeals[mIdx];
      for (const k of Object.keys(meal.nutrition)) {
        meal.nutrition[k] = meal.ingredients.reduce((acc, x) => acc + Number(x.nutrition[k] || 0), 0);
      }
      meal.grams = meal.ingredients.reduce((acc, x) => acc + Number(x.grams || 0), 0);
      const total = state.nlpParsedMeals.reduce((acc, x) => acc + Number(x.nutrition.calories || 0), 0);
      document.getElementById("nlpConfirmBtn").textContent = `Günlüğe Ekle (+${fmtInt(total)} kcal)`;
    } else if (e.target.dataset.nlpSimpleQty !== undefined) {
      const mIdx = Number(e.target.dataset.nlpSimpleQty);
      const meal = state.nlpParsedMeals[mIdx];
      const newQ = Math.max(0.1, Number(e.target.value) || 0.1);
      const ratio = meal.quantity > 0 ? newQ / meal.quantity : 1;
      meal.quantity = newQ;
      meal.grams = Math.round(meal.grams * ratio * 10) / 10;
      for (const k of Object.keys(meal.nutrition)) meal.nutrition[k] = Number(meal.nutrition[k]) * ratio;
      const total = state.nlpParsedMeals.reduce((acc, x) => acc + Number(x.nutrition.calories || 0), 0);
      document.getElementById("nlpConfirmBtn").textContent = `Günlüğe Ekle (+${fmtInt(total)} kcal)`;
    }
  });
  document.getElementById("nlpPreviewArea").addEventListener("click", (e) => {
    const multBtn = e.target.closest("[data-nlp-mult]");
    if (multBtn) {
      const [mIdx, mult] = multBtn.dataset.nlpMult.split(":").map(Number);
      applyNlpPortionMultiplier(mIdx, mult);
      return;
    }
    const rmIng = e.target.closest("[data-nlp-remove-ing]");
    if (rmIng) {
      const [mIdx, iIdx] = rmIng.dataset.nlpRemoveIng.split(":").map(Number);
      const meal = state.nlpParsedMeals[mIdx];
      meal.ingredients.splice(iIdx, 1);
      if (!meal.ingredients.length) state.nlpParsedMeals.splice(mIdx, 1);
      else {
        for (const k of Object.keys(meal.nutrition)) {
          meal.nutrition[k] = meal.ingredients.reduce((acc, x) => acc + Number(x.nutrition[k] || 0), 0);
        }
        meal.grams = meal.ingredients.reduce((acc, x) => acc + Number(x.grams || 0), 0);
      }
      renderNlpPreview();
      return;
    }
    const rmMeal = e.target.closest("[data-nlp-remove-meal]");
    if (rmMeal) {
      state.nlpParsedMeals.splice(Number(rmMeal.dataset.nlpRemoveMeal), 1);
      renderNlpPreview();
    }
  });

  // Manual Tab: Simple Food Search
  let simpleSearchTimer = null;
  document.getElementById("simpleSearchInput").addEventListener("input", (e) => {
    clearTimeout(simpleSearchTimer);
    simpleSearchTimer = setTimeout(() => loadFoodSearch(e.target.value, "simple"), 180);
  });
  document.getElementById("simpleSearchResults").addEventListener("click", (e) => {
    const btn = e.target.closest("[data-pick-simple-food]");
    if (!btn) return;
    const food = state.simpleSearchItems.find((f) => f.id === Number(btn.dataset.pickSimpleFood));
    if (food) selectSimpleFood(food);
  });
  document.getElementById("simpleQtyInput").addEventListener("input", updateSimpleFoodPreview);
  document.getElementById("simpleUnitSelect").addEventListener("change", updateSimpleFoodPreview);
  document.getElementById("simpleAddConfirmBtn").addEventListener("click", handleSimpleAddConfirm);

  // Manual Tab: Composite Builder
  let compSearchTimer = null;
  document.getElementById("compDishName").addEventListener("input", renderCompBuilderState);
  document.getElementById("compIngSearch").addEventListener("input", (e) => {
    clearTimeout(compSearchTimer);
    compSearchTimer = setTimeout(() => loadFoodSearch(e.target.value, "composite"), 180);
  });
  document.getElementById("compIngSearchResults").addEventListener("click", (e) => {
    const btn = e.target.closest("[data-add-comp-ing]");
    if (!btn) return;
    const food = compSearchCache.find((f) => f.id === Number(btn.dataset.addCompIng));
    if (!food) return;
    state.compIngredients.push({
      food,
      quantity: food.default_unit === "g" ? 50 : 1,
      unit: food.default_unit || "g",
    });
    renderCompBuilderState();
  });
  document.getElementById("compIngredientsList").addEventListener("click", (e) => {
    const rm = e.target.closest("[data-remove-comp-ing]");
    if (!rm) return;
    state.compIngredients.splice(Number(rm.dataset.removeCompIng), 1);
    renderCompBuilderState();
  });
  document.getElementById("compIngredientsList").addEventListener("input", (e) => {
    if (e.target.dataset.compIngQty !== undefined) {
      state.compIngredients[Number(e.target.dataset.compIngQty)].quantity = Math.max(0.1, Number(e.target.value) || 0.1);
      renderCompBuilderState();
    }
  });
  document.getElementById("compIngredientsList").addEventListener("change", (e) => {
    if (e.target.dataset.compIngUnit !== undefined) {
      state.compIngredients[Number(e.target.dataset.compIngUnit)].unit = e.target.value;
      renderCompBuilderState();
    }
  });
  document.getElementById("compAddConfirmBtn").addEventListener("click", handleCompAddConfirm);

  // Templates Tab
  document.getElementById("templateSearchInput").addEventListener("input", renderTemplatesList);
  document.getElementById("templatesList").addEventListener("click", async (e) => {
    const srvBtn = e.target.closest("[data-tmpl-srv]");
    if (srvBtn) {
      const [id, srv] = srvBtn.dataset.tmplSrv.split(":").map(Number);
      state.templateServings[id] = srv;
      renderTemplatesList();
      return;
    }
    const applyBtn = e.target.closest("[data-apply-template]");
    if (applyBtn) {
      const id = Number(applyBtn.dataset.applyTemplate);
      const servings = state.templateServings[id] || 1;
      try {
        const res = await apiFetch(`/api/v1/templates/${id}/apply`, {
          method: "POST",
          body: JSON.stringify({
            log_date: state.selectedDate,
            meal_type: state.addSlot,
            servings,
          }),
        });
        closeModal("addMealModal");
        showToast(`${res.name} günlüğe eklendi!`);
        await loadDashboard();
      } catch (err) {
        showToast(err.message || "Tarif eklenemedi.");
      }
      return;
    }
    const delBtn = e.target.closest("[data-delete-template]");
    if (delBtn) {
      const id = Number(delBtn.dataset.deleteTemplate);
      try {
        await apiFetch(`/api/v1/templates/${id}`, { method: "DELETE" });
        showToast("Tarif silindi.");
        await loadTemplates();
      } catch (err) {
        showToast(err.message || "Tarif silinemedi.");
      }
    }
  });

  // Food Detail Modal
  const qtyEl = document.getElementById("detailQtyInput");
  qtyEl.addEventListener("input", () => renderDetailNutritionPreview(qtyEl.value));
  document.getElementById("detailMinusBtn").addEventListener("click", () => {
    const step = state.detailMeal && state.detailMeal.unit === "g" ? 10 : 0.5;
    qtyEl.value = Math.max(step, Math.round((Number(qtyEl.value) - step) * 10) / 10);
    renderDetailNutritionPreview(qtyEl.value);
  });
  document.getElementById("detailPlusBtn").addEventListener("click", () => {
    const step = state.detailMeal && state.detailMeal.unit === "g" ? 10 : 0.5;
    qtyEl.value = Math.round((Number(qtyEl.value) + step) * 10) / 10;
    renderDetailNutritionPreview(qtyEl.value);
  });
  document.getElementById("detailUpdateBtn").addEventListener("click", async () => {
    if (!state.detailMeal) return;
    const newQty = Number(qtyEl.value);
    if (!(newQty > 0)) return showToast("Geçerli bir miktar girin.");
    try {
      await apiFetch(`/api/v1/meals/${state.detailMeal.id}`, {
        method: "PUT",
        body: JSON.stringify({ quantity: newQty }),
      });
      closeModal("foodDetailModal");
      showToast("Miktar güncellendi.");
      await loadDashboard();
    } catch (err) {
      showToast(err.message || "Güncelleme başarısız.");
    }
  });
  document.getElementById("detailDeleteBtn").addEventListener("click", async () => {
    if (!state.detailMeal) return;
    try {
      await apiFetch(`/api/v1/meals/${state.detailMeal.id}`, { method: "DELETE" });
      closeModal("foodDetailModal");
      showToast("Besin silindi.");
      await loadDashboard();
    } catch (err) {
      showToast(err.message || "Silme başarısız.");
    }
  });

  // Profile Modal events
  document.querySelectorAll("[data-sex]").forEach((b) => {
    b.addEventListener("click", () => {
      state.profileSex = b.dataset.sex;
      scheduleProfilePreview();
    });
  });
  document.querySelectorAll("[data-activity]").forEach((b) => {
    b.addEventListener("click", () => {
      state.profileActivity = b.dataset.activity;
      scheduleProfilePreview();
    });
  });
  document.querySelectorAll("[data-deficit]").forEach((b) => {
    b.addEventListener("click", () => {
      document.getElementById("profDeficitSlider").value = b.dataset.deficit;
      scheduleProfilePreview();
    });
  });
  ["profAge", "profHeight", "profWeight", "profDeficitSlider"].forEach((id) => {
    document.getElementById(id).addEventListener("input", scheduleProfilePreview);
  });
  document.getElementById("saveProfileBtn").addEventListener("click", handleSaveProfile);
  document.getElementById("aiSaveBtn").addEventListener("click", handleSaveAiSettings);
  document.getElementById("aiTestBtn").addEventListener("click", handleTestAiSettings);

  // History Chart bar click
  document.getElementById("historyChartArea").addEventListener("click", async (e) => {
    const col = e.target.closest("[data-hist-date]");
    if (!col) return;
    await renderMicroHistoryData(col.dataset.histDate);
  });
}

// ---------------------------------------------------------------------------
// Boot
// ---------------------------------------------------------------------------

document.addEventListener("DOMContentLoaded", () => {
  initTheme();
  bindEvents();
  renderCompBuilderState();
  loadAiSettings();
  loadDashboard();
});
