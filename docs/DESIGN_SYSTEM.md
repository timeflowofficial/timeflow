# TIMEFLOW Design System — Apple Minimal

## Philosophy
Pure surfaces, high-contrast typography, generous whitespace, calm rounded cards, minimal elevation, and one disciplined blue accent — tailored for Material 3 Compose with full Light & Dark mode parity.

## Color Tokens
| Token | Light | Dark | Usage |
|---|---|---|---|
| `Background` | `#F5F5F7` | `#000000` | App canvas |
| `Surface` | `#FFFFFF` | `#1C1C1E` | Cards, sheets |
| `SurfaceElevated` | `#F2F2F7` | `#2C2C2E` | Input pills, segmented controls |
| `Primary` | `#007AFF` | `#0A84FF` | Primary accent, active tab, CTAs |
| `Success` | `#34C759` | `#30D158` | Habits, completed states |
| `Warning` | `#FF9500` | `#FF9F0A` | Conflicts, medium/high deadlines |
| `Danger` | `#FF3B30` | `#FF453A` | Urgent tasks, delete, overdue |
| `OnSurface` | `#111111` | `#F5F5F7` | Primary text |
| `OnSurfaceSecondary` | `#6E6E73` | `#98989D` | Subtitles, metadata |
| `Divider` | `#E5E5EA` | `#38383A` | Subtle 0.5dp hairlines |

## Typography & Spacing
- Clear display hierarchy: `32sp Bold` screen title, `20sp SemiBold` section headers, `15sp Medium` card titles, `13sp Regular` metadata.
- 8pt spacing rhythm (`4, 8, 12, 16, 20, 24, 32dp`).
- Card radius `18dp`, pill controls `24dp`, chips `12dp`, thin `0.5dp` borders instead of heavy shadows.

## Localization
Full **English (`en`)** and **Sinhala (`si`)** string resources with runtime switching stored in DataStore and applied seamlessly via Compose / Locale resources.
