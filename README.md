# Lock!n

An Android app that blocks distracting apps and makes you wait **30 minutes** before you can loosen any rule. Tightening a rule takes effect right away.

The wait is the point: by the time it ends, the urge has usually passed.

Built with React Native, Expo, Tailwind CSS (Uniwind) and a native Kotlin module. The interface is in Brazilian Portuguese.

<p>
  <img src="modules/lockin/android/src/main/res/drawable-nodpi/lockin_previa_hoje.png" alt="Today widget: a 24-hour dial with the day's total and the three most used apps" height="200">
  <img src="modules/lockin/android/src/main/res/drawable-nodpi/lockin_previa_apps.png" alt="Time per app widget: the dial next to a list of apps" height="200">
</p>
<p>
  <img src="modules/lockin/android/src/main/res/drawable-nodpi/lockin_previa_frase.png" alt="Phrase widget: a motivational phrase, the day's total and the goal streak" height="100">
</p>

<sub>Home screen widgets, drawn with sample data.</sub>

## Features

- **Blocking rules:** block an app all day, on a schedule, or after a daily limit.
- **30-minute wait:** loosening a rule, ending the timer or turning protection off starts a countdown. When it ends, you can keep the rule, open the app for 15 minutes, or confirm the change.
- **App groups:** put several apps under one rule. The limit adds up the time of all of them.
- **Focus timer:** block everything except the phone and essential apps.
- **Daily goal and streak:** see how many days in a row you stayed within your goal.
- **Goal reminders:** a full-screen reminder 10 minutes before the daily goal, 10 minutes past it, and every 30 minutes of use after that, plus notifications 30 minutes before and on reaching it. It does not block: you can open the app again.
- **Weekly summary:** daily totals, most used apps, a comparison with the week before, and a notification on Sundays.
- **Motivational phrases:** a new one each time you try to open a blocked app.
- **Widgets:** three resizable widgets, in light and dark themes.

Usage data stays on the device. There is no account, server or analytics.

## Install

Download the APK from the [latest release](https://github.com/nahtanpng/lockin/releases/latest) and open it on your phone. It needs Android 7.0 or newer and a 64-bit ARM (arm64) device, which covers most current phones.

1. Allow your browser or file manager to install unknown apps when Android asks.
2. Open Lock!n and grant the permissions it lists: display over other apps, usage access, notifications and battery.
3. If Android says a permission is a restricted setting, open the app's system info screen, tap the menu and choose "Allow restricted settings".

> [!WARNING]
> Do not use "Force stop" on Lock!n. It stops the blocking service, and nothing is blocked until you open Lock!n again.

## Build from source

You need Node.js, [mise](https://mise.jdx.dev) (it installs JDK 17) and the Android SDK in `~/Android/Sdk`.

```bash
npm install
mise install
npm run android   # builds, installs on the connected phone and starts Metro
```

It does not run in Expo Go, because of the native module.

## Building the APK

```bash
npm run apk
```

This creates a signed release APK for arm64 phones. The first run generates a signing key in `~/.local/share/lockin-chave`, outside the repository. **Back that folder up:** without it, you cannot update the installed app without losing its data.

To update an installed app and keep its rules, raise `version` and `versionCode` in `app.json` and install the new APK over it. Development and release builds have different signatures, so switching between them requires uninstalling.

## Scripts

| Command | What it does |
| --- | --- |
| `npm test` | Tests formatting and geometry (Vitest) |
| `npm run test:nativo` | Tests rules, groups, phrases, goal reminders, weekly summary and widget drawing (JUnit and Robolectric) |
| `npm run previas` | Redraws the images of the widget picker |
| `npm run tipos` | Type checks the project |
| `npm run lint` | Runs the linter |

The native scripts need the generated `android` folder. `npm run android` creates it, or run `npx expo prebuild --platform android`.

Development builds have a button in Settings that speeds time up 60×, so the 30-minute wait takes 30 seconds.

## How it works

- **Kotlin decides, React Native displays.** State and rules live in `modules/lockin`, because blocking has to work while the app is closed.
- **Detection:** a foreground service asks `UsageStatsManager` which app is in front, once per second while the screen is on. It does not use an accessibility service, because some banking apps refuse to open while one is on.
- **Blocking:** a native screen covers the blocked app, which is then sent to the background.
- **Measuring:** screen time comes from Android's `UsageStatsManager`.
- **Waiting:** the countdown uses the device's internal clock, so changing the time does not shorten it.

Code, comments and interface text are in Portuguese.

## Known limitations

- Uninstalling the app, clearing its data, stopping it from the system or removing its permissions gets around the wait.
- A blocked app can show for about a second before the blocking screen covers it.
- Picture-in-picture video is not blocked.
- Changing the device's date resets the daily limits.
- Android keeps only a few days of usage history, so longer comparisons start from the day you install the app.

## License

[MIT](LICENSE). The Archivo fonts in `assets/fonts` are licensed separately, under the [SIL Open Font License](assets/fonts/OFL.txt).
