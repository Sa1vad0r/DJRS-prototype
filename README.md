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
Java 25 · Maven · JavaFX · SQLite · BCrypt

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

- JDK 25
- Apache Maven
- A desktop environment supported by JavaFX

### Build and run

From the project root (the directory containing `pom.xml`):

```bash
mvn compile       # Compile the application
mvn javafx:run    # Launch the JavaFX desktop application
```

## Data Storage
```
data/djrs.db
```

## Importing Spotify Listening History
- using the Spotify_library folder go into profile after having logged in then hit choose that file from your computer and then import that after a moment  , it should light up the charts with your data.

## Notes and Known Bugs
- genre is a WIP
- Images will not appear without api keys 
  and will sometimes time out not allowing images to load
