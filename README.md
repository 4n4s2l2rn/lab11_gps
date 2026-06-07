# 🗺️ Lab 11 — GPS et Google Maps
**Cours : Programmation Mobile — Android avec Java**

---

## 📋 Table des matières
1. [Aperçu du projet](#aperçu-du-projet)
2. [Structure du projet](#structure-du-projet)
3. [Prérequis](#prérequis)
4. [Configuration de la clé API](#configuration-de-la-clé-api)
5. [Partie 1 — Création du projet](#partie-1--création-du-projet-google-maps-activity)
6. [Partie 2 — Clé Google Maps API](#partie-2--clé-google-maps-api)
7. [Partie 3 — Permissions](#partie-3--permissions-manifest--logique-runtime)
8. [Partie 4 — onMapReady()](#partie-4--implémentation-complète-de-onmapready)
9. [Partie 5 — Gestion de requestPermissions](#partie-5--gestion-de-la-réponse-requestpermissions)
10. [Partie 6 — Version propre (marker unique)](#partie-6--version-propre--1-seul-marker-qui-bouge)
11. [Problèmes fréquents](#problèmes-fréquents-et-solutions)
12. [Résultat attendu](#résultat-attendu)

---

## Aperçu du projet

Cette application Android illustre l'intégration complète du **GPS** et de **Google Maps** :

| Fonctionnalité | Implémentée |
|---|---|
| Afficher une Google Map | ✅ |
| Demander la permission de localisation (runtime) | ✅ |
| Écouter les changements GPS + Network | ✅ |
| Ajouter / déplacer un marker à chaque position | ✅ |
| Dialogue si GPS désactivé | ✅ |
| Zoom automatique sur la position | ✅ |

---

## Structure du projet

```
Lab11_GPS_Maps/
├── app/
│   ├── build.gradle                          ← dépendances (Maps SDK, Location)
│   └── src/main/
│       ├── AndroidManifest.xml               ← permissions + clé API meta-data
│       ├── java/com/example/lab11gpsmaps/
│       │   └── MapsActivity.java             ← logique principale (GPS + carte)
│       └── res/
│           ├── layout/
│           │   └── activity_maps.xml         ← SupportMapFragment plein écran
│           └── values/
│               ├── google_maps_api.xml       ← ⚠️ clé API (ne pas committer)
│               ├── strings.xml
│               ├── colors.xml
│               └── themes.xml
├── build.gradle                              ← projet niveau
├── settings.gradle
├── gradle.properties
├── .gitignore                                ← exclut google_maps_api.xml
└── README.md
```

---

## Prérequis

- **Android Studio** Hedgehog ou plus récent
- **JDK 8** (compileSdk 34, minSdk 24)
- **Compte Google** avec accès à Google Cloud Console
- **Appareil physique** (recommandé) ou **émulateur avec Play Services**

---

## Configuration de la clé API

> ⚠️ **Sans clé valide, la carte reste vide (écran gris).**

### Étapes détaillées

1. Aller sur [https://console.cloud.google.com](https://console.cloud.google.com)
2. Créer un nouveau projet ou en sélectionner un existant
3. Dans le menu **APIs & Services** → **Library** → chercher **"Maps SDK for Android"** → **Enable**
4. Aller dans **Credentials** → **Create Credentials** → **API Key**
5. Copier la clé générée
6. Ouvrir `app/src/main/res/values/google_maps_api.xml`
7. Remplacer `YOUR_API_KEY_HERE` par votre clé :

```xml
<string name="google_maps_key" templateMergeStrategy="preserve" translatable="false">
    AIzaSy... (votre clé ici)
</string>
```

### Restriction de la clé (recommandé)

Dans Google Cloud Console → Credentials → votre clé :
- **Application restrictions** : Android apps
- **Add an item** :
  - Package name : `com.example.lab11gpsmaps`
  - SHA-1 : obtenu avec `keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android`

---

## Partie 1 — Création du projet "Google Maps Activity"

Dans Android Studio :

```
File → New → New Project → Google Maps Activity
```

| Champ | Valeur |
|---|---|
| Name | Lab11 GPS Maps |
| Package name | com.example.lab11gpsmaps |
| Save location | (dossier de votre choix) |
| Language | **Java** |
| Minimum SDK | API 24 (Android 7.0) |

> Android Studio génère automatiquement `MapsActivity.java`, `activity_maps.xml` et `google_maps_api.xml`.

---

## Partie 2 — Clé Google Maps API

Le fichier `res/values/google_maps_api.xml` contient la clé référencée dans le `AndroidManifest.xml` via :

```xml
<meta-data
    android:name="com.google.android.geo.API_KEY"
    android:value="@string/google_maps_key" />
```

---

## Partie 3 — Permissions (Manifest + logique runtime)

### Dans AndroidManifest.xml

```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />
<uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
```

### Logique runtime (Android 6+)

```java
if (ContextCompat.checkSelfPermission(this,
        Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
    startLocationUpdates();   // ✅ Permission déjà accordée
} else {
    ActivityCompat.requestPermissions(
            this,
            new String[]{
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            },
            LOCATION_PERMISSION_REQUEST_CODE   // = 1001
    );
}
```

---

## Partie 4 — Implémentation complète de onMapReady()

```java
@Override
public void onMapReady(@NonNull GoogleMap googleMap) {
    mMap = googleMap;
    mMap.setMapType(GoogleMap.MAP_TYPE_NORMAL);
    mMap.getUiSettings().setZoomControlsEnabled(true);

    // Vérifier la permission → démarrer ou demander
    if (ContextCompat.checkSelfPermission(this,
            Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
        startLocationUpdates();
    } else {
        ActivityCompat.requestPermissions( /* ... */ );
    }
}
```

### Méthode `startLocationUpdates()`

```java
private void startLocationUpdates() {
    boolean gpsEnabled     = locationManager.isProviderEnabled(GPS_PROVIDER);
    boolean networkEnabled = locationManager.isProviderEnabled(NETWORK_PROVIDER);

    if (!gpsEnabled && !networkEnabled) {
        showGPSDisabledDialog();  // aucun fournisseur → dialogue
        return;
    }

    if (networkEnabled) {
        locationManager.requestLocationUpdates(NETWORK_PROVIDER, 3000, 5f, this);
    }
    if (gpsEnabled) {
        locationManager.requestLocationUpdates(GPS_PROVIDER, 3000, 5f, this);
    }
    // Afficher la dernière position connue immédiatement
    Location last = locationManager.getLastKnownLocation(GPS_PROVIDER);
    if (last != null) updateMap(last);
}
```

### Dialogue GPS désactivé

```java
private void showGPSDisabledDialog() {
    new AlertDialog.Builder(this)
        .setTitle("GPS désactivé")
        .setMessage("Voulez-vous activer le GPS ?")
        .setPositiveButton("Activer", (d, w) ->
            startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)))
        .setNegativeButton("Annuler", (d, w) -> d.dismiss())
        .setCancelable(false)
        .show();
}
```

---

## Partie 5 — Gestion de la réponse requestPermissions

```java
@Override
public void onRequestPermissionsResult(int requestCode,
                                       @NonNull String[] permissions,
                                       @NonNull int[] grantResults) {
    super.onRequestPermissionsResult(requestCode, permissions, grantResults);

    if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
        if (grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startLocationUpdates();   // ✅ Accordée
        } else {
            Toast.makeText(this,
                "Permission refusée. Localisation désactivée.",
                Toast.LENGTH_LONG).show();
        }
    }
}
```

---

## Partie 6 — Version "propre" (1 seul marker qui bouge)

Au lieu de créer un nouveau marker à chaque position reçue, on **déplace le marker existant** :

```java
private Marker currentMarker = null;  // champ de classe

private void updateMap(Location location) {
    LatLng pos = new LatLng(location.getLatitude(), location.getLongitude());

    if (currentMarker == null) {
        // Première position → créer le marker
        currentMarker = mMap.addMarker(new MarkerOptions()
            .position(pos)
            .title("Ma position")
            .snippet("Fournisseur : " + location.getProvider())
            .icon(BitmapDescriptorFactory.defaultMarker(
                    BitmapDescriptorFactory.HUE_AZURE))
        );
        mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(pos, 15f));
    } else {
        // Déplacer le marker (pas de nouveau marker créé)
        currentMarker.setPosition(pos);
        currentMarker.setSnippet("Fournisseur : " + location.getProvider());
        mMap.animateCamera(CameraUpdateFactory.newLatLng(pos));
    }
}
```

| | Version multi-markers | Version propre (Partie 6) |
|---|---|---|
| Markers sur la carte | Nouveau à chaque update | 1 seul, qui bouge |
| Mémoire | Peut saturer | Optimisée |
| Code | `mMap.addMarker(...)` à chaque fois | Champ `currentMarker` réutilisé |

---

## Problèmes fréquents et solutions

### 🔴 La carte reste grise / "For development purposes only"

**Cause** : Clé API absente, invalide ou Maps SDK non activé.

**Solution** :
1. Vérifier `google_maps_api.xml` → clé bien renseignée
2. Google Cloud Console → vérifier que **Maps SDK for Android** est activé
3. Vérifier que la clé n'a pas de restriction bloquante (SHA-1 incorrect)

---

### 🔴 `SecurityException` / crash au démarrage

**Cause** : Vérification de permission manquante avant `requestLocationUpdates`.

**Solution** : Toujours entourer les appels de localisation d'un `if (checkSelfPermission(...) == PERMISSION_GRANTED)`.

---

### 🔴 La position ne se met pas à jour

**Cause** : `locationManager.removeUpdates(this)` appelé trop tôt, ou émulateur sans position simulée.

**Solution** :
- Sur émulateur : **Extended Controls (⋯)** → **Location** → définir lat/lng → **Send**
- Vérifier que `onPause` ne supprime pas les updates trop tôt pour votre cas d'usage

---

### 🔴 `onMapReady` jamais appelé

**Cause** : Fragment mal configuré ou `getMapAsync` appelé sur un fragment null.

**Solution** :
```java
SupportMapFragment mapFragment = (SupportMapFragment)
        getSupportFragmentManager().findFragmentById(R.id.map);
if (mapFragment != null) {           // ← vérification null
    mapFragment.getMapAsync(this);
}
```

---

### 🔴 Fuite mémoire (Memory Leak)

**Cause** : `requestLocationUpdates` sans `removeUpdates` correspondant.

**Solution** : Toujours appeler `locationManager.removeUpdates(this)` dans `onPause()`.

---

### 🔴 "API key not valid" dans Logcat

**Cause** : Le SHA-1 de debug ne correspond pas à la restriction définie dans Google Cloud.

**Solution** : Utiliser **le bon SHA-1** :
```bash
keytool -list -v \
  -keystore ~/.android/debug.keystore \
  -alias androiddebugkey \
  -storepass android -keypass android
```
Et l'ajouter dans **Cloud Console → Credentials → votre clé → Android apps**.

---

## Résultat attendu

```
┌────────────────────────────────────────┐
│  Lab11 GPS Maps                        │
│                                        │
│  ┌──────────────────────────────────┐  │
│  │                                  │  │
│  │         [Google Map]             │  │
│  │                                  │  │
│  │          📍 Ma position          │  │
│  │      Fournisseur : gps           │  │
│  │                                  │  │
│  │                              [+] │  │
│  │                              [-] │  │
│  └──────────────────────────────────┘  │
└────────────────────────────────────────┘
```

- **Au lancement** : dialogue de permission (si première fois)
- **Permission accordée** : carte centrée sur la position actuelle, marker bleu
- **GPS désactivé** : `AlertDialog` → bouton "Activer" → ouvre les paramètres système
- **Déplacement** : le marker se déplace en temps réel sans en créer de nouveau

---

## Auteur

> Laboratoire réalisé dans le cadre du cours **Programmation Mobile — Android avec Java**
