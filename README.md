# Zoomies

**Zoom in on your pet's best moments.**

Zoomies is an Android social app built for pet owners to share photos and short video clips of their pets, manage pet profiles, discover other pet lovers, organize local playdates and events, and swap pet-care tips.

---

## Screenshots

| Sign In | Home Feed | Video Post | Account |
| :---: | :---: | :---: | :---: |
| ![Sign In](docs/screenshots/sign-in.png) | ![Home Feed](docs/screenshots/feed.png) | ![Video Post](docs/screenshots/video-post.png) | ![Account](docs/screenshots/account.png) |

---

## Features

- **Authentication** — Email/password sign-up, sign-in, password reset, and **Continue with Google** via Android Credential Manager and Firebase Auth.
- **Photo & Video Feed** — 2-column staggered grid feed supporting high-resolution pet photos and short video clips (up to 15s), with automatic video trimming/compression and local disk caching for instant replay.
- **Likes, Comments & Sharing** — Real-time likes (transactional counters), threaded comments on posts and tips, and native Android share sheet support.
- **Pet Profiles** — Add, edit, and delete pets with photos, species, and breed, and tag pets directly in posts.
- **Search & Public Profiles** — Search accounts by username or filter posts by pet species (`Dog`, `Cat`, `Bird`, `Rabbit`, `Hamster`, `Fish`, `Reptile`, `Other`), and browse any user's public profile.
- **Events & Playdates** — Create upcoming pet meetups and join or leave events with live attendee counts.
- **Tips & Questions** — Post care tips or ask questions to the community with comment discussions.

---

## Tech Stack

- **Language:** Kotlin (JVM 11)
- **UI:** Android Views (XML), Material Design 3, `StaggeredGridLayoutManager`, Edge-to-Edge layout
- **Backend:** Firebase Authentication, Cloud Firestore, Firebase Analytics
- **Google Sign-In:** AndroidX Credential Manager (`androidx.credentials`) + Google ID library
- **Media:** Android Photo Picker (`PickVisualMedia`), `ImageDecoder` / `BitmapFactory`, AndroidX Media3 (`ExoPlayer`, `PlayerView`, `Transformer`)
- **Min / Target SDK:** Android 7.1 (API 25) / API 37

---

## Project Structure

```text
app/src/main/java/com/example/zoomiespetapp/
├── data/
│   ├── FirebaseRefs.kt       # Firestore collection names and Firebase singletons
│   ├── model/                # User, Pet, PetPost, PetEvent, Tip, Comment
│   └── repository/           # Auth, User, Pet, Post, Event, Tip, Comment repositories
├── ui/
│   ├── account/              # Account hub (My posts, Events, Tips)
│   ├── auth/                 # Sign in, Sign up, Google Sign-In helper, validators
│   ├── comments/             # Shared comments screen for posts and tips
│   ├── common/               # Base64ImageLoader, edge-to-edge, formatting, grid helpers
│   ├── events/               # Events list & editor
│   ├── home/                 # HomeActivity, FeedFragment, SearchFragment, PostGridAdapter
│   ├── pets/                 # Manage pets & pet editor
│   ├── post/                 # CreatePostActivity & PostDetailActivity (photo + video)
│   ├── profile/              # Public UserProfileActivity
│   └── tips/                 # Tips & questions list & editor
└── util/
    ├── Background.kt         # Background thread pool for media processing
    ├── ImageEncoder.kt       # Single-pass image scaling & JPEG compression
    ├── VideoProcessor.kt     # Video thumbnailing, 15s trimming, 540p transcoding & chunking
    └── VideoCache.kt         # Local LRU cache for downloaded video clips
```

---

## Firestore Schema

Zoomies runs entirely on Cloud Firestore (no Firebase Storage bucket required):

| Collection | Purpose |
|---|---|
| `tbl_users` | User profiles keyed by Firebase Auth `uid` (`username`, `fullname`, `email`, `bio`, `pet_count`) |
| `tbl_pets` | User pets (`pet_id`, `user_id`, `name`, `species`, `breed`, `photo_data`) |
| `tbl_pet_posts` | Feed posts (`post_id`, `user_id`, `username`, `pet_id`, `pet_name`, `pet_species`, `description`, `media_type`, `photo_thumb`, `photo_ratio`, `video_duration_ms`, `video_chunk_count`, `likes_count`, `comments_count`, `timestamp`) |
| `tbl_post_photos` | Full-resolution Base64 JPEG data separated from feed documents to keep feed reads lightweight |
| `tbl_post_video_chunks` | 512 KiB Base64 chunks (`{postId}_{index}`) for short video posts (up to 15s / 5 MiB) |
| `tbl_post_likes` | Per-user like records (`{postId}_{uid}`) verified transactionally against `likes_count` |
| `tbl_events` | Playdates and meetups (`title`, `location`, `event_date`, `attendee_ids`) |
| `tbl_tips` | Community tips and questions (`type`, `content`, `comments_count`) |
| `tbl_comments` | Comments linked to either a post or a tip (`parent_type`, `parent_id`, `content`) |

Security rules enforcing owner-only writes, atomic like counters, and chunk validation live in [`firestore.rules`](firestore.rules).

---

## Setup & Installation

### Prerequisites
- Android Studio (latest stable with Android SDK 37 & JDK 21+)
- A Firebase project on the Spark (free) or Blaze plan

### 1. Clone the repository
```bash
git clone https://github.com/zoesofialopezcics-netizen/ZoomiesPetApp.git
cd ZoomiesPetApp
```

### 2. Configure Firebase
1. Create a project in the [Firebase Console](https://console.firebase.google.com/) and register an Android app with package name `com.example.zoomiespetapp`.
2. Download `google-services.json` and place it in `app/google-services.json`.
3. Enable **Authentication** → **Email/Password** and **Google** sign-in providers.
   - For Google Sign-In, add your debug/release SHA-1 fingerprint in Firebase Project Settings so `google-services.json` includes your OAuth client IDs.
4. Create a **Cloud Firestore** database, then copy the contents of [`firestore.rules`](firestore.rules) into **Firestore Database → Rules** and click **Publish**.

### 3. Build & Run
Open the project in Android Studio and run the `app` configuration, or build via Gradle:

```bash
# Build debug APK
./gradlew assembleDebug

# Install on a connected device or emulator
./gradlew installDebug

# Build release APK
./gradlew assembleRelease
```
