# Design File — TV Rescue by Egyphs Entertainment

> **Home-screen revision:** The attached-screen audit and center-orbit animation specification are now defined in [Home Screen UX Audit & Animation Guide](home-screen-ux-audit-and-animation-guide.md). Use that document for the Rescue Core, orbit-to-center process choreography, accessibility rules, and bilingual home-screen implementation.

## Brand direction

**Brand promise:** “When the TV feels stuck, TV Rescue gives you the safest fast path back to normal.”

**Personality:** capable, calm, transparent.  
**Brand behavior:** never celebrates a meaningless number; celebrates a verified action or a clear next step.  
**Naming:** use **TV Rescue** in the product UI. Use **RAM Cleaner** only as a descriptive subtitle during the transition period, because the product is broader than RAM and must not be trapped by an inaccurate promise.

## Logo system

Use the supplied Egyphs Entertainment mark as the parent brand. Create a separate TV Rescue product mark from the same visual language:

- A compact shield/TV emblem for the launcher icon.
- A full banner lockup reading `TV RESCUE` with the Egyphs Entertainment mark at the left.
- A one-color monochrome version for system surfaces.
- Keep the provided gold-and-charcoal identity; do not introduce a generic green “cleaner” broom icon.

The launcher must use a clean square icon without baked-in rounded corners. The TV banner must be designed as a 320×180 safe composition with the product name readable from the couch. The supplied original asset remains the source of truth for the parent brand; the product mark is a companion, not a replacement.

## Visual system

### Palette

```text
Ink / full-bleed background       #0D1014
Panel                             #151A20
Raised panel                      #1B222A
Soft panel                        #202933
Hairline                          #2B3540
Primary text                      #F3F5F7
Secondary text                    #9AA5B1
Egyphs brass                      #C9A45C
Brass highlight                   #E7D4A7
Healthy mint                      #84D8B0
Attention amber                  #F2C66D
Recovery coral                   #F08D82
Support blue                     #8AB4F8
```

Gold is reserved for brand, focus, and confirmed action. Mint means the TV is stable. Amber means the user should inspect something. Coral means the next step is important, not that the TV is permanently damaged. Avoid red error screens for ordinary memory pressure.

### Typography

- Display values: system sans, extra bold, 52–68 px equivalent at 1080p.
- Screen titles: system sans, 26–34 px, bold.
- Action labels: 20–24 px, bold.
- Helper copy: 16–18 px with 1.35 line height.
- Micro labels: 11–13 px, uppercase, 1.8–2.4 px tracking.
- Use monospaced numerals only for bytes, durations, and run timestamps.

### Spacing and layout

- Base grid: 8 px.
- Minimum focus target: 64×64 px; preferred action row height: 88–104 px.
- Outer TV safe margin: 5% horizontal, 6% vertical on 1080p; validate against overscan.
- One primary action per screen. Secondary actions stay visually subordinate.
- Never use a phone-style bottom tab bar on TV.

## Information architecture

```text
TV Rescue
├── Home / Rescue dashboard
├── Rescue routine
│   ├── Health scan
│   ├── Own-cache cleanup result
│   ├── App recovery choice
│   ├── Android confirmation handoff
│   ├── Restart guidance
│   └── Result
├── Recent app recovery
│   ├── Candidate app list
│   ├── Open app controls
│   └── What to choose: Force stop / Clear cache
├── Storage check
│   ├── Storage health
│   └── App size guidance
└── Learn
    ├── What RAM means
    ├── What cache means
    └── Why Android keeps apps cached
```

Storage Check and Learn are supporting destinations. They must never compete with the one-button rescue path on the home screen.

## Home screen wireframe

```text
┌─────────────────────────────────────────────────────────────────────────┐
│ [Egyphs mark]  TV RESCUE                         ● TV READY              │
│                by EGYphs Entertainment                                  │
│                                                                         │
│  YOUR TV FEELS SLOW?                                                    │
│  ┌────────────────────────────────────┐  ┌───────────────────────────┐  │
│  │  DEVICE HEALTH                     │  │  QUICK FIX                 │  │
│  │  Stable / Attention / Critical     │  │  [ RESCUE MY TV ]          │  │
│  │                                    │  │  Scan → clean → guide      │  │
│  │  Memory     0.82 GB available      │  ├───────────────────────────┤  │
│  │  Storage    1.8 GB available       │  │  App is frozen             │  │
│  │  Last run   Today, 8:42 PM         │  │  [ OPEN APP RECOVERY ]     │  │
│  └────────────────────────────────────┘  └───────────────────────────┘  │
│                                                                         │
│  [Restart guidance]     [Storage check]     [Why this works]            │
│                                                                         │
│  No background service · no account · works offline                      │
└─────────────────────────────────────────────────────────────────────────┘
```

The first focus should land on `RESCUE MY TV`. The user should understand the result of pressing it from the helper line: **Scan → clean our temporary files → guide the next safe action**.

## Rescue routine wireframe

```text
┌─────────────────────────────────────────────────────────────────────────┐
│  RESCUE MY TV                                               1 / 4         │
│                                                                         │
│  ● Checking device health                                               │
│  ○ Cleaning TV Rescue temporary files                                   │
│  ○ Checking recent app symptoms                                         │
│  ○ Choosing the next safe action                                        │
│                                                                         │
│  “We are checking what Android makes available. We will not change      │
│   another app without showing you Android’s own confirmation.”          │
│                                                                         │
│  [Cancel]                                                               │
└─────────────────────────────────────────────────────────────────────────┘
```

The stepper must distinguish **automatic**, **waiting for user**, and **not available on this TV**. It should not pretend that opening Settings equals completing a force stop.

## Result states

### Recovered

- Headline: `YOUR TV IS READY`
- Completed list: `Health checked`, `TV Rescue cache cleaned: 12 MB`, `No high-pressure signal detected`.
- Primary action: `DONE`.
- Secondary action: `VIEW DETAILS`.

### User action needed

- Headline: `ONE APP MAY NEED ATTENTION`
- Explain: “Android controls the final Force stop / Clear cache confirmation.”
- Primary action: `OPEN APP CONTROLS`.
- Secondary action: `SKIP FOR NOW`.

### Restart recommended

- Headline: `A RESTART IS THE NEXT BEST STEP`
- Explain: “Restarting reloads Android and its services. TV Rescue cannot reboot your TV directly.”
- Primary action: `SHOW RESTART STEPS`.
- Secondary action: `OPEN SYSTEM SETTINGS`.

### Still unresponsive

- Headline: `USE A FULL POWER CYCLE`
- Explain: “Unplug the TV or streaming device for one minute, reconnect it, then press Power.”
- Primary action: `I’M READY TO RESTART`.
- Secondary action: `MANUFACTURER HELP`.

## Focus and interaction rules

- Every card has a 3–5 px brass focus outline plus a soft outer glow.
- Focus changes never trigger actions.
- Select triggers one action and immediately gives feedback.
- Back from the rescue routine asks for confirmation only if a user-confirmed system action is in progress; otherwise it returns to Home.
- Long copy is split into short sentences and never relies on scrolling to understand the current action.
- Use icon + label + helper text. Never use icon-only actions for maintenance.
- All action labels describe a real outcome: `OPEN APP CONTROLS`, not `BOOST`; `SHOW RESTART STEPS`, not `REBOOT NOW`.

## Motion

- Screen transitions: 180–240 ms fade + 8 px slide.
- Rescue step completion: 240 ms progress fill and a single mint check.
- Focus: 120 ms outline/glow response.
- No infinite spinners. If a metric read takes longer than 1 second, show “Still checking…” with a cancel option.
- Avoid animated particles, rotating shields, or aggressive “cleaning” metaphors.

## Copy system

Use concrete, trust-building copy:

- “Android decides when cached memory should be reclaimed.”
- “We cleaned TV Rescue’s temporary files.”
- “Android will show the final Force stop or Clear cache confirmation.”
- “This TV does not expose that metric to normal apps.”
- “A restart is more useful than repeatedly clearing memory.”

Avoid:

- “Free 80% RAM now.”
- “Kill all background apps.”
- “Guaranteed 2× speed.”
- “Deep clean system memory.”
- “One tap reboot.”

## Accessibility and localization

- Keep contrast at or above accessible TV guidance targets.
- Do not encode meaning by color alone; pair every state with text and an icon.
- Support Arabic from the first native layout pass. RTL must mirror the action rail, icon placement, and progress sequence while preserving numeric readability.
- Provide a simplified “large text” mode if the chosen Compose for TV components make it feasible.
- Every result includes a plain-language explanation of what happened.
