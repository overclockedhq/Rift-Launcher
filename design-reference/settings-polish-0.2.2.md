# Settings polish — v0.2.2 reference (Cocoon FE)

Chris sent these two screenshots Dec 1, 2026 as the style target for the
launcher Settings polish in v0.2.2. **Not a copy of the design — take the
simplicity.**

Reference images in this folder:
- `cocoon-settings-look-feel.png` — Look & feel pane selected (accent color
  swatches, surface material, icon style, cursor style)
- `cocoon-settings-sidebar.png` — full sidebar visible (Search, Look & feel,
  Grid & layout, Library & data, Integrations, System & advance, About)

## What to take from it

- **Two-pane layout:** a left sidebar of setting categories (icon + label,
  selected one highlighted with a soft accent glow), detail pane on the right.
  Our 6 existing categories (Customization, Games & ROM folders, Artwork &
  SteamGridDB, Controls & panels, Data & setup, About) map onto that sidebar.
- **Clean rows, not dense lists:** each setting is a card/row with a small
  icon, a bold title, and a short muted description underneath.
- **Accent color as a row of swatches** with a check on the active one and a
  custom-color picker at the end — replaces our current accent swatches in
  rows of 4.
- **Segmented pill toggles** for either/or choices (Solid / Glass, Colored /
  Accent / Flat) — one pill, active choice filled, inactive muted. Same
  pattern fits our dock sizes, battery display, icon style, etc.
- **Dropdowns for multi-choice** (e.g. Cursor style "Outlined (Animated)").
- **Overall feel:** dark, rounded cards, generous spacing, minimal chrome,
  premium but simple. Same Overclocked dark + pink accent identity — do not
  adopt Cocoon's purple.
