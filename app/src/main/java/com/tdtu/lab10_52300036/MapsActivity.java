package com.tdtu.lab10_52300036;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.MapView;
import com.google.android.gms.maps.MapsInitializer;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.tasks.CancellationTokenSource;
import com.google.android.material.appbar.MaterialToolbar;

import org.json.JSONObject;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MapsActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static final String MAPVIEW_BUNDLE_KEY = "MapViewBundleKey";

    private MapView mapView;
    private GoogleMap googleMap;
    private Marker currentMarker;

    private WebView osmFallbackWebView;
    private boolean useOsmFallback = false;
    private boolean osmPageLoaded = false;

    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback locationCallback;
    private LocationRequest locationRequest;
    private CancellationTokenSource currentLocationCts;

    private LocationManager locationManager;
    private LocationListener nativeGpsListener;
    private boolean hasReceivedLiveFix = false;

    private LinearLayout locationBanner;
    private TextView tvPlaceName;
    private TextView tvCoordinates;

    private double lastLat = 10.732668;
    private double lastLng = 106.699764;
    private String lastPlaceName = "Đang xác định vị trí GPS...";

    private final ExecutorService geocodeExecutor = Executors.newSingleThreadExecutor();
    private boolean isFirstCameraMove = true;

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                Boolean fineGranted = result.getOrDefault(Manifest.permission.ACCESS_FINE_LOCATION, false);
                Boolean coarseGranted = result.getOrDefault(Manifest.permission.ACCESS_COARSE_LOCATION, false);
                if (Boolean.TRUE.equals(fineGranted) || Boolean.TRUE.equals(coarseGranted)) {
                    if (!Boolean.TRUE.equals(fineGranted)) {
                        Toast.makeText(this, "Bạn đang cấp vị trí gần đúng. Hãy bật Vị trí chính xác (Precise) để định vị đúng.", Toast.LENGTH_LONG).show();
                    }
                    enableMyLocationAndStartUpdates();
                } else {
                    Toast.makeText(this, "Cần cấp quyền GPS để hiển thị vị trí hiện tại.", Toast.LENGTH_LONG).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MapsInitializer.initialize(getApplicationContext(), MapsInitializer.Renderer.LATEST, null);
        setContentView(R.layout.activity_maps);

        MaterialToolbar toolbar = findViewById(R.id.toolbarMaps);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        locationBanner = findViewById(R.id.locationBanner);
        tvPlaceName = findViewById(R.id.tvPlaceName);
        tvCoordinates = findViewById(R.id.tvCoordinates);
        osmFallbackWebView = findViewById(R.id.osmFallbackWebView);
        mapView = findViewById(R.id.mapView);

        String mapsKey = getString(R.string.google_maps_key).trim();
        useOsmFallback = mapsKey.isEmpty() || mapsKey.equals("YOUR_GOOGLE_MAPS_API_KEY");

        Bundle mapViewBundle = null;
        if (savedInstanceState != null) {
            mapViewBundle = savedInstanceState.getBundle(MAPVIEW_BUNDLE_KEY);
        }
        mapView.onCreate(mapViewBundle);

        if (useOsmFallback) {
            mapView.setVisibility(View.GONE);
            osmFallbackWebView.setVisibility(View.VISIBLE);
            setupOsmFallbackMap();
        } else {
            osmFallbackWebView.setVisibility(View.GONE);
            mapView.setVisibility(View.VISIBLE);
            mapView.getMapAsync(this);
        }

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);

        locationRequest = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000L)
                .setMinUpdateIntervalMillis(1000L)
                .setMinUpdateDistanceMeters(0f)
                .build();

        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(@NonNull LocationResult locationResult) {
                Location location = locationResult.getLastLocation();
                if (location != null) {
                    hasReceivedLiveFix = true;
                    updateLocationOnMap(location);
                }
            }
        };

        // Lắng nghe thêm GPS_PROVIDER gốc để nhận ngay tọa độ từ adb emu geo fix trên Android Emulator
        nativeGpsListener = new LocationListener() {
            @Override
            public void onLocationChanged(@NonNull Location location) {
                hasReceivedLiveFix = true;
                updateLocationOnMap(location);
            }

            @Override
            public void onProviderEnabled(@NonNull String provider) {}

            @Override
            public void onProviderDisabled(@NonNull String provider) {}
        };

        if (useOsmFallback) {
            checkLocationPermissionAndStart();
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupOsmFallbackMap() {
        WebSettings settings = osmFallbackWebView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setUserAgentString("Lab10-52300036-Android/1.0");

        osmFallbackWebView.addJavascriptInterface(new Object() {
            @JavascriptInterface
            public void refreshGps() {
                runOnUiThread(() -> requestFreshLocation());
            }
        }, "AndroidGps");

        osmFallbackWebView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                osmPageLoaded = true;
                pushLocationToOsmWebView(lastLat, lastLng, lastPlaceName);
            }
        });

        String html = "<!DOCTYPE html><html><head>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no'/>"
                + "<style>"
                + "html,body,#map{margin:0;padding:0;width:100%;height:100%;overflow:hidden;background:#e5e7eb;font-family:sans-serif;touch-action:none;}"
                + "#tiles{position:absolute;inset:0;}"
                + ".tile{position:absolute;width:256px;height:256px;user-select:none;-webkit-user-drag:none;}"
                + "#pinWrap{position:absolute;transform:translate(-50%,-100%);z-index:10;pointer-events:none;text-align:center;}"
                + "#info{background:#fff;color:#111;padding:6px 10px;border-radius:6px;font-size:12px;font-weight:600;line-height:1.35;"
                + "box-shadow:0 2px 8px rgba(0,0,0,.24);border:1px solid #d1d5db;max-width:260px;min-width:140px;margin:0 auto 5px auto;"
                + "word-wrap:break-word;white-space:normal;}"
                + "#myLocBtn{position:absolute;right:12px;top:12px;z-index:20;width:42px;height:42px;background:#fff;border:1px solid #cbd5e1;"
                + "border-radius:4px;display:flex;align-items:center;justify-content:center;box-shadow:0 2px 6px rgba(0,0,0,.18);}"
                + "#controls{position:absolute;right:12px;bottom:34px;z-index:20;display:flex;flex-direction:column;gap:4px;}"
                + ".btn{width:42px;height:42px;background:#fff;border:1px solid #cbd5e1;border-radius:4px;font-size:20px;font-weight:700;color:#475569;box-shadow:0 2px 6px rgba(0,0,0,.18);}"
                + "#attr{position:absolute;left:12px;bottom:8px;z-index:20;font-size:10px;color:#475569;background:rgba(255,255,255,.85);padding:2px 6px;border-radius:3px;}"
                + "</style></head><body>"
                + "<div id='map'><div id='tiles'></div>"
                + "<div id='pinWrap'><div id='info'>Đang xác định vị trí...</div>"
                + "<svg width='28' height='38' viewBox='0 0 24 32'><path d='M12 0C5.37 0 0 5.37 0 12c0 8.5 12 20 12 20s12-11.5 12-20c0-6.63-5.37-12-12-12z' fill='#EA4335'/><circle cx='12' cy='11.5' r='4.2' fill='#7F1D1D'/></svg>"
                + "</div>"
                + "<button id='myLocBtn' onclick='recenter()' aria-label='My Location'>"
                + "<svg width='20' height='20' viewBox='0 0 24 24' fill='#475569'><path d='M12 8c-2.21 0-4 1.79-4 4s1.79 4 4 4 4-1.79 4-4-1.79-4-4-4zm8.94 3A8.994 8.994 0 0 0 13 3.06V1h-2v2.06A8.994 8.994 0 0 0 3.06 11H1v2h2.06A8.994 8.994 0 0 0 11 20.94V23h2v-2.06A8.994 8.994 0 0 0 20.94 13H23v-2h-2.06zM12 19c-3.87 0-7-3.13-7-7s3.13-7 7-7 7 3.13 7 7-3.13 7-7 7z'/></svg>"
                + "</button>"
                + "<div id='controls'><button class='btn' onclick='changeZoom(1)'>+</button><button class='btn' onclick='changeZoom(-1)'>-</button></div>"
                + "<div id='attr'>© OpenStreetMap</div></div>"
                + "<script>"
                + "var markerLat=" + lastLat + ",markerLng=" + lastLng + ";"
                + "var viewLat=" + lastLat + ",viewLng=" + lastLng + ",zoom=16;"
                + "function lng2tile(lon,z){return (lon+180)/360*Math.pow(2,z);}"
                + "function lat2tile(lat,z){var r=lat*Math.PI/180;return (1-Math.log(Math.tan(r)+1/Math.cos(r))/Math.PI)/2*Math.pow(2,z);}"
                + "function tile2lng(x,z){return x/Math.pow(2,z)*360-180;}"
                + "function tile2lat(y,z){var n=Math.PI-2*Math.PI*y/Math.pow(2,z);return 180/Math.PI*Math.atan(0.5*(Math.exp(n)-Math.exp(-n)));}"
                + "function render(){var el=document.getElementById('tiles');var w=window.innerWidth,h=window.innerHeight;"
                + "var cx=lng2tile(viewLng,zoom),cy=lat2tile(viewLat,zoom);"
                + "var tx0=Math.floor(cx),ty0=Math.floor(cy);"
                + "var offX=w/2-(cx-tx0)*256,offY=h/2-(cy-ty0)*256;"
                + "var html='';var maxT=Math.pow(2,zoom);"
                + "for(var dx=-2;dx<=2;dx++){for(var dy=-3;dy<=3;dy++){"
                + "var tx=((tx0+dx)%maxT+maxT)%maxT,ty=ty0+dy;"
                + "if(ty<0||ty>=maxT)continue;"
                + "var left=Math.round(offX+dx*256),top=Math.round(offY+dy*256);"
                + "html+=\"<img class='tile' style='left:\"+left+\"px;top:\"+top+\"px' src='https://tile.openstreetmap.org/\"+zoom+\"/\"+tx+\"/\"+ty+\".png'/>\";"
                + "}}el.innerHTML=html;"
                + "var mx=lng2tile(markerLng,zoom),my=lat2tile(markerLat,zoom);"
                + "var pin=document.getElementById('pinWrap');"
                + "pin.style.left=Math.round(w/2+(mx-cx)*256)+'px';"
                + "pin.style.top=Math.round(h/2+(my-cy)*256)+'px';}"
                + "function changeZoom(d){zoom=Math.max(3,Math.min(18,zoom+d));render();}"
                + "function recenter(){viewLat=markerLat;viewLng=markerLng;render();if(window.AndroidGps){window.AndroidGps.refreshGps();}}"
                + "window.updatePos=function(lat,lng,title){markerLat=lat;markerLng=lng;viewLat=lat;viewLng=lng;"
                + "if(title){document.getElementById('info').textContent=title;}render();};"
                + "var dragging=false,lastX=0,lastY=0;"
                + "var mapEl=document.getElementById('map');"
                + "mapEl.addEventListener('pointerdown',function(e){if(e.target.closest('button'))return;dragging=true;lastX=e.clientX;lastY=e.clientY;});"
                + "mapEl.addEventListener('pointermove',function(e){if(!dragging)return;var dx=e.clientX-lastX,dy=e.clientY-lastY;lastX=e.clientX;lastY=e.clientY;"
                + "var cx=lng2tile(viewLng,zoom)-dx/256,cy=lat2tile(viewLat,zoom)-dy/256;"
                + "viewLng=tile2lng(cx,zoom);viewLat=tile2lat(cy,zoom);render();});"
                + "window.addEventListener('pointerup',function(){dragging=false;});"
                + "window.addEventListener('resize',render);render();"
                + "</script></body></html>";

        osmFallbackWebView.loadDataWithBaseURL("https://tile.openstreetmap.org/", html, "text/html", "UTF-8", null);
    }

    private void pushLocationToOsmWebView(double lat, double lng, String title) {
        if (!useOsmFallback || !osmPageLoaded || osmFallbackWebView == null) return;
        String safeTitle = JSONObject.quote(title == null ? "" : title);
        String js = String.format(Locale.US, "if(window.updatePos){window.updatePos(%.6f,%.6f,%s);}", lat, lng, safeTitle);
        osmFallbackWebView.evaluateJavascript(js, null);
    }

    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        this.googleMap = map;
        googleMap.getUiSettings().setZoomControlsEnabled(true);
        googleMap.getUiSettings().setCompassEnabled(true);
        googleMap.getUiSettings().setMyLocationButtonEnabled(true);

        checkLocationPermissionAndStart();
    }

    private void checkLocationPermissionAndStart() {
        boolean hasFine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        boolean hasCoarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;

        if (hasFine || hasCoarse) {
            enableMyLocationAndStartUpdates();
        } else {
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    @SuppressLint("MissingPermission")
    private void requestFreshLocation() {
        boolean hasFine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        boolean hasCoarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        if (!hasFine && !hasCoarse) return;

        if (locationManager != null) {
            Location gpsLast = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            if (gpsLast != null) {
                updateLocationOnMap(gpsLast);
            }
        }

        if (currentLocationCts != null) {
            currentLocationCts.cancel();
        }
        currentLocationCts = new CancellationTokenSource();
        int priority = hasFine ? Priority.PRIORITY_HIGH_ACCURACY : Priority.PRIORITY_BALANCED_POWER_ACCURACY;
        fusedLocationClient.getCurrentLocation(priority, currentLocationCts.getToken())
                .addOnSuccessListener(this, location -> {
                    if (location != null) {
                        updateLocationOnMap(location);
                    }
                });
    }

    @SuppressLint("MissingPermission")
    private void enableMyLocationAndStartUpdates() {
        if (!useOsmFallback && googleMap != null) {
            googleMap.setMyLocationEnabled(true);
        }

        if (locationManager != null) {
            try {
                if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    Location gpsLast = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
                    if (gpsLast != null) {
                        hasReceivedLiveFix = true;
                        updateLocationOnMap(gpsLast);
                    }
                    locationManager.requestLocationUpdates(
                            LocationManager.GPS_PROVIDER,
                            1000L,
                            0f,
                            nativeGpsListener,
                            Looper.getMainLooper()
                    );
                }
            } catch (Exception ignored) {
            }
        }

        fusedLocationClient.getLastLocation().addOnSuccessListener(this, location -> {
            if (location != null && !hasReceivedLiveFix) {
                updateLocationOnMap(location);
            }
        });
        requestFreshLocation();

        fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
        );
    }

    private void updateLocationOnMap(Location location) {
        lastLat = location.getLatitude();
        lastLng = location.getLongitude();

        LatLng currentLatLng = new LatLng(lastLat, lastLng);
        String coordsText = String.format(
                Locale.US,
                "Lat: %.6f, Lng: %.6f (±%.0fm)",
                lastLat,
                lastLng,
                location.getAccuracy()
        );

        locationBanner.setVisibility(View.VISIBLE);
        tvCoordinates.setText(coordsText);

        if (useOsmFallback) {
            pushLocationToOsmWebView(lastLat, lastLng, lastPlaceName);
        } else if (googleMap != null) {
            if (currentMarker == null) {
                currentMarker = googleMap.addMarker(new MarkerOptions()
                        .position(currentLatLng)
                        .title(lastPlaceName));
            } else {
                currentMarker.setPosition(currentLatLng);
            }

            if (isFirstCameraMove) {
                googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(currentLatLng, 16f));
                isFirstCameraMove = false;
            } else {
                googleMap.animateCamera(CameraUpdateFactory.newLatLng(currentLatLng));
            }
        }

        resolvePlaceName(lastLat, lastLng);
    }

    private void resolvePlaceName(double lat, double lng) {
        Geocoder geocoder = new Geocoder(this, Locale.getDefault());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            geocoder.getFromLocation(lat, lng, 1, addresses -> {
                String placeName = formatAddress(addresses, lat, lng);
                runOnUiThread(() -> applyResolvedPlaceName(placeName));
            });
        } else {
            geocodeExecutor.execute(() -> {
                String placeName;
                try {
                    List<Address> addresses = geocoder.getFromLocation(lat, lng, 1);
                    placeName = formatAddress(addresses, lat, lng);
                } catch (IOException e) {
                    placeName = String.format(Locale.US, "Vị trí hiện tại (%.5f, %.5f)", lat, lng);
                }
                String finalName = placeName;
                runOnUiThread(() -> applyResolvedPlaceName(finalName));
            });
        }
    }

    private String formatAddress(List<Address> addresses, double lat, double lng) {
        if (addresses != null && !addresses.isEmpty()) {
            Address addr = addresses.get(0);
            String fullLine = addr.getAddressLine(0);
            if (fullLine != null && !fullLine.trim().isEmpty()) {
                return fullLine;
            }
            String feature = addr.getFeatureName();
            String thoroughfare = addr.getThoroughfare();
            String subAdmin = addr.getSubAdminArea();
            StringBuilder sb = new StringBuilder();
            if (feature != null) sb.append(feature);
            if (thoroughfare != null && !thoroughfare.equals(feature)) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(thoroughfare);
            }
            if (subAdmin != null) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(subAdmin);
            }
            if (sb.length() > 0) return sb.toString();
        }
        return String.format(Locale.US, "Vị trí hiện tại (%.5f, %.5f)", lat, lng);
    }

    private void applyResolvedPlaceName(String placeName) {
        lastPlaceName = placeName;
        tvPlaceName.setText(placeName);
        if (useOsmFallback) {
            pushLocationToOsmWebView(lastLat, lastLng, placeName);
        } else if (currentMarker != null) {
            currentMarker.setTitle(placeName);
            currentMarker.showInfoWindow();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        mapView.onResume();
        if ((useOsmFallback || googleMap != null)
                && ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            enableMyLocationAndStartUpdates();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        mapView.onStart();
    }

    @Override
    protected void onStop() {
        super.onStop();
        mapView.onStop();
    }

    @Override
    protected void onPause() {
        super.onPause();
        mapView.onPause();
        if (fusedLocationClient != null && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }
        if (locationManager != null && nativeGpsListener != null) {
            locationManager.removeUpdates(nativeGpsListener);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (currentLocationCts != null) {
            currentLocationCts.cancel();
        }
        mapView.onDestroy();
        if (osmFallbackWebView != null) {
            osmFallbackWebView.destroy();
        }
        geocodeExecutor.shutdownNow();
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        mapView.onLowMemory();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        Bundle mapViewBundle = outState.getBundle(MAPVIEW_BUNDLE_KEY);
        if (mapViewBundle == null) {
            mapViewBundle = new Bundle();
            outState.putBundle(MAPVIEW_BUNDLE_KEY, mapViewBundle);
        }
        mapView.onSaveInstanceState(mapViewBundle);
    }
}
