# Manual Device Test Checklist

Target real-world device: **Redmi Note 11S (Android 13 / MIUI)**.
Run this checklist on `dev` before promoting any milestone release to `main`.

## 1. Reminders & Xiaomi Battery Resilience
- [ ] Grant `POST_NOTIFICATIONS` permission in **Settings**.
- [ ] Enable **Battery Optimization Settings (Recommended)** / MIUI *No restrictions* + *Autostart* for CalendarPlus.
- [ ] Create two events starting at the **exact same minute** with identical reminder offsets (e.g., 10 minutes before); verify **both** notifications fire on time.
- [ ] Create an event with a reminder, lock the screen for 10+ minutes, and verify the notification arrives reliably.
- [ ] Reboot the phone and verify upcoming reminders + persistent daily agenda notification automatically re-arm after boot (`BOOT_COMPLETED`).
- [ ] Change the device time zone in Android Settings; verify timed events shift to the new zone correctly while **all-day** events remain on their exact calendar date.

## 2. Recurrence, Exceptions & Schedules
- [ ] Create a weekly recurring event, edit **This occurrence** only, and verify other occurrences remain unchanged.
- [ ] Edit **This and future** on a middle occurrence (both timed and all-day recurring events) and verify the split creates two clean series without losing earlier exceptions.
- [ ] Create a Routine Schedule with 2+ slots, add a per-occurrence override or checklist on one generated occurrence, then edit the schedule and confirm existing overrides/checklists survive (after Phase 2 fix).

## 3. Home-Screen Widgets (`5x1` & `5x2`)
- [ ] Add both **Today Agenda** (`5x1`) and **Weekly Agenda** (`5x2`) widgets to the MIUI launcher.
- [ ] Toggle system Dark Mode and Light Mode; verify widget surfaces and text remain legible.
- [ ] Add, edit, and delete an event (and delete a category); verify widgets refresh automatically without reopening the app.
- [ ] Tap a widget and verify it opens CalendarPlus cleanly.

## 4. Checklists, Annual Events & Free Time
- [ ] Add checklist items from a template, toggle completion on one recurring occurrence, and confirm another occurrence of the same event stays unchecked.
- [ ] Add a Birthday on **Feb 29** and verify it appears on **Feb 28** in non-leap years (`2025`, `2026`, `2027`) and **Feb 29** in leap years (`2024`, `2028`).
- [ ] Open **Free time** from Agenda and confirm gaps accurately exclude scheduled events.
