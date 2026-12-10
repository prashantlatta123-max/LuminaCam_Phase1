# Lumina Cam (Phase 1) — Moto G31 Custom Camera

Moto G31 (Helio G85, 6GB RAM, Android 12) ke liye banaya gaya custom Camera2 + Dark Olive-Gold UI + Vivo X200/X300 ZEISS Portrait Camera app.

## GitHub Actions se Auto-APK Kaise Banayein
1. GitHub par ek naya repository banayein (e.g. `LuminaCam`).
2. Is ZIP ke andar ki **saari files aur folders** (including `.github/workflows/build.yml`) upload/push kar dein.
3. GitHub ke **Actions** tab me jayein -> **Build Lumina Cam APK** workflow automatically run hoga.
4. 2–3 minute me build green hone par **Artifacts -> LuminaCam-Phase1-Debug-APK** download karke phone me install karein.

## Phase 1 Features Included
- Exact Moto Dark Olive-Gold UI (`#161712` + `#C5CD72`): Main Viewfinder, More Modes 3×3 Grid, Accordion Settings.
- Vivo X200/X300 ZEISS Portrait Panel: 23mm–100mm Focal Bar, f/0.95–f/16 Slider, 13 ZEISS & Creative Bokeh Styles, Cine-Flare Toggle, 25 Vivo Film/CCD/Wedding/Seasons Color Styles, RAW Lighting, Shadow Tone, Aura Fill, Natural Retouch.
- Android 12 Foreground Processing Service + Live Notification Bar Progress + Optional Single-Shot Shutter Lock.
- Camera2 Hardware Diagnostics (`Settings -> ABOUT`) with RAW_SENSOR / YUV Auto-Fallback.
