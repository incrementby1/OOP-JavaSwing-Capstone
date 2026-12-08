# Morsel — Brand Identity & Color Palette

## 1. Brand Identity

### Brand Essence
**Morsel** is a neighborhood-craft food ordering and delivery desktop platform connecting **Customers**, **Merchants**, **Riders**, and **Admins** in a warm, tactile workspace.

- **Personality**: Warm, appetizing, approachable, and reliable — pairing a subtle **Blush-Rose Light** surface tint with a warm **Espresso Dark** mode and clean Stitch-inspired operational structure.
- **Tagline**: *"Warm bites, delivered right."* (UI subtitle: *"Local kitchens. Fast dispatch."*)
- **Logo & Iconography**:
  - Circular fork-and-spoon mark ([icon-192.png](../src/main/resources/icons/icon-192.png), [icon-512.png](../src/main/resources/icons/icon-512.png)) displayed in the sidebar brand rail, `AuthPanel`, `ProfilePanel`, and `JFrame` icon.

---

## 2. Color Palette (Blush-Rose Light & Espresso Dark)

Light mode replaces plain white/sterile gray with a **warm hint of blush red** (`#FDF1EF` canvas, `#F8E2DF` sidebar) while keeping cards crisp (`#FFF9F8`) for high legibility.

### Brand & Accent Tokens

| Token | Light Mode (Blush Rose) | Dark Mode (Espresso) | Role |
| :--- | :--- | :--- | :--- |
| `brand.accent` | `#E05A47` | `#E06B58` | Primary CTAs (`Login`, `Checkout`, `Refresh Users`, `Edit Profile`) |
| `brand.navActive` | `#F2B5AA` | `#E06B58` | Active sidebar navigation button fill |
| `brand.navItem` | `#F5DDD9` | `#2B231F` | Secondary sidebar & default buttons |
| `brand.accentStrong` | `#B83D2D` | `#FFB792` | Focus rings, inline links, tab underlines |

### Surface & Neutral Tokens

| Token | Light Mode (Blush Rose) | Dark Mode (Espresso) | Role |
| :--- | :--- | :--- | :--- |
| `surface.canvas` | `#FDF1EF` | `#18120F` | Window, root pane, and main workspace backdrop |
| `surface.sidebar` | `#F8E2DF` | `#201A17` | Persistent left navigation rail (`BaseDashboardPanel`) |
| `surface.toolbar` | `#F9EAE7` | `#201A17` | Filter toolbars, table footers, 4-col side feed cards |
| `surface.card` | `#FFF9F8` | `#251E1B` | Elevated cards, Auth/Profile cards, KPI tiles, table cards |
| `surface.tableAlt` | `#FAF0EE` | `#2B231F` | Alternating `JTable` row striping |
| `surface.tableHeader` | `#F4D9D5` | `#2F2925` | `TableHeader.background` |
| `border.subtle` | `#E8CFCB` | `#52443C` | Card outlines, dividers, `Table.gridColor` |

### Typography & Ink Tokens

| Token | Light Mode (Blush Rose) | Dark Mode (Espresso) | Role |
| :--- | :--- | :--- | :--- |
| `ink.primary` | `#2A1C1A` | `#EDE0DB` | Headings, labels, table cells |
| `ink.secondary` | `#6B4D48` | `#D8C2B9` | Subtitles, metadata, role labels, footer counts |
| `ink.muted` | `#9A7B76` | `#A08D84` | Placeholders, disabled text |
| `ink.onAccent` | `#FFFFFF` | `#18120F` | Primary CTA button text |

### Semantic Status Tokens

| Status / Meaning | Light Foreground | Light Pill Fill | Dark Foreground | Dark Pill Fill |
| :--- | :--- | :--- | :--- | :--- |
| **Success / Online / Delivered / Received** | `#166534` | `#DCFCE7` | `#86EFAC` | `#193826` |
| **Warning / Sent / Preparing** | `#9A3412` | `#FFEDD5` | `#FDBA74` | `#3D2614` |
| **Info / Dispatch / In Transit** | `#1D4ED8` | `#DBEAFE` | `#93C5FD` | `#1B2C4A` |
| **Danger / Offline / Cancelled** | `#B91C1C` | `#FEE2E2` | `#FCA5A5` | `#3F1B1B` |

---

## 3. Shape & Input Rounding

- **Input Fields (`arc = 14`, `margin = 4,10,4,10`)**: Applied globally in FlatLaf properties across `TextComponent`, `TextField`, `PasswordField`, `ComboBox`, and `Spinner`.
- **Buttons**: `Button.arc = 12`
- **Cards, Toolbars & Tables**: `14–16px` (`AuthPanel`: `20px`)
- **Status Pills**: Full pill corners (`arc = height`) via `UiComponents.StatusPillLabel`.
