package com.example.lab11gpsmaps;

import android.Manifest;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;

public class MapsActivity extends AppCompatActivity implements OnMapReadyCallback, LocationListener {

    // ─────────────────────────────────────────────
    //  Constantes
    // ─────────────────────────────────────────────
    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1001;
    private static final long MIN_TIME_MS   = 3000;   // 3 secondes
    private static final float MIN_DIST_M   = 5f;     // 5 mètres

    // ─────────────────────────────────────────────
    //  Champs
    // ─────────────────────────────────────────────
    private GoogleMap mMap;
    private LocationManager locationManager;

    /**
     * Marker unique qui se déplace (version "propre" – Partie 6).
     * Passer à null pour la version multi-markers (Partie 4).
     */
    private Marker currentMarker = null;

    // ─────────────────────────────────────────────
    //  Lifecycle
    // ─────────────────────────────────────────────
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_maps);

        // Initialiser le LocationManager
        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);

        // Charger le fragment de carte
        SupportMapFragment mapFragment = (SupportMapFragment)
                getSupportFragmentManager().findFragmentById(R.id.map);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        // Arrêter les mises à jour de localisation pour économiser la batterie
        locationManager.removeUpdates(this);
    }

    // ─────────────────────────────────────────────
    //  Partie 4 : onMapReady – logique principale
    // ─────────────────────────────────────────────
    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mMap = googleMap;

        // Type de carte : normal, satellite, terrain, hybride
        mMap.setMapType(GoogleMap.MAP_TYPE_NORMAL);

        // Activer les contrôles de zoom
        mMap.getUiSettings().setZoomControlsEnabled(true);

        // Vérifier la permission de localisation
        if (ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {

            // Permission accordée → démarrer les mises à jour
            startLocationUpdates();

        } else {
            // Demander la permission (runtime – Android 6+)
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    },
                    LOCATION_PERMISSION_REQUEST_CODE
            );
        }
    }

    // ─────────────────────────────────────────────
    //  Démarrage des mises à jour GPS/Network
    // ─────────────────────────────────────────────
    private void startLocationUpdates() {

        // Vérification de sécurité (lint)
        if (ActivityCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        boolean gpsEnabled     = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
        boolean networkEnabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER);

        if (!gpsEnabled && !networkEnabled) {
            // Aucun fournisseur disponible → proposer d'activer le GPS
            showGPSDisabledDialog();
            return;
        }

        // Abonnement au fournisseur Network (rapide, moins précis)
        if (networkEnabled) {
            locationManager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    MIN_TIME_MS,
                    MIN_DIST_M,
                    this
            );
        }

        // Abonnement au fournisseur GPS (précis, plus lent)
        if (gpsEnabled) {
            locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    MIN_TIME_MS,
                    MIN_DIST_M,
                    this
            );
        }

        // Afficher immédiatement la dernière position connue
        Location lastKnown = null;
        if (gpsEnabled) {
            lastKnown = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
        }
        if (lastKnown == null && networkEnabled) {
            lastKnown = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
        }
        if (lastKnown != null) {
            updateMap(lastKnown);
        }
    }

    // ─────────────────────────────────────────────
    //  Partie 6 : Marker unique qui bouge
    // ─────────────────────────────────────────────
    private void updateMap(Location location) {
        LatLng pos = new LatLng(location.getLatitude(), location.getLongitude());
        String provider = location.getProvider();

        if (currentMarker == null) {
            // Créer le marker la première fois
            currentMarker = mMap.addMarker(new MarkerOptions()
                    .position(pos)
                    .title("Ma position")
                    .snippet("Fournisseur : " + provider)
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE))
            );
            // Zoomer sur la position (niveau 15 = vue quartier)
            mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(pos, 15f));
        } else {
            // Déplacer le marker existant
            currentMarker.setPosition(pos);
            currentMarker.setSnippet("Fournisseur : " + provider);
            mMap.animateCamera(CameraUpdateFactory.newLatLng(pos));
        }
    }

    // ─────────────────────────────────────────────
    //  LocationListener : callbacks
    // ─────────────────────────────────────────────
    @Override
    public void onLocationChanged(@NonNull Location location) {
        updateMap(location);
    }

    @Override
    public void onProviderEnabled(@NonNull String provider) {
        Toast.makeText(this, "Fournisseur activé : " + provider, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onProviderDisabled(@NonNull String provider) {
        Toast.makeText(this, "Fournisseur désactivé : " + provider, Toast.LENGTH_SHORT).show();
        if (provider.equals(LocationManager.GPS_PROVIDER)) {
            showGPSDisabledDialog();
        }
    }

    // ─────────────────────────────────────────────
    //  Boîte de dialogue : GPS désactivé
    // ─────────────────────────────────────────────
    private void showGPSDisabledDialog() {
        new AlertDialog.Builder(this)
                .setTitle("GPS désactivé")
                .setMessage("Le GPS est nécessaire pour afficher votre position. Voulez-vous l'activer ?")
                .setPositiveButton("Activer", (dialog, which) -> {
                    startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
                })
                .setNegativeButton("Annuler", (dialog, which) -> {
                    dialog.dismiss();
                    Toast.makeText(this,
                            "Localisation non disponible.", Toast.LENGTH_LONG).show();
                })
                .setCancelable(false)
                .show();
    }

    // ─────────────────────────────────────────────
    //  Partie 5 : Résultat de requestPermissions
    // ─────────────────────────────────────────────
    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                // Permission accordée → démarrer les mises à jour
                startLocationUpdates();
            } else {
                // Permission refusée
                Toast.makeText(this,
                        "Permission de localisation refusée. Certaines fonctionnalités sont désactivées.",
                        Toast.LENGTH_LONG).show();
            }
        }
    }
}
