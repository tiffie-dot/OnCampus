# OnCampus seed script

This folder holds a one-shot Node.js script that pushes demo data
(signals + campuses) into your Firestore project. Useful for screenshots
and live demos.

## Setup (one-time)

1. Install Node.js if you don't already have it: https://nodejs.org/
   (any LTS version, 18 or newer)

2. From a terminal in this `scripts/` folder, install the Firebase Admin SDK:

   ```
   npm install firebase-admin
   ```

3. Get a Firebase **service account key**:

   - Open https://console.firebase.google.com/
   - Pick your OnCampus project
   - ⚙️ Project Settings → Service Accounts → "Generate new private key"
   - A JSON file downloads. Save it next to this README, named exactly:

     ```
     serviceAccountKey.json
     ```

   ⚠️ This file is sensitive. **Don't commit it to git.** A `.gitignore`
   entry is already in place but double-check.

## Run

```
node seed.js
```

You should see something like:

```
OnCampus seed — starting
 upserted 5 campuses
 inserted 12 signals
Done.
```

## Re-running

The script tags every demo signal it inserts with `demo: true`. On the
next run, it deletes those tagged docs first, then re-inserts. So you
can run it as many times as you like without piling up duplicates.

## Customising

Open `seed.js` and edit the `SIGNALS` and `CAMPUSES` arrays. Each signal
is anchored to a campus's lat/long with a small offset. Change `minutesAgo`
to make a signal more or less recent, and `durationHours` to control when
it expires.
