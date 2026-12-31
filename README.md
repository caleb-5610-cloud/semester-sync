# SemesterSync

An Android app that turns course outlines, syllabi and timetable photos into a semester schedule you can review, track and export to your calendar.

> **Status:** early-stage student project. It is a prototype with no published release and has had little testing on real course documents.

## Why

At the start of term, class times, assignment deadlines and exam dates are scattered across several course outlines. SemesterSync aims to collect them in one place without typing each one in by hand.

## Features

- **AI scanner:** use the camera, pick an image from the gallery, or paste syllabus text. Claude extracts the events.
- **Review before saving:** choose which extracted events to add to your schedule.
- **Schedule views:** calendar grid and agenda, with search and category filters.
- **Categories:** classes, deadlines, exams, work, extracurriculars, study, social and holidays.
- **Priority reminders:** notifications 3 days, 2 days, 1 day, 12 hours, 6 hours and 1 hour before a deadline.
- **Calendar export:** share an `.ics` file for Google Calendar, Apple Calendar or Outlook.
- **Local storage:** events are saved on the device with Room.

## Built with

Kotlin, Jetpack Compose, Room, CameraX, OkHttp and the Claude API (`claude-haiku-5-5`) with structured outputs. The first version was generated with Google AI Studio and used Gemini; the scanner was later moved to Claude with Claude's help.

## Run it locally

You need [Android Studio](https://developer.android.com/studio) and a [Claude API key](https://platform.claude.com/).

1. Clone this repository and open the folder in Android Studio.
2. Copy `.env.example` to `.env` and set `ANTHROPIC_API_KEY` to your key. Git ignores `.env`.
3. Run the app on an emulator or a device with Android 7.0 (API 24) or later.

## Privacy and security

- Text and images you scan are sent to Anthropic's Claude API.
- The API key is packaged inside the built app, where it can be extracted. **Do not share an APK built with your own key.**

## Known limitations

- PDF files cannot be imported directly. Paste the text or use an image.
- Repeating classes are not expanded into weekly events.
- If a document gives no year, Claude infers it from today's date, so check the dates before saving.
- Reminders do not survive a device restart.
- The leftover template tests do not match the app (one refers to code that no longer exists), so the test suite currently fails.

## Next steps

- Move AI requests to a backend so the key is not in the app
- PDF import
- Weekly recurring events
- Real tests for event parsing and `.ics` export

## License

[MIT](LICENSE)
