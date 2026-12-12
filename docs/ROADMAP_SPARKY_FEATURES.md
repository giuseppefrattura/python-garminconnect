# Roadmap Feature da SparkyFitness — Requisiti & Avanzamento Lavori

Questo documento tiene traccia dei requisiti funzionali, dell'architettura prevista e dello stato di avanzamento per l'implementazione incrementale delle feature tratte da SparkyFitness relative ai punti **1 (Nutrizione)**, **3 (Allenamento & Corsa Avanzati)** e **4 (AI, Coach & MCP Server)**.

---

## Punto 1 — Nutrizione & Diario Alimentare Dinamico

### Slice 1.1 — Diario Alimentare Giornaliero, Obiettivi Macro/Calorie & Ricerca Open Food Facts — `[x] Completato`
- **Requisiti:**
  - Persistenza su PostgreSQL delle voci giornaliere (`food_log_entries`) con pasto (`BREAKFAST`, `LUNCH`, `DINNER`, `SNACK`), grammatura, calorie, proteine, carboidrati, grassi, fibre, zuccheri, sodio (mg), allergeni e note.
  - Gestione obiettivi nutrizionali giornalieri (`nutrition_goals`) effettivi per data con fallback predefinito (`1800 kcal`, `140g P`, `180g C`, `55g F`, `25g fibre`, `2500 ml acqua`).
  - Client backend verso **Open Food Facts** (`GET /api/nutrition/search?q=...` e `GET /api/nutrition/barcode/{code}`) nel rispetto della CSP (`connect-src 'self'`).
  - Interfaccia nella scheda **Piano Alimentare** con sub-tab **Diario Alimentare** (selettore data, KPI con barre di avanzamento, ricerca nome/barcode + scanner fotocamera opzionale, ricalcolo automatico macro per grammatura, 4 riquadri pasti, grafico trend 14 giorni) lasciando intatto il **Piano Settimanale** statico.
- **Migrazioni / API:** `013-create-nutrition-diary.yaml`, `/api/nutrition/**`.

### Slice 1.2 — Integratori (Catalogo Stack & Assunzioni Giornaliere) — `[x] Completato`
- **Requisiti:**
  - Catalogo personale integratori (`supplements`) con dosaggio, unità di misura, momento della giornata (`MORNING`, `PRE_WORKOUT`, `POST_WORKOUT`, `WITH_MEAL`, `EVENING`, `ANYTIME`), dosi giornaliere target, stato attivo/in pausa e note.
  - Registro assunzioni giornaliere (`supplement_logs`) con pulsante rapido `+ Assumi`, orario automatico, calcolo aderenza giornaliera e aderenza settimanale a 7 giorni.
  - Preset rapidi nella UI (Creatina, Vitamina D3, Omega-3, Magnesio, Multivitaminico) all'interno del sub-tab **💊 Integratori**.
  - *Nota requisiti utente:* Idratazione e Digiuno Intermittente esclusi su richiesta esplicita dell'utente.
- **Migrazioni / API:** `014-create-supplements.yaml`, `/api/supplements/**`.

### Slice 1.3 — Ricette & Pasti Salvati, Piano Alimentare Dinamico & TDEE Adattivo — `[x] Completato`
- **Requisiti:**
  - Libreria personale di ricette/pasti riutilizzabili con calcolo automatico calorie/macro per porzione e inserimento 1-click nel diario.
  - Editor UI per personalizzare i giorni del piano settimanale e generare la lista della spesa automaticamente.
  - Algoritmo di **TDEE adattivo**: stima il dispendio calorico reale combinando l'introito calorico loggato e la variazione del peso (Renpho / Misurazioni).

---

## Punto 3 — Allenamento, Corsa & Palestra Avanzati

### Slice 3.1 — Rotazione Scarpe da Corsa, Obiettivi Corsa & Storico VO2 Max — `[x] Completato`
- **Requisiti:**
  - Censimento scarpe da corsa con chilometraggio iniziale, soglia avviso usura e associazione alle attività di corsa Garmin.
  - Obiettivi corsa settimanali/mensili (km, ore, dislivello) e visualizzazione storico VO2 Max / performance trend.

### Slice 3.2 — Log Manuale Allenamenti Palestra, Schede/Preset & Calcolatore Bilanciere — `[x] Completato`
- **Requisiti:**
  - Inserimento e modifica manuale di sessioni e serie di forza oltre a quelle sincronizzate da Garmin Connect.
  - Schede / preset di allenamento riutilizzabili con tempi di recupero.
  - Inventario dischi e bilancieri (*Plate Inventory*) per calcolare i dischi necessari per raggiungere un carico target.

### Slice 3.3 — Libreria Esercizi & Macchinari, Meteo Attività (Open-Meteo) & Sfide — `[x] Completato`
- **Requisiti:**
  - Catalogo esercizi ricercabile per gruppo muscolare e inventario macchinari da palestra con note/setting personali.
  - Arricchimento attività outdoor con dati meteo storici (Open-Meteo: temperatura, vento, umidità).
  - Sfide personali temporizzate (es. km mese, serie totali, giorni consecutivi).

---

## Punto 4 — AI, Coach & MCP Server

### Slice 4.1 — Assistente AI & Coach (BYOK / Locale) — `[x] Completato`
- **Requisiti:**
  - Integrazione opzionale BYOK via backend (OpenAI, Gemini, Anthropic o endpoint OpenAI-compatible locale come Ollama/LM Studio).
  - Chat contestuale per analisi allenamenti/nutrizione, logging guidato di pasti/misurazioni e stima macro da foto pasto.

### Slice 4.2 — Server MCP Integrato — `[x] Completato`
- **Requisiti:**
  - Endpoint MCP (JSON-RPC / Streamable HTTP su `/api/mcp`) protetto tramite `X-API-Key` e disabilitabile via configurazione.
  - Tool esposti in sola lettura/scrittura controllata per interrogare riepiloghi allenamento, benessere, misurazioni corporee e diario alimentare da client AI esterni.

---

## Registro Avanzamenti

| Slice | Titolo | Stato | Migrazione | Principali Endpoint | Test Verificati | Data |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **1.1** | Diario Alimentare, Macro & Open Food Facts | Completato | `013-create-nutrition-diary.yaml` | `/api/nutrition/*` | 116 totali (8 nuovi) | 2026-12-11 |
| **1.2** | Integratori (Stack & Assunzioni; esclusi Acqua/Digiuno) | Completato | `014-create-supplements.yaml` | `/api/supplements/*` | 120 totali (4 nuovi) | 2026-12-11 |
| **1.3** | Ricette, Piano Dinamico & TDEE Adattivo | Completato | `015-create-recipes-and-meal-plan.yaml` | `/api/nutrition/recipes/*`, `/meal-plan/*`, `/adaptive-tdee` | 125 totali (5 nuovi) | 2026-12-11 |
| **3.1** | Scarpe Corsa, Obiettivi & VO2 Max | Completato | `016-create-running-gear-goals-vo2.yaml` | `/api/running/extras/*` | 140 totali (15 nuovi 3.1–4.2) | 2026-12-11 |
| **3.2** | Log Forza Manuale, Preset & Dischi Bilanciere | Completato | `017-create-workout-presets-and-plates.yaml` | `/api/workouts/advanced/*` | 140 totali | 2026-12-11 |
| **3.3** | Libreria Esercizi, Open-Meteo & Sfide | Completato | `018-create-exercises-machines-challenges.yaml` | `/api/training/*` | 140 totali | 2026-12-11 |
| **4.1** | Assistente AI & Coach (BYOK / Ollama) | Completato | `019-create-ai-chat-history.yaml` | `/api/ai/*` | 140 totali | 2026-12-11 |
| **4.2** | Server MCP Integrato | Completato | — | `/api/mcp`, `/api/mcp/info` | 140 totali | 2026-12-11 |
