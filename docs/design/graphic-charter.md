# Graphic charter

This charter applies to the web client (React) and to the mobile client (Kotlin, Jetpack Compose).
Both clients use the same tokens, so they look like one product.
Status: version 1, 2026-12-08. A PDF version of this charter is in `docs/design/graphic-charter.pdf`.

## 1. Principles

- **Asymmetric layout.** On the web, use a bento grid. Give the cards different sizes, from the content they hold.
- **Solid surfaces.** Backgrounds and cards use one flat color. Depth comes from the borders and the surface levels.
- **Cyan marks what matters.** Use it for the main button of a screen, the active item, the selected node,
  switches and focus. Everything else stays neutral.
- **Glass shows layers.** Use the glass effect for an element on top of the page: sticky header, side panel,
  menu, dialog. Cards stay solid.
- **Sober shapes.** Small radii on controls. The pill shape is for status chips.
- **Calm text.** Labels in sentence case. Michroma for short titles only.
- **Function first.** Every element has a function. Motion explains a change, it does not decorate.
- **One product.** The same look on the web and on the mobile, adapted to the size of the screen.

## 2. Logo and favicon

The logo shows a small workflow: a circle (the Action), a diamond (the condition), and two branches at right
angles that end with a circle (the reactions). It reads as a decision tree.

Files are in `assets/logos/`:

| File | Use |
| --- | --- |
| `mark_fork.svg` | Logo in the interface. It uses `currentColor`. |
| `wordmark_fork.svg` | Logo and the word "AREA" (text converted to paths). It uses `currentColor`. |
| `mark_fork_cyan.svg`, `wordmark_fork_cyan.svg` | Fixed color for dark backgrounds (`#7FE3F0`). |
| `mark_fork_teal.svg`, `wordmark_fork_teal.svg` | Fixed color for light backgrounds (`#006879`). |
| `favicon.svg` | Favicon. It follows the theme of the system (`prefers-color-scheme`). |
| `favicon.ico`, `favicon-16.png`, `favicon-32.png`, `favicon-48.png` | Favicon for old browsers: cyan mark on a dark tile. |
| `icon-192.png`, `icon-512.png` | Web app icon and store icon. |
| `android/ic_launcher*.xml` | Android adaptive icon (background, foreground, monochrome layer for themed icons). |

Rules:

- In the interface, put the logo inline (SVG in the page) with `currentColor`. Its color is the token `logo`,
  which is `text` in the two themes. So the logo follows the theme of AREA, not the theme of the system.
- The favicon has its own drawing, with thicker lines, for 16 and 32 px. Do not use `mark_fork.svg` as a favicon.
- One color only. Do not add a gradient, a shadow or an outline.
- Keep a free space around the logo equal to the diameter of the Action circle.
- Minimum size: 16 px for the favicon, 24 px for the mark in the interface, 96 px wide for the wordmark.
- On Android, the drawing stays in the safe zone: a circle of 66 dp in the center of the 108 dp canvas.

## 3. Colors

Use the tokens. Do not write a color value in a component.
The token names are the same in all the themes. Only the values change.

| Token | Dark | Light | Use |
| --- | --- | --- | --- |
| `bg` | `#0B0F10` | `#F2F5F6` | Page background |
| `surface` | `#12181A` | `#FFFFFF` | Cards |
| `surface-2` | `#1B2427` | `#E8EEF0` | Hover, raised zones |
| `overlay` | `#12181A` at 80 % | `#FFFFFF` at 80 % | Glass: header, panels, menus (with a 20 px blur) |
| `border` | `#2C373B` | `#CBD5D8` | Separators and card edges (decoration only) |
| `border-strong` | `#7E8F95` | `#66767C` | Edges of controls (fields, buttons, switches) |
| `text` | `#F2F7F8` | `#0B1214` | Main text |
| `text-muted` | `#AEBEC3` | `#44545A` | Secondary text, labels |
| `accent` | `#7FE3F0` | `#006879` | Main button, active item, selected node |
| `accent-hover` | `#A6EEF7` | `#004E5B` | Main button on hover |
| `on-accent` | `#04171B` | `#FFFFFF` | Text on `accent` |
| `success` | `#7FDBA3` | `#13683A` | Run succeeded, service connected |
| `warning` | `#F2C46D` | `#7A5200` | Connection expires soon |
| `danger` | `#FF9EA7` | `#B3261E` | Run failed, validation error |
| `focus` | `#FFFFFF` | `#0B1214` | Focus ring |
| `logo` | = `text` | = `text` | Logo in the interface |

The cyan is lighter in the dark theme and darker in the light theme. This keeps the contrast in the two themes.

**A status always has an icon, a label and a color.** Never show a status with the color only.

### Color vision mode

The settings panel has a "Color vision" option. It changes only the status colors. The other tokens stay the same.

| Token | Dark | Light |
| --- | --- | --- |
| `success` | `#7AB8FF` (blue) | `#0050B0` (blue) |
| `warning` | `#F0E442` (yellow) | `#6E5600` (brown) |
| `danger` | `#FF8FD0` (magenta) | `#B0006E` (magenta) |

Why: we simulated protanopia, deuteranopia and tritanopia (Machado 2009 model) and measured the distance between
the colors (CIE Lab, ΔE). Two colors are easy to tell apart above about 10.

| Case | Default colors | Color vision mode |
| --- | --- | --- |
| Dark, worst pair | 2.1 (`success` and `danger`, deuteranopia) | 11.0 |
| Light, worst pair | 4.5 (`warning` and `danger`, deuteranopia) | 11.5 |

An orange accent was also tested. In the light theme, it was too close to `warning` for protanopia (ΔE 1.6).
So the accent stays cyan.

### Contrast (WCAG AA)

Contrast ratios were calculated on the worst background for each color (`bg`, `surface` and `surface-2`).

| Pair | Dark (lowest) | Light (lowest) | Minimum |
| --- | --- | --- | --- |
| `text` on the backgrounds | 14.63 | 16.13 | 4.5 |
| `text-muted` on the backgrounds | 8.25 | 6.73 | 4.5 |
| `accent` on the backgrounds | 10.65 | 5.50 | 4.5 |
| `success`, `warning`, `danger` on the backgrounds | 8.06 | 5.58 | 4.5 |
| Color vision mode, status colors | 7.60 | 5.50 | 4.5 |
| `on-accent` on `accent` | 12.37 | 6.45 | 4.5 |
| `border-strong` on the backgrounds | 4.71 | 4.03 | 3 (control edge) |
| `focus` on the backgrounds | 15.81 | 16.13 | 3 |
| `border` on `bg` | 1.57 | 1.36 | Decoration only |

`border` is too light to show the edge of a control. Use `border-strong` for fields, buttons and switches.

## 4. Typography

| Role | Font | Size | Weight |
| --- | --- | --- | --- |
| Display XL (home page only) | Michroma | 56 | Regular |
| Display L | Michroma | 40 | Regular |
| Display M | Michroma | 28 | Regular |
| Display S | Michroma | 18 | Regular |
| Body L | IBM Plex Sans KR | 18 | Regular |
| Body M (default) | IBM Plex Sans KR | 16 | Regular |
| Body S | IBM Plex Sans KR | 14 | Regular, Medium for buttons |
| Label | IBM Plex Sans KR | 13 | Medium |

- Line height: 1.15 for Michroma, 1.5 for the body text.
- Michroma is very wide. Use it for short titles only, never for a paragraph or a button.
- Michroma has one weight (Regular). Do not make it bold: the browser then makes a false bold.
- IBM Plex Sans KR has no italic. Do not use italic.
- Michroma has all the French accents. It has no narrow no-break space (U+202F). Before `: ; ! ?` in French
  titles, use the normal no-break space (U+00A0).
- Host the fonts with the product. Both fonts use the SIL Open Font License.

## 5. Space, shape and size

| Family | Values |
| --- | --- |
| Space (base 4) | 4, 8, 12, 16, 24, 32, 48, 64, 96 |
| Radius | 4 (fields), 8 (buttons, switches), 12 (cards, panels), pill (status chips) |
| Border | 1 px |
| Touch target | 44 px minimum (48 dp on Android) |

## 6. Icons

- Use **Lucide** (https://lucide.dev), on the web and on the mobile. It is the default icon set of shadcn/ui.
  - Web: the `lucide-react` package.
  - Android: import the Lucide SVG files as vector drawables.
- Alternative: Reicon (https://reicon.dev). It has a React package only. Do not mix the two sets.
- Icons are 20 px in text, 16 px in chips. Stroke width: the Lucide default (2).
- An icon alone (no text) needs an accessible name (`aria-label` on the web, `contentDescription` on Android).
- Do not use emojis in the interface.

## 7. Components

Do not build components from zero when a good one exists.

- **shadcn/ui** (https://ui.shadcn.com) for the base components: buttons, fields, switches, dialogs, menus,
  tabs. They use Radix UI, so the keyboard and screen reader support is already there (focus trap, Escape key).
  Map the shadcn CSS variables to our tokens (`--background` to `bg`, `--primary` to `accent`, `--ring` to `focus`).
- **React Bits** (https://reactbits.dev) for some animated parts, for example the product animation of the home
  page. Check that each one stops with `prefers-reduced-motion`.

| Component | Rule |
| --- | --- |
| Main button | `accent` background, `on-accent` text. One per screen or panel. |
| Other buttons | Transparent, `border-strong` edge, `text` color. Hover: `surface-2`. |
| Disabled button | `text-muted` text, `border` edge. Show the reason next to it (for example "Turn on the workflow to run it."). |
| Field | `bg` background, `border-strong` edge, radius 4. Error: 2 px `danger` edge, and an error text under the field. |
| Switch | `border-strong` when off, `accent` when on. The label says the state. |
| Status chip | Pill, `border-strong` edge, icon and label in the status color. |
| Card | `surface`, `border` edge, radius 12. |
| Panel, menu, dialog | `overlay` with blur, `border` edge, radius 12. |
| Focus | 3 px ring in `focus`, 3 px from the element. Always visible with the keyboard. |

## 8. Motion

- Duration 200 ms, easing `cubic-bezier(.2, .7, .2, 1)`.
- On the web, elements not yet seen are blurred and become clear when the user scrolls to them.
- The product animation on the home page has a pause button.
- With `prefers-reduced-motion` (web) or "Remove animations" (Android), stop all animations, the blur and the
  smooth scroll.

## 9. Text in the interface

- Write the English text in ASD-STE100: short sentences, active voice, simple words, imperative for actions.
- Use the words of the subject, and the same word for the same thing: Action, Reaction, Workflow, Condition,
  Service, Run. Do not use "trigger" in the interface. The first node of a workflow is the "Action node".
  The table below maps each word to the subject.

  | Word in the interface | Word in the subject | Meaning |
  | --- | --- | --- |
  | Action | Action | Event that a hook detects. It starts a workflow. |
  | Reaction | REAction | Task that the product does after an Action. |
  | Workflow | Workflow | Action node, Reaction nodes, and at most one Condition node. |
  | Condition | Condition node | Test with two branches. The branches do not merge. |
  | Service | Service | Provider of Actions and Reactions (for example Google). |
  | Run | Execution | One execution of a workflow, with its result. |
- An error message says what is wrong, then what to do.
  Example: "The key node_2.sumary does not exist. Select a key from the list."
- Say what the product does, with facts.
- Do not invent content (numbers, users, logos). Use visible placeholders in brackets.
- The interface has two languages: English first, then French. French text is longer: do not set fixed widths
  on text.

## 10. Settings panel

The settings button is in the header, on all the screens. The panel has:

- Language: English, Français.
- Theme: Dark, Light.
- Color vision: Default, Color vision mode.
- Push notifications: later.

## 11. Jetpack Compose mapping

Material 3 color roles:

| Material 3 role | Token |
| --- | --- |
| `primary` | `accent` |
| `onPrimary` | `on-accent` |
| `background` | `bg` |
| `onBackground` | `text` |
| `surface` | `surface` |
| `onSurface` | `text` |
| `surfaceVariant`, `surfaceContainerHigh` | `surface-2` |
| `onSurfaceVariant` | `text-muted` |
| `outline` | `border-strong` |
| `outlineVariant` | `border` |
| `error` | `danger` |

`success` and `warning` have no Material 3 role. Add them as extra colors of the theme (for example with a
`CompositionLocal`). The color vision mode changes `success`, `warning` and `error`.

Material 3 typography:

| Material 3 style | Charter role |
| --- | --- |
| `displayMedium` | Display M (28 sp) |
| `titleLarge` | Display S (18 sp) |
| `bodyLarge` | Body L (18 sp) |
| `bodyMedium` | Body M (16 sp) |
| `bodySmall` | Body S (14 sp) |
| `labelMedium` | Label (13 sp) |

Display XL and Display L are for the web. They are too large for a phone screen.

Material 3 shapes: `extraSmall` 4 dp (fields), `small` 8 dp (buttons), `medium` and `large` 12 dp (cards, sheets).

## Sources

- WCAG 2.2, contrast (minimum): https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum.html
- WCAG 2.2, non-text contrast: https://www.w3.org/WAI/WCAG22/Understanding/non-text-contrast.html
- WCAG 2.2, use of color: https://www.w3.org/WAI/WCAG22/Understanding/use-of-color.html
- Machado, Oliveira, Fernandes (2009), simulation of color vision deficiency:
  https://www.inf.ufrgs.br/~oliveira/pubs_files/CVD_Simulation/CVD_Simulation.html
- Michroma (SIL OFL): https://fonts.google.com/specimen/Michroma
- IBM Plex Sans KR (SIL OFL): https://fonts.google.com/specimen/IBM+Plex+Sans+KR
- Lucide: https://lucide.dev
- Reicon: https://reicon.dev
- shadcn/ui, theming: https://ui.shadcn.com/docs/theming
- React Bits: https://reactbits.dev
- Material 3 color roles: https://m3.material.io/styles/color/roles
- Material 3 in Compose: https://developer.android.com/develop/ui/compose/designsystems/material3
