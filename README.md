# Kino — Client Android TV Jellyfin 2.0

Client Android TV natif écrit en **Kotlin + Jetpack Compose for TV + Media3 ExoPlayer**, conçu pour offrir une expérience de salon fluide, légère et sobre (système de design **NOCTURNE**), 100 % compatible avec les serveurs **Jellyfin 10.9 / 10.10 / 10.11+**.

## Points forts

- **Design 10-foot « NOCTURNE »** : palette salle de projection (`#0B0C0E` / albâtre chaud `#F2EFE9` / accent laiton `#E2B76A`), cadres de focus *double bezel*, affiches propres sans surcharge, lavis ambiant O(1) depuis les BlurHash Jellyfin, ancrage optique fixe sur les rangées.
- **Tri & Filtrage 2.0 pour télécommande** : ruban supérieur collant (presets 1-clic, cycle de tri, vues personnalisées épinglées) + tiroir latéral de facettes live (statut, 4K/HDR/Dolby Vision, Atmos/5.1+, durée, langue audio, époque, note minimale, genres `/Items/Filters2`, regroupement des sagas) + index de saut **A–Z**.
- **Compatibilité Jellyfin complète** :
  - Découverte LAN automatique UDP `7359` + normalisation d'URL serveur (IP, ports, reverse proxy).
  - Authentification **Quick Connect** (code 6 chiffres avec polling), profils publics, mot de passe, multi-serveurs et **Mode Démo hors-ligne** intégré.
  - Les **6 types de médias** : Films, Séries (saisons/épisodes/À suivre), Musique (file d'attente persistante, paroles synchronisées, Mix instantané), Photos (visionneuse EXIF + diaporama Ken Burns), Livres & BD (lecteur natif CBZ/ZIP & PDF simple/double page 16:9), Live TV (guide EPG horizontal + enregistrements).
  - **Lecteur Cinéma Media3** : négociation `PlaybackInfo` avec `DeviceProfile` Android TV (Direct Play HEVC/AV1/HDR/Atmos prioritaire + bascule HLS transparente), synchronisation progression toutes les 10 s, saut d'intro (`MediaSegments`), tiroir audio/sous-titres/vitesse et HUD *Stats for Nerds*.

## Compiler et installer sur Android TV

```bash
# Tests unitaires et intégration (MockWebServer)
./gradlew testDebugUnitTest

# Générer l'APK Android TV Release optimisé R8 (recommandé pour Fire TV Stick / Android TV)
./gradlew assembleRelease

# Installer via ADB sur Shield / Google TV / Fire TV / Android TV
adb install -r app/build/outputs/apk/release/app-release.apk
```
