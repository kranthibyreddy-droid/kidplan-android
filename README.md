# KidPlan — Kids Daily Schedule & On-Device AI Planner (Android)

An Android app built with **Kotlin + Jetpack Compose + Material 3 + WorkManager + ML Kit GenAI Prompt API (On-Device Gemini Nano)** that helps families organize their kids' daily classes, school holidays, homework, and tests — **100% generic, configurable for any family, with zero Cloud AI APIs or API keys**.

## What's Included

- **Universal IMAP Auto-Sync + 100% On-Device AI (Zero Cloud Console / Zero Cloud AI APIs)**:
  - **Initial Email Setup**: On first launch, choose which email account to sync (**Gmail, Outlook / Hotmail, Yahoo, iCloud, or any Custom IMAP server**) using an App Password stored locally in **Android Keystore (AES-256-GCM)**, or skip and configure anytime later.
  - **Update Email Anytime**: Change the synced email address, adjust the background sync interval (`2h`, `6h`, `12h`, `Daily`), edit monitored school sender filters, trigger **Sync Now**, or disconnect anytime in **Settings** or **AI Inbox**.
  - **Background Auto-Sync**: Uses Android `WorkManager` + encrypted TLS IMAP (`port 993`) to fetch matching school emails automatically, then parses them **100% on-device** using **Google ML Kit GenAI Prompt API (`com.google.mlkit:genai-prompt`)** running **Gemini Nano via Android AICore** (with automatic offline smart parser fallback).
  - **Android Share Target (`Share → KidPlan`)**: Also supports sharing any teacher email or newsletter directly from Gmail, Outlook, Schoology, or Messages to KidPlan for instant local AI extraction.
  - **On-Device AI Daily Brief**: One-tap daily priority summary and study tip right on the Today tab.
- **Generic Multi-Kid Support**:
  - Add, edit, or delete student profiles (name, grade, school, homeroom teacher, teacher email, avatar emoji, and badge color) anytime in **Settings → Students**, or load an optional sample demo schedule to explore the app.
- **5-Tab Responsive UI (Phones, Foldables & Tablets)**:
  - **Adaptive Navigation & Layouts**: Automatically adapts across Material 3 breakpoints — Bottom Navigation Bar on phones (`< 600dp`), Navigation Rail + 2-pane Today view & 2-column grids on foldables / small tablets (`600–839dp`), and Permanent Navigation Drawer + full 2-pane Today / AI Inbox / Settings & 2–3 column grids on large tablets (`>= 840dp`), with full split-screen resizing (`resizeableActivity="true"`).
  - **Today**: Interactive **Loudoun County Public Schools (LCPS) 2026–2027 & 2027–2028 Calendar** (switchable Month Grid & Strip view) highlighting official LCPS holidays, major breaks (Thanksgiving, Winter, Spring), student holidays / teacher workdays, and grading-period milestones — with an LCPS Holidays quick-jump dialog, automatic no-school class hiding, **On-Device AI Daily Brief**, daily progress bar & star rewards, and chronological classes + due tasks & events.
  - **Tasks**: Filterable by Upcoming, Due Soon, Tests & Projects, Homework, Parent Actions, and Done — with source attribution, study word chips, and direct portal/form links.
  - **Classes**: Mon–Sun weekly recurring timetable with `+ Add Class`, full **Edit Class**, **Delete Class**, and full-week overview on tablets.
  - **AI Inbox**: Connected email quick sync & **Change Email**, live **Gemini Nano (On-Device)** status & model download controls, inline school note/email extractor, and processed updates history.
  - **Settings**: Dedicated **Notifications** section (1-hour-before class push notifications with LCPS holiday skipping), **Email Auto-Sync (IMAP)** controls & sender filters, **On-Device AI** settings, and **Students** management.

## Build & Test

```bash
./gradlew testDebugUnitTest assembleDebug
```
