# Pillar 4: Universal New Output, Cross-App Data Pipes & Personal OS Memory Vault

**Owner:** Neon Engineer #4 (`io-output-neon`)  
**Scope:** Sol:OS Universal Third-Party App I/O & Transformation Layer (`.solshim/2.0`)  
**Hardware Profile:** Daylight Computer DC1 — Custom Reflective/Transflective LivePaper LCD (60–120Hz fluid motion, 8-bit 256-level monochrome grayscale `--os-0`..`--os-1000`, zero e-ink/EPD workarounds).

---

## 1. Product Vision: Breaking the 15-Year App Silo Monopoly

For 15 years, mobile operating systems have treated every third-party application as a sealed vault. Highlights read inside Kindle never become active spaced-repetition cards in Anki; coaching takeaways captured during a Zoom call never update your task manager or your next Calendar briefing; scheduling asks buried in Email never turn into protected deep-work blocks without 6–10 manual copy/paste steps.

**Pillar 4 — Universal New Output & Cross-App Data Pipes** breaks that monopoly at the OS layer by introducing two cohesive primitives:

1. **Cross-App Pipe Bus (`CrossAppPipeEngine`)**: A deterministic, user-consented 4-stage pipeline that extracts structured entities from ANY foreground app and dispatches them cleanly to ANY destination app sink (or multiple sinks in one confirmed tap).
2. **Personal OS Memory Vault (`MemoryVaultStore`)**: A local-first, inspectable, on-device JSON entity graph (`filesDir/solos_memory_vault_v1.json`) that accumulates structured facts about people (`Rachel · Executive Coach`), projects (`Q3 Sol:OS Launch`), books (`Cal Newport — Deep Work`), and notes — enriching **every** app's Pillar 2 View Lenses (e.g., Zoom & Calendar Context Briefings) while keeping 100% of data under the user's custody.

---

## 2. Four-Stage Cross-App Pipe Architecture

Every output pipe follows the strict 4-stage contract below. No stage may bypass `ConsentStage` or the taint boundary.

```mermaid
flowchart LR
  S["1. SourceAdapter\n(Active App + Semantic Snapshot)"]
  E["2. EntityExtractor\n(Cloze / Tasks / Calendar / Markdown)"]
  C["3. ConsentStage\n(Taint Check + Editable Staging Sheet)"]
  K["4. SinkAdapter\n(Anki / Todoist / Calendar / Vault / Clipboard)"]
  M[("Personal OS Memory Vault\n+ Provenance & Undo Journal")]

  S --> E --> C --> K
  C -. "FLAG_SECURE / Banking-Auth\nHard Block" .-> X["Blocked + Audit Log"]
  K --> M
  M -. "1-Tap Undo Pipe\n(Rollback Snapshot)" .-> K
```

### Stage 1 — `SourceAdapter`
Collects normalized context from the active app without app-specific SDK hacks:
- **Android Runtime**: Receives a `ScreenSnapshot` from `SemanticScreenReader` (Accessibility ViewTree / AssistContent / Drawer Notes / Clipboard) alongside `packageName` and `WindowManager.LayoutParams.FLAG_SECURE` status.
- **PWA Simulator**: Reads live structured state directly from `api.getState().appData` (`kindle`, `zoom`, `email`, `chatgpt`, etc.) and `state.drawerNotes`.

### Stage 2 — `EntityExtractor`
Transforms unstructured foreground content into typed, editable payloads keyed by `extractorKind`:
- `cloze_flashcard`: Converts a reading highlight + book/chapter/page citation into `{ front: "{{c1::...}}", back, clozeHint, citation, deck }`.
- `meeting_takeaways`: Parses coaching/call notes into prioritized `tasks[]` plus a structured `memoryNote` bound to the active speaker's entity (`mem_person_rachel`).
- `email_schedule_task`: Extracts a proposed `{ calendarBlock: { title, time, duration, location } }` AND a follow-up `{ tasks: [...] }` from the active email thread.
- `structured_export`: Splits an AI response into selectable multi-sink outputs (`tasks[]`, `card`, `markdownDoc`, `memoryNote`).

### Stage 3 — `ConsentStage` (Taint & Security Gate + Visual Staging Sheet)
Before **any** external app or vault mutation occurs:
1. **Hard Taint Exclusion**: Rejects any payload with `flagSecure == true` or `CrossAppPipeEngine.isSourcePackageBlocked(sourcePackage) == true` (banks, wallets, password managers, 2FA authenticators — e.g. `com.chase.*`, `com.agilebits.onepassword`, `com.google.android.apps.authenticator2`, or keywords `bank`, `password`, `authenticator`, `wallet`, `keychain`, `totp`). Blocked attempts are logged with `status: "blocked"` and zero entity extraction.
2. **Editable Staging Sheet**: Renders `[Source App] ──▶ [Extracted Entities (editable)] ──▶ [Destination App(s) + Memory Vault]` in strict Sol:OS monochrome (`--os-0`..`--os-1000`). The user can edit every field, toggle tasks/sinks on or off, inspect taint/consent pills, and explicitly tap **`Run Pipe ──▶`**.
3. **Headless IPC Guard**: When invoked programmatically via `ContextualSlotProvider` (`METHOD_RUN_CROSS_APP_PIPE`), `executeStaged(staged, userConfirmed)` enforces `userConfirmed == true` whenever `PipeSpec.requireConsent` is set; unconfirmed calls return `status: "consent_required"`.

### Stage 4 — `SinkAdapter` (Real App Dispatch + Graceful Fallback)
Dispatches each selected sink and emits a per-sink `SinkReceipt`:

| Sink ID | Android DC1 Primary Transport | Graceful Fallback | Web PWA Live Mutation |
|---|---|---|---|
| `anki` | `Intent(ACTION_SEND)` targeting `com.ichi2.anki` + `com.ichi2.anki.DO_SYNC` broadcast | Clipboard (`ClipData`) | Prepends Cloze card to `appData.anki.cards`, resets `cardIndex = 0`, increments `appData.anki.due += 1` |
| `todoist` | Todoist Unified API v1 (`POST https://api.todoist.com/api/v1/tasks` w/ `X-Request-Id` idempotency) when token configured | `ACTION_SEND` to `com.todoist` → Clipboard | Prepends tasks to `appData.todoist.tasks` and sets `filter = 'today'` |
| `calendar` | `Intent(ACTION_INSERT)` on `CalendarContract.Events.CONTENT_URI` (`TITLE`, `EVENT_LOCATION`, `DESCRIPTION`, `BEGIN/END`) | Clipboard (`ClipData`) | Chronologically inserts Focus Block into `appData.calendar.events` |
| `memory_vault` | Atomic write to `filesDir/solos_memory_vault_v1.json` via `MemoryVaultStore` | — (always local) | Updates `solos_memory_vault_v1` + notifies `subscribeMemory()` & `solos:memory-updated` |
| `markdown_vault` | Atomic `.md` export to `filesDir/solos_markdown_vault/<slug>.md` + linked `MemoryEntry` | In-memory record | Saves `.md` `MemoryEntry` in local vault |
| `clipboard` | `ClipboardManager.setPrimaryClip` | — | — |

---

## 3. Flagship Cross-App Pipes

| Pipe ID | Source → Destination(s) | Extracted Entities | Live Cross-App Impact |
|---|---|---|---|
| `kindle_to_anki` | **Kindle** → **Anki** + **Memory Vault** | Editable Cloze `front`, `clozeHint`, `back`, `citation`, `deck` | Injects card into live Anki deck, increments Due count, records citation on book memory, provides 1-tap `Jump to Anki →` |
| `zoom_to_todoist_memory` | **Zoom** → **Todoist** + **Rachel Memory** | Editable checklist of action items (`priority`, `due`) + session takeaway note | Adds live Todoist tasks AND appends takeaway to `mem_person_rachel`, immediately refreshing Rachel's Context Briefing in Zoom & Calendar |
| `email_to_calendar_todoist` | **Email** → **Calendar** + **Todoist** + **Memory** | Proposed Focus Block (`title`, `time`, `duration`) + P1 follow-up task | Creates both a live Calendar Focus Block and a live Todoist task in one confirmed tap |
| `chatgpt_to_vault` | **ChatGPT** → **Todoist** / **Anki** / **Markdown Vault** | Multi-sink checkboxes + editable task, Cloze card, and `.md` title/doc | Fan-out routing to any combination of Todoist, Anki, and local Markdown Vault |

---

## 4. Personal OS Memory Vault Schema (`solos_memory_vault_v1.json`)

The Memory Vault is a human-inspectable, local-first JSON graph written atomically (`.tmp` + `fsync` + `renameTo`) with zero cloud dependency:

```json
{
  "schemaVersion": "2.0.0",
  "exportedAtMs": 1767043600000,
  "entities": [
    {
      "id": "mem_person_rachel",
      "type": "person",
      "title": "Rachel · Executive Coach",
      "summary": "Weekly founder coaching · Tuesday 8:00 PM Zoom calls.",
      "sourceApp": "zoom",
      "contactKey": "rachel",
      "tags": ["coaching", "vip", "founder", "rachel", "zoom", "email"],
      "notes": [
        "Open ask: Bring 1 product decision for clarity + 1 shipping win tonight",
        "Dec 22 session: Prioritize Universal 3rd-Party App I/O over single-app hacks"
      ],
      "relatedPackages": [
        "us.zoom.videomeetings",
        "com.google.android.calendar",
        "com.google.android.gm",
        "com.todoist"
      ],
      "createdAtMs": 1767040000000,
      "updatedAtMs": 1767043600000
    }
  ],
  "pipeHistory": [
    {
      "executionId": "pipe_a1b2c3d4",
      "pipeId": "zoom_to_todoist_memory",
      "sourceApp": "zoom",
      "sinkTargets": ["todoist", "memory_vault"],
      "status": "committed",
      "summary": "Zoom -> Todoist + Memory Vault",
      "timestampMs": 1767043650000,
      "payloadJson": "{...}",
      "rollbackSnapshotJson": "{\"addedEntryIds\":[],\"appendedNotes\":[{\"entryId\":\"mem_person_rachel\",\"noteText\":\"...\"}]}",
      "rolledBack": false
    }
  ]
}
```

### Entity Types & Relevance Ranking
- **Supported `type` values**: `person`, `project`, `book`, `note`, `task`, `flashcard`.
- **Context Retrieval (`query(contactOrKeyword, appPackageOrId)`)**: Scores entries deterministically (`exact contactKey +100`, `title +60`, `tag +40`, `relatedPackage/app +30..35`, `summary +30`, `sourceApp +20`, `note +20`) and breaks ties by `updatedAtMs DESC`. This lets Pillar 2 View Lenses (`ContextBriefing`) fetch the exact right person/book/project dossier in `<1ms` on-device.

---

## 5. System OAuth Connected Bridges Vault

Rather than letting AI-generated shims or third-party scripts hold raw API keys or make arbitrary outbound HTTP calls, Sol:OS centralizes external connectors in the **System Connected Bridges Vault**:

1. **Zero Arbitrary Network Egress**: Declarative `.solshim/2.0` pipes may only target registered logical sink IDs (`anki`, `todoist`, `calendar`, `memory_vault`, `markdown_vault`, `clipboard`), never arbitrary URLs or webhooks.
2. **Scoped Token Custody**: On Android DC1, OAuth/API tokens (e.g. Todoist Unified API v1 Bearer token in `solos_contextual_ink_prefs`, upgradeable to Android Keystore / `EncryptedSharedPreferences` in AOSP) stay strictly inside the OS middleware process (`CrossAppPipeEngine`) and are never serialized into `.solshim` specs or logs.
3. **Inspectable Bridge Status**: Users can audit every connected bridge (`Local-First Memory Vault`, `Todoist Unified API v1`, `AnkiDroid Intent Bridge`, `CalendarContract Provider`, `Local Markdown Vault`) directly from the Memory Vault Inspector modal.

---

## 6. Provenance, Taint Rules & Deterministic 1-Tap Undo

Every committed pipe creates an immutable-provenance `PipeExecutionRecord` containing a deterministic `rollbackSnapshot`:
- **Memory Vault Rollback**: Tracks exact `addedEntryIds[]` (removed on Undo) and `appendedNotes[]` (`{ entryId, noteText }`, stripped cleanly from the entity on Undo).
- **Live App Rollback (PWA & Local Bridges)**: Tracks `ankiCardIds[]` + `ankiDueDelta` + `prevAnkiIndex`, `todoistTaskIds[]`, and `calendarEventIds[]`, restoring every mutated app to its exact pre-pipe state on 1-tap `undoLastPipe(api)` or per-record `rollbackPipe(executionId, api)`.
- **Audit Immutability**: Rolled-back executions are never silently deleted — they transition to `status: "rolled_back"`, `rolledBack: true` so the user retains a complete audit trail of what flowed where and when.

---

## 7. Implementation & Integration Contracts

### Android (`com.daylight.solos.contextual.io` — Zero External Dependencies, Java 11 / Android 33)
- [MemoryVaultStore.java](file:///Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs/android/src/com/daylight/solos/contextual/io/MemoryVaultStore.java): Atomic JSON persistence (`filesDir/solos_memory_vault_v1.json`), `createForTest()` / `createForTest(File)`, ranked queries (`query`, `queryByContact`, `queryByPackage`), and deterministic `rollbackPipeExecution` / `undoLastPipe`.
- [CrossAppPipeEngine.java](file:///Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs/android/src/com/daylight/solos/contextual/io/CrossAppPipeEngine.java): `PipeSpec`, `StagedPipePayload`, `SinkReceipt`, `PipeExecutionResult`, `isSourcePackageBlocked`, `stagePipe`, `executeStaged`, `runPipe`, `runPipeById`, `executeFromShim`, `undoLastPipe`, and real AnkiDroid / Todoist v1 / CalendarContract / Markdown / MemoryVault / Clipboard dispatchers.

### Web PWA (`window.SolOSIOOutput`)
- [io-output-engine.js](file:///Users/anjan/.gemini/antigravity/scratch/solos-contextual-qs/web/js/io/io-output-engine.js):
  - `openPipeStudio(pipeIdOrConfig, api)` — Opens the Sol:OS monochrome Cross-App Pipe Staging Sheet with editable extracted entities, Visual Pipe Preview, live multi-app mutations, 1-tap `Jump to <App> →`, and `↺ Undo Pipe`.
  - `runPipe(pipeSpec, payload, api)` — Programmatic pipe execution with taint checking, live `appData` mutations, and rollback recording.
  - `getMemoryForContext(appId, query?)` — Ranked on-device memory retrieval for Pillar 2 View Lenses (`ContextBriefing`).
  - `addMemoryEntry(entry)` — Upserts an entity or appends a note (`appendToId`) and fires `subscribeMemory` / `solos:memory-updated`.
  - `getPipeHistory()` — Returns newest-first execution records.
  - `undoLastPipe(api)` / `rollbackPipe(executionId, api)` — Deterministic 1-tap rollback across all apps and Memory Vault.
  - `openMemoryVaultModal(api)` — Opens the 3-tab inspector (`Memory Graph`, `Pipe History`, `OAuth Bridges`, plus `{ } JSON` raw export view).
