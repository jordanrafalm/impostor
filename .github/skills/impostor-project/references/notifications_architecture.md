# Local party reminders — Impostor

- Shared contract: `composeApp/src/commonMain/kotlin/com/impostor/app/NotificationScheduler.kt`.
- The contract exposes `requestPermissionAndSchedulePartyReminder()`, implemented through `platformNotificationScheduler()`.
- `PARTY_REMINDER_HOUR` is 22. `PartyReminderSchedule.kt` calculates upcoming monthly reminder days: first Friday in odd-numbered months and first Saturday in even-numbered months.
- `ImpostorApp` requests/schedules the reminder after reaching Home and dismissing the blocking introduction/review prompts.
- Platform implementations live in `composeApp` platform source sets. Keep reminder scheduling independent of game setup and Firebase.

