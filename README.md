# Plyzer (Android, Kotlin, Stockfish 19)

Created by Danszzz, Claude & Gemini

A complete Android application built with **Kotlin**, **Jetpack Compose (Material 3)**, **StateFlow**, **Coroutines**, and the **Stockfish 19 UCI Engine**.

---

## 📋 Features

1. **Interactive Dual-Color Board**: The user makes moves for **both White and Black**. The app never moves pieces automatically.
2. **Instant Stockfish 19 Analysis**:
   - Stockfish 19 runs fully offline via local process execution (`ProcessBuilder`).
   - Analyzes candidate moves for the next turn in real-time.
   - Old analysis is immediately stopped (`stop`, `isready`, generation ID matching) and replaced when a new move is made.
3. **Move Quality Evaluation (Expected Points - EP)**:
   - Evaluates each user move based on Expected Points loss:
     $$\text{EP}(\text{cp}, \text{rating}) = \frac{1}{1 + e^{-k(\text{rating}) \cdot \text{cp}}}$$
   - Rating-dependent curve steepness $k(\text{rating})$ interpolates linearly from $k=0.0028$ (rating 400) to $k=0.0042$ (rating 2500).
   - Labels assigned: **Book (📖)**, **Brilliant (!!)**, **Great (!)**, **Best (★)**, **Excellent (✓)**, **Good (👍)**, **Inaccuracy (?!)**, **Mistake (?)**, **Blunder (??)**, **Miss (X)**.
4. **Candidate Move Arrows & Score Badges**:
   - Up to $N$ candidate arrows (MultiPV 1–5) rendered directly on the board.
   - Visual hierarchy by rank: Rank 1 is thickest with full opacity and target square highlight.
   - Score labels (+0.3, -1.2, M3) rendered on arrows.
5. **Interactive Controls & Customization**:
   - Undo/Redo, Flip Board, New Game, Copy FEN/PGN.
   - Move history with instant position preview.
   - Collapsible raw Stockfish UCI log panel.
   - Full Settings screen: ELO rating, MultiPV candidate count, visible arrow count, arrow color scheme, depth limit, CPU threads, and Hash size.

---

## 🚀 Stockfish 19 Setup Instructions

Because Android 10+ restricts executable binaries in the app data directory, Stockfish 19 is placed in the native library folder:

1. Download the official **Stockfish 19** Android release binary (e.g. `stockfish-android-arm64-universal` or `stockfish-android-armv7-neon`).
2. Rename the binary executable file to `libstockfish.so`.
3. Place the file in:
   ```
   app/src/main/jniLibs/arm64-v8a/libstockfish.so
   ```
4. `app/build.gradle.kts` is configured with `useLegacyPackaging = true`:
   ```kotlin
   packaging {
       jniLibs {
           useLegacyPackaging = true
       }
   }
   ```
   This extracts `libstockfish.so` as an executable binary in `applicationInfo.nativeLibraryDir` upon APK installation.

> ℹ️ **Note on APK Size**: Stockfish universal binary is ~80 MB. For target ARM64 builds, filtering by `abiFilters += listOf("arm64-v8a")` will optimize distribution size.

---

## 🛠️ Tuning Parameters (`ClassificationConfig.kt`)

All classification thresholds and rating parameters are centralized in `com.danszzz.plyzer.analysis.ClassificationConfig`:

```kotlin
object ClassificationConfig {
    const val RATING_MIN = 400
    const val RATING_MAX = 2800
    const val RATING_DEFAULT = 1200

    const val K_RATING_400 = 0.0028
    const val K_RATING_2500 = 0.0042

    // Loss thresholds (upper bound inclusive)
    const val LOSS_BEST_MAX = 0.005
    const val LOSS_EXCELLENT_MAX = 0.02
    const val LOSS_GOOD_MAX = 0.05
    const val LOSS_INACCURACY_MAX = 0.10
    const val LOSS_MISTAKE_MAX = 0.20

    // Special label thresholds
    const val MISS_OPPONENT_LOSS_MIN = 0.10
    const val MISS_USER_LOSS_MIN = 0.10
    const val FORCED_WIN_EP_MIN = 0.90

    const val BRILLIANT_MAX_LOSS = 0.02
    const val BRILLIANT_SOUND_EP_MIN = 0.50
    const val BRILLIANT_MAX_BEFORE_EP = 0.90

    const val GREAT_MAX_LOSS = 0.02
    const val GREAT_MIN_SECOND_BEST_DIFF = 0.15
}
```

---

## 🏗️ Building & Testing

### Build APK
```bash
./gradlew assembleDebug
```

### Run Unit Tests
```bash
./gradlew testDebugUnitTest
```

### 💾 Settings & Game Auto-Save Persistence

All application settings, board orientation, log panel state, and active game state (FEN + PGN) are automatically persisted in real-time to Android Preferences DataStore (`Context.settingsDataStore`).

#### How to Test Persistence Without Storage Data Loss:
1. Ensure your Android Studio **Run Configuration** does NOT have "Clear app storage before deployment" checked.
2. Change settings (e.g. ELO Rating, MultiPV, Piece Scale, Arrow Colors) or play chess moves.
3. Force stop the app or swipe it away from Recent Apps (`adb shell am force-stop com.danszzz.plyzer`).
4. Re-open Plyzer: all settings, board orientation, and game position are restored automatically.

---

## 📄 License & Legal Notice

- **Stockfish** is licensed under the **GNU General Public License v3.0 (GPLv3)**.
- Any distribution of this application containing Stockfish must comply with GPLv3 terms by making source code available under the GPLv3 license.
- See `LICENSE` for full GPLv3 text.
