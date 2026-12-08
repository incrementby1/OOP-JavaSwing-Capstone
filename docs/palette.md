# Morsel — Brand Identity & Color Palette

## 1. Brand Identity

### Brand Essence
**Morsel** is a neighborhood-craft food ordering and delivery desktop platform connecting **Customers**, **Merchants**, **Riders**, and **Admins** in a warm, tactile workspace.

- **Personality**: Warm, appetizing, approachable, and reliable — pairing the inviting warmth of a cozy bistro menu (**Peach Light** & **Espresso Dark**) with crisp operational clarity.
- **Tagline**: *"Warm bites, delivered right."* (UI subtitle: *"Local kitchens. Fast dispatch."*)
- **Voice & Microcopy**:
  - Action-first and welcoming for **Customers** (*"Browse today's menu"*, *"Your cart is empty — add dishes from the Menu tab"*).
  - Crisp and operational for **Merchants & Riders** (*"Incoming & Active Orders"*, *"Go Online to receive dispatch"*, *"Ready (Assign Rider)"*).
  - Clear validation, confirmation prompts on destructive actions, and descriptive error feedback.
- **Logo & Iconography**:
  - Existing circular fork-and-spoon mark ([icon-192.png](../src/main/resources/icons/icon-192.png), [icon-512.png](../src/main/resources/icons/icon-512.png)) wired as the `JFrame` application icon in `Client`.
  - Monochrome mark pairs cleanly with Peach & Espresso surfaces so food photography thumbnails remain the hero visual element.

---

## 2. Color Palette (Peach Light & Espresso Dark)

Morsel replaces sterile system grays (`#F0F0F0`) with a **Peach Light** daylight palette and an **Espresso Dark** evening palette.

### Brand & Accent Tokens

| Token | Light Mode (Peach) | Dark Mode (Espresso) | Role |
| :--- | :--- | :--- | :--- |
| `brand.accent` | `#F4A989` | `#D98265` | Primary accent (`@accentColor`), selected rows, active highlights |
| `brand.accentHover` | `#E99070` | `#E99A7D` | Button / interactive hover state |
| `brand.accentPressed` | `#D97855` | `#C66E51` | Button pressed state |
| `brand.accentStrong` | `#D98265` | `#E99A7D` | TabbedPane underline, focus rings, inline links |
| `brand.accentSoft` | `#FCEAE1` | `#49352F` | Soft container tint, selected tab background |

### Surface & Neutral Tokens

| Token | Light Mode (Peach) | Dark Mode (Espresso) | Role |
| :--- | :--- | :--- | :--- |
| `surface.canvas` | `#FFF1E8` | `#1D1A19` | Window, root pane, and main content backdrop |
| `surface.sidebar` | `#FCEAE1` | `#241E1C` | Left navigation rail (`BaseDashboardPanel`) |
| `surface.card` | `#FFF8F4` | `#292321` | Elevated cards (`AuthPanel`, `ProfilePanel`, KPI metric cards) |
| `surface.table` | `#FCEAE1` | `#292321` | `JTable` & `JScrollPane` background |
| `surface.tableAlt` | `#FFF1E8` | `#322A27` | Alternating `JTable` row striping (`Table.alternateRowColor`) |
| `surface.tableHeader` | `#F4D5C5` | `#382C28` | `TableHeader.background` |
| `border.subtle` | `#F0DDD3` | `#493A34` | Card outlines, dividers, `Table.gridColor` |

### Typography & Ink Tokens

| Token | Light Mode (Peach) | Dark Mode (Espresso) | Role |
| :--- | :--- | :--- | :--- |
| `ink.primary` | `#342824` | `#FFF3ED` | Headings, labels, table cells, high-contrast button ink on Peach |
| `ink.secondary` | `#6E564E` | `#D6C3BA` | Subtitles, metadata, role labels, field captions |
| `ink.muted` | `#9A8279` | `#947F76` | Placeholders, disabled text, empty-state hints |
| `ink.onDarkButton` | `#342824` | `#1D1A19` | Primary text on `#F4A989` (Light) and `#D98265` (Dark) buttons |

### Semantic & Order Lifecycle Status Tokens

| Status / Meaning | Light Foreground | Light Pill Fill | Dark Foreground | Dark Pill Fill | Usage |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Success / Online / Delivered / Received** | `#166534` | `#DCFCE7` | `#86EFAC` | `#193826` | Rider Online badge, `DELIVERED`, `RECEIVED` |
| **Warning / Sent / Preparing** | `#9A3412` | `#FFEDD5` | `#FDBA74` | `#3D2614` | `SENT`, `PREPARING`, pending attention |
| **Info / Dispatch / In Transit** | `#1D4ED8` | `#DBEAFE` | `#93C5FD` | `#1B2C4A` | `DRIVER_ASSIGNMENT`, `DELIVERY` |
| **Danger / Offline / Cancelled** | `#B91C1C` | `#FEE2E2` | `#FCA5A5` | `#3F1B1B` | `CANCELLED`, Rider Offline badge, destructive actions |

---

## 3. Typography, Shape & Elevation System

- **Font Stack**: `Segoe UI` primary UI font; `Consolas` monospaced reserved for raw IDs/logs where needed.
- **Type Scale**:
  - **Display / Page Title**: `24pt` Bold (`AuthPanel`, Dashboard titles)
  - **Section / Card Header**: `16pt` Bold
  - **KPI Metric Value**: `22pt` Bold
  - **Body / Table Cell**: `13pt` Regular
  - **Status Pill / Caption**: `11–12pt` Bold / SemiBold
- **Corner Radii (`arc`)**:
  - Auth & Profile Cards: `16–20px`
  - KPI & Dashboard Cards: `14px`
  - Buttons & Inputs: `10–14px` (`Button.arc = 14`, `TextField.arc = 10`, `Component.arc = 12`)
  - Status Badges: `999px` pill corners

---

## 4. FlatLaf Properties Mapping

Theme property files live in `src/main/resources/themes/`:
- [FlatLightLaf.properties](../src/main/resources/themes/FlatLightLaf.properties)
- [FlatDarkLaf.properties](../src/main/resources/themes/FlatDarkLaf.properties)

Custom `Morsel.*` UI defaults (e.g., `Morsel.sidebarBackground`, `Morsel.cardBackground`, `Morsel.secondaryForeground`, `Morsel.status.*`) are defined in both `.properties` files so every custom card, badge, and table renderer updates automatically on `FlatLaf.updateUI()`.
