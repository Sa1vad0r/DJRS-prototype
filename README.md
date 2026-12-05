# DJRS — Personal Music Rewinds

DJRS is a Java application that turns a user's listening history into Rewinds. These are recaps of songs that the user has listened to in a selected date range. The user can create, update, and delete these rewinds and even implement songs automatically through Spotify's API.
> **Note:** This application allows for Spotify API implementation of data and manual input. Please see further details of implementing the API data if you are not using manual input.

## Authors
- Dan (DnCnMn)
- Salvador (Sa1vad0r)
- Jack (jackk3000)

## Features

- **User accounts:** Create an account and sign in. Passwords created during sign-up are hashed with BCrypt, and the signed-in user is shared through a session singleton.
- **Rewinds:** Create, edit, view, and delete Rewinds with a title and custom date range.
- **Listening-history import:** Import Spotify API information to automatically create rewinds.
- **Manual song entry:** Add songs manually to a Rewind.
- **Music library:** Browse, search, sort, edit, and delete imported songs; view listening summaries and charts.
- **Rewind insights:** Display listening statistics such as total plays, top songs, and top artists.
- **Local database:** Store user accounts, songs, artists, albums, genres, and Rewinds in a local SQLite database.

## Tech Stack
Java 17 · Maven · Gson · JUnit 5 · JavaFX · SQLite · BCrypt · JUnit 5

## Project Structure
```text
DJRS/
├── java/
│   └── com/djrs/
│       ├── Launcher.java
│       ├── MainApplication.java
│       ├── controller/       # Login, sign-up, dashboard, Rewind, profile, and settings logic
│       ├── io/               # SQLite access, DAOs, Spotify import/artwork, validation, password hashing
│       ├── model/            # User, UserSession, Song, Album, Rewind, DateRange, and analysis models
│       └── view/
│           ├── cli/          # Earlier command-line screens
│           └── gui/          # JavaFX navigation and GUI helper classes
├── layouts/                  # JavaFX FXML screen layouts
├── pom.xml                   # Maven dependencies and build plugins
├── data/                     # Created/used at runtime for the SQLite database
└── spotify.properties        # Optional local Spotify API credentials (not committed)
```

## Getting Started

### Prerequisites

- JDK 17
- Apache Maven
- A desktop environment supported by JavaFX

### Build and run

From the project root (the directory containing `pom.xml`):

```bash
mvn compile       # Compile the application
mvn javafx:run    # Launch the JavaFX desktop application
mvn test          # Run the test suite
```

## Data Storage
```text
data/djrs.db
```

## Importing Spotify Listening History
Go to profile after signing in then choose the file `Spotify_Extended_Streaming_History` and hit import button after a few seconds you should see that your tables in that view have been populated


## Known Bugs
Tested via click-through on 2026-12-04. Nothing was saved or deleted. Delete, Sign Out and Save & Generate Rewind were not clicked.

## Bugs
1. **Edit/Create page breaks in a small window.** When the window is un-maximized, the page crops to the title and dates. The track table and the Save and Cancel buttons are cut off, and scrolling does nothing, so you can't save or cancel at that size.
2. **Song count mismatch.** The home card and Edit page say 2089 songs. The rewind's first slide says "You listened to… 6494 songs", and Profile says 5,396 songs.
3. **"Played 1999 times this month!"** on the Most Listened Song slide is wrong, because the rewind covers 13 months. It's also odd that one track has 1999 plays on a single date (2023-12-04).
4. **Genre slide donut.** The "3 TOP GENRES" circle looked like a plain black disc with no colored ring. The legend was fine (Vocaloid 80%, Hip-Hop 15%, Other 5%).
5. **Add All inflates play counts.** Clicking it again added +1 to every track (1999 became 2000) instead of doing nothing or skipping duplicates. This happens whenever tracks are already there.
6. **Add Manual accepts 0 plays**, while Edit Song rejects negatives. The check is inconsistent.
7. **Track search with no matches** shows "No songs yet." That reads like an empty library, not "no results".
8. **Error messages hang around.** "Please enter a rewind title" stayed after a title was typed, and "End date must not be before the start date" stayed after the date was fixed.
9. **Minor wording and behavior issues.**
    - The date errors read differently on the Edit and Create pages ("Please pick a start and end date" vs "Pick the start and end dates").
    - The Edit Song play-count error says "must be a whole number" even for -5, which is a whole number.
    - Clicking Edit in Profile with no song selected gives no feedback.
    - A "Minimize" tooltip showed through while the Profile popup was open.

[PXL_20261205_015321830.LS~2.mp4](../../../CrossDevice/Pixel%209a/storage/DCIM/Camera/PXL_20261205_015321830.LS%7E2.mp4)

## Notes
- Even with the APIs images can take time to load but after the first call should save and be a quick load from their