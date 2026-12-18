package com.bandingjalan.app.ui;

import android.annotation.SuppressLint;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.bandingjalan.app.R;
import com.bandingjalan.app.data.repository.LatLngPoint;
import com.google.android.material.button.MaterialButton;

import org.maplibre.android.MapLibre;
import org.maplibre.android.camera.CameraPosition;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.geometry.LatLngBounds;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapLibreMapOptions;
import org.maplibre.android.maps.MapView;
import org.maplibre.android.maps.Style;
import org.maplibre.android.style.expressions.Expression;
import org.maplibre.android.style.layers.CircleLayer;
import org.maplibre.android.style.layers.LineLayer;
import org.maplibre.android.style.layers.Property;
import org.maplibre.android.style.layers.PropertyFactory;
import org.maplibre.android.style.layers.SymbolLayer;
import org.maplibre.android.style.sources.GeoJsonSource;
import org.maplibre.geojson.Feature;
import org.maplibre.geojson.FeatureCollection;
import org.maplibre.geojson.LineString;
import org.maplibre.geojson.Point;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * MapLibre Native Android helper:
 * - Lazy MapLibre.getInstance(appContext) to avoid cold-start ANRs
 * - textureMode(true) so MapView clips cleanly inside ScrollViews & rounded cards
 * - OpenFreeMap Liberty vector tiles (free, zero API key)
 * - Noto Sans Bold font on SymbolLayer (hosted by OpenFreeMap; avoids 404 glyph errors)
 * - Full-screen map viewer, interactive drop-pin picker, and 1-tap Google Maps intents
 */
public final class MapHelper {

    public static final String MAP_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty";
    private static final String SOURCE_ROUTE = "bj-route-source";
    private static final String LAYER_ROUTE = "bj-route-layer";
    private static final String SOURCE_PINS = "bj-pins-source";
    private static final String LAYER_PINS_CIRCLE = "bj-pins-circle";
    private static final String LAYER_PINS_LABEL = "bj-pins-label";

    private static volatile boolean initialized = false;

    private MapHelper() {}

    public enum PinKind {
        HOME,
        DESTINATION,
        PLACE,
        WINNER
    }

    public static final class MapPin {
        @NonNull public final String id;
        @NonNull public final String label;
        public final double lat;
        public final double lng;
        @NonNull public final PinKind kind;

        public MapPin(@NonNull String id, @NonNull String label, double lat, double lng, @NonNull PinKind kind) {
            this.id = id;
            this.label = label;
            this.lat = lat;
            this.lng = lng;
            this.kind = kind;
        }
    }

    public interface OnPinSelectedListener {
        void onPinSelected(@NonNull MapPin pin);
    }

    public interface OnLocationPickedListener {
        void onPicked(double lat, double lng);
    }

    public static void ensureInitialized(@NonNull Context context) {
        if (!initialized) {
            synchronized (MapHelper.class) {
                if (!initialized) {
                    MapLibre.getInstance(context.getApplicationContext());
                    initialized = true;
                }
            }
        }
    }

    /** Creates a TextureView-backed MapView that intercepts parent scroll while touched. */
    @NonNull
    @SuppressLint("ClickableViewAccessibility")
    public static MapView createTextureMapView(@NonNull Context context) {
        ensureInitialized(context);
        MapLibreMapOptions options = MapLibreMapOptions.createFromAttributes(context)
                .textureMode(true);
        MapView mapView = new MapView(context, options);
        mapView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        mapView.setOnTouchListener((v, event) -> {
            if (v.getParent() != null) {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    v.getParent().requestDisallowInterceptTouchEvent(false);
                }
            }
            return false;
        });
        return mapView;
    }

    /** Renders pins + optional OSRM driving route onto a MapLibreMap and fits camera bounds. */
    public static void renderMap(
            @NonNull MapLibreMap map,
            @NonNull List<MapPin> pins,
            @NonNull List<LatLngPoint> routePoints,
            @Nullable OnPinSelectedListener onPinSelected
    ) {
        map.getUiSettings().setAttributionEnabled(false);
        map.getUiSettings().setLogoEnabled(false);
        map.setStyle(new Style.Builder().fromUri(MAP_STYLE_URL), style -> {
            applyDataToStyle(style, pins, routePoints);
            fitCamera(map, pins, routePoints);
        });
        if (onPinSelected != null) {
            map.addOnMapClickListener(point -> {
                if (pins.isEmpty()) return false;
                MapPin closest = null;
                double bestDist = Double.MAX_VALUE;
                for (MapPin pin : pins) {
                    double dLat = pin.lat - point.getLatitude();
                    double dLng = pin.lng - point.getLongitude();
                    double d = dLat * dLat + dLng * dLng;
                    if (d < bestDist) {
                        bestDist = d;
                        closest = pin;
                    }
                }
                if (closest != null) {
                    onPinSelected.onPinSelected(closest);
                    return true;
                }
                return false;
            });
        }
    }

    /** Updates an already-styled map (fast update without reloading tiles). */
    public static void updateMapData(
            @NonNull MapLibreMap map,
            @NonNull List<MapPin> pins,
            @NonNull List<LatLngPoint> routePoints
    ) {
        Style style = map.getStyle();
        if (style != null && style.isFullyLoaded()) {
            applyDataToStyle(style, pins, routePoints);
            fitCamera(map, pins, routePoints);
        } else {
            renderMap(map, pins, routePoints, null);
        }
    }

    private static void applyDataToStyle(
            @NonNull Style style,
            @NonNull List<MapPin> pins,
            @NonNull List<LatLngPoint> routePoints
    ) {
        // Route polyline
        List<Feature> routeFeatures = new ArrayList<>();
        if (routePoints.size() >= 2) {
            List<Point> pts = new ArrayList<>(routePoints.size());
            for (LatLngPoint p : routePoints) {
                pts.add(Point.fromLngLat(p.lng, p.lat));
            }
            routeFeatures.add(Feature.fromGeometry(LineString.fromLngLats(pts)));
        }
        FeatureCollection routeFc = FeatureCollection.fromFeatures(routeFeatures);
        GeoJsonSource existingRoute = style.getSourceAs(SOURCE_ROUTE);
        if (existingRoute != null) {
            existingRoute.setGeoJson(routeFc);
        } else {
            style.addSource(new GeoJsonSource(SOURCE_ROUTE, routeFc));
            LineLayer lineLayer = new LineLayer(LAYER_ROUTE, SOURCE_ROUTE).withProperties(
                    PropertyFactory.lineColor("#B85630"),
                    PropertyFactory.lineWidth(4.5f),
                    PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                    PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                    PropertyFactory.lineOpacity(0.9f)
            );
            style.addLayer(lineLayer);
        }

        // Pins
        List<Feature> pinFeatures = new ArrayList<>(pins.size());
        for (MapPin pin : pins) {
            Feature f = Feature.fromGeometry(Point.fromLngLat(pin.lng, pin.lat));
            f.addStringProperty("label", pin.label);
            f.addStringProperty("color", colorForKind(pin.kind));
            pinFeatures.add(f);
        }
        FeatureCollection pinsFc = FeatureCollection.fromFeatures(pinFeatures);
        GeoJsonSource existingPins = style.getSourceAs(SOURCE_PINS);
        if (existingPins != null) {
            existingPins.setGeoJson(pinsFc);
        } else {
            style.addSource(new GeoJsonSource(SOURCE_PINS, pinsFc));
            CircleLayer circleLayer = new CircleLayer(LAYER_PINS_CIRCLE, SOURCE_PINS).withProperties(
                    PropertyFactory.circleRadius(8.5f),
                    PropertyFactory.circleColor(Expression.get("color")),
                    PropertyFactory.circleStrokeWidth(2.5f),
                    PropertyFactory.circleStrokeColor("#FFFDF9")
            );
            style.addLayer(circleLayer);

            SymbolLayer symbolLayer = new SymbolLayer(LAYER_PINS_LABEL, SOURCE_PINS).withProperties(
                    PropertyFactory.textField(Expression.get("label")),
                    PropertyFactory.textFont(new String[]{"Noto Sans Bold"}),
                    PropertyFactory.textSize(13f),
                    PropertyFactory.textOffset(new Float[]{0f, -1.5f}),
                    PropertyFactory.textColor("#231F1A"),
                    PropertyFactory.textHaloColor("#FFFDF9"),
                    PropertyFactory.textHaloWidth(2.4f),
                    PropertyFactory.textAnchor(Property.TEXT_ANCHOR_BOTTOM),
                    PropertyFactory.textAllowOverlap(true),
                    PropertyFactory.textIgnorePlacement(true)
            );
            style.addLayer(symbolLayer);
        }
    }

    private static void fitCamera(
            @NonNull MapLibreMap map,
            @NonNull List<MapPin> pins,
            @NonNull List<LatLngPoint> routePoints
    ) {
        List<LatLng> all = new ArrayList<>();
        for (MapPin p : pins) all.add(new LatLng(p.lat, p.lng));
        for (LatLngPoint r : routePoints) all.add(new LatLng(r.lat, r.lng));

        if (all.isEmpty()) {
            map.moveCamera(CameraUpdateFactory.newCameraPosition(
                    new CameraPosition.Builder().target(new LatLng(-6.9175, 107.6191)).zoom(6.5).build()
            ));
            return;
        }
        if (all.size() == 1) {
            map.moveCamera(CameraUpdateFactory.newCameraPosition(
                    new CameraPosition.Builder().target(all.get(0)).zoom(12.5).build()
            ));
            return;
        }
        LatLngBounds.Builder builder = new LatLngBounds.Builder();
        for (LatLng pt : all) builder.include(pt);
        try {
            LatLngBounds bounds = builder.build();
            if (bounds.getLatNorth() - bounds.getLatSouth() < 0.002
                    && bounds.getLonEast() - bounds.getLonWest() < 0.002) {
                map.moveCamera(CameraUpdateFactory.newCameraPosition(
                        new CameraPosition.Builder().target(all.get(0)).zoom(13.0).build()
                ));
            } else {
                map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, 96));
            }
        } catch (Exception e) {
            map.moveCamera(CameraUpdateFactory.newCameraPosition(
                    new CameraPosition.Builder().target(all.get(0)).zoom(11.0).build()
            ));
        }
    }

    @NonNull
    private static String colorForKind(@NonNull PinKind kind) {
        switch (kind) {
            case HOME: return "#5D663E";
            case WINNER: return "#964222";
            case PLACE: return "#C96F4A";
            case DESTINATION:
            default: return "#B85630";
        }
    }

    /** Full-screen interactive MapLibre viewer dialog with close button. */
    public static void showFullScreenMapDialog(
            @NonNull Context context,
            @NonNull String title,
            @NonNull List<MapPin> pins,
            @NonNull List<LatLngPoint> routePoints
    ) {
        Dialog dialog = new Dialog(context, R.style.ThemeOverlay_BandingJalan_FullScreenDialog);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(ContextCompat.getColor(context, R.color.e3_paper));

        // Top bar
        LinearLayout topBar = new LinearLayout(context);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        int pad = dp(context, 12);
        topBar.setPadding(pad, pad, pad, pad);
        topBar.setBackgroundColor(ContextCompat.getColor(context, R.color.e3_card_surface));

        ImageButton closeBtn = new ImageButton(context);
        closeBtn.setImageResource(R.drawable.ic_close);
        closeBtn.setColorFilter(ContextCompat.getColor(context, R.color.e3_ink));
        closeBtn.setBackgroundColor(Color.TRANSPARENT);
        closeBtn.setContentDescription("Tutup peta");
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        topBar.addView(closeBtn, new LinearLayout.LayoutParams(dp(context, 44), dp(context, 44)));

        TextView titleView = new TextView(context);
        titleView.setText(title);
        titleView.setTextAppearance(R.style.TextAppearance_BandingJalan_Title);
        titleView.setPadding(dp(context, 8), 0, dp(context, 8), 0);
        topBar.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        root.addView(topBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout mapContainer = new FrameLayout(context);
        MapView mapView = createTextureMapView(context);
        mapContainer.addView(mapView);
        root.addView(mapContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        dialog.setContentView(root);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }

        mapView.onCreate(null);
        mapView.onStart();
        mapView.onResume();
        mapView.getMapAsync(map -> renderMap(map, pins, routePoints, null));

        dialog.setOnDismissListener(d -> {
            mapView.onPause();
            mapView.onStop();
            mapView.onDestroy();
        });
        dialog.show();
    }

    /** Interactive full-screen drop-pin map picker dialog. */
    public static void showMapPickerDialog(
            @NonNull Context context,
            @NonNull String title,
            double initialLat,
            double initialLng,
            @NonNull OnLocationPickedListener onPicked
    ) {
        Dialog dialog = new Dialog(context, R.style.ThemeOverlay_BandingJalan_FullScreenDialog);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(ContextCompat.getColor(context, R.color.e3_paper));

        // Header
        LinearLayout topBar = new LinearLayout(context);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        int pad = dp(context, 12);
        topBar.setPadding(pad, pad, pad, pad);
        topBar.setBackgroundColor(ContextCompat.getColor(context, R.color.e3_card_surface));

        ImageButton closeBtn = new ImageButton(context);
        closeBtn.setImageResource(R.drawable.ic_close);
        closeBtn.setColorFilter(ContextCompat.getColor(context, R.color.e3_ink));
        closeBtn.setBackgroundColor(Color.TRANSPARENT);
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        topBar.addView(closeBtn, new LinearLayout.LayoutParams(dp(context, 44), dp(context, 44)));

        TextView titleView = new TextView(context);
        titleView.setText(title);
        titleView.setTextAppearance(R.style.TextAppearance_BandingJalan_Title);
        titleView.setPadding(dp(context, 8), 0, dp(context, 8), 0);
        topBar.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(topBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Map + centered crosshair pin
        FrameLayout mapFrame = new FrameLayout(context);
        MapView mapView = createTextureMapView(context);
        mapFrame.addView(mapView);

        ImageView centerPin = new ImageView(context);
        centerPin.setImageResource(R.drawable.ic_location);
        centerPin.setColorFilter(ContextCompat.getColor(context, R.color.e3_terracotta));
        FrameLayout.LayoutParams pinParams = new FrameLayout.LayoutParams(dp(context, 42), dp(context, 42), Gravity.CENTER);
        pinParams.bottomMargin = dp(context, 21);
        mapFrame.addView(centerPin, pinParams);

        root.addView(mapFrame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Footer with live coordinates & confirm CTA
        LinearLayout footer = new LinearLayout(context);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setPadding(dp(context, 16), dp(context, 12), dp(context, 16), dp(context, 16));
        footer.setBackgroundColor(ContextCompat.getColor(context, R.color.e3_card_surface));

        TextView coordsLabel = new TextView(context);
        coordsLabel.setTextAppearance(R.style.TextAppearance_BandingJalan_Muted);
        coordsLabel.setText(String.format(Locale.US, "Geser peta • %.4f, %.4f", initialLat, initialLng));
        footer.addView(coordsLabel);

        MaterialButton confirmBtn = new MaterialButton(context, null, com.google.android.material.R.attr.materialButtonStyle);
        confirmBtn.setText("Pilih titik ini");
        confirmBtn.setBackgroundTintList(ContextCompat.getColorStateList(context, R.color.e3_terracotta));
        confirmBtn.setTextColor(ContextCompat.getColor(context, R.color.e3_white_ink));
        confirmBtn.setCornerRadius(dp(context, 14));
        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnParams.topMargin = dp(context, 10);
        footer.addView(confirmBtn, btnParams);
        root.addView(footer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        dialog.setContentView(root);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }

        final double[] currentCoord = {initialLat, initialLng};

        mapView.onCreate(null);
        mapView.onStart();
        mapView.onResume();
        mapView.getMapAsync(map -> {
            map.getUiSettings().setAttributionEnabled(false);
            map.getUiSettings().setLogoEnabled(false);
            map.setStyle(new Style.Builder().fromUri(MAP_STYLE_URL));
            map.moveCamera(CameraUpdateFactory.newCameraPosition(
                    new CameraPosition.Builder().target(new LatLng(initialLat, initialLng)).zoom(12.5).build()
            ));
            map.addOnCameraIdleListener(() -> {
                LatLng target = map.getCameraPosition().target;
                if (target != null) {
                    currentCoord[0] = target.getLatitude();
                    currentCoord[1] = target.getLongitude();
                    coordsLabel.setText(String.format(Locale.US, "Geser peta • %.4f, %.4f", currentCoord[0], currentCoord[1]));
                }
            });
        });

        confirmBtn.setOnClickListener(v -> {
            dialog.dismiss();
            onPicked.onPicked(currentCoord[0], currentCoord[1]);
        });

        dialog.setOnDismissListener(d -> {
            mapView.onPause();
            mapView.onStop();
            mapView.onDestroy();
        });
        dialog.show();
    }

    /** Opens Google Maps turn-by-turn driving navigation (falls back to geo/web URI). */
    public static void openGoogleMapsNavigation(@NonNull Context context, double lat, double lng, @NonNull String label) {
        try {
            Uri navUri = Uri.parse(String.format(Locale.US, "google.navigation:q=%f,%f&mode=d", lat, lng));
            Intent navIntent = new Intent(Intent.ACTION_VIEW, navUri);
            navIntent.setPackage("com.google.android.apps.maps");
            context.startActivity(navIntent);
            return;
        } catch (Exception ignored) {
        }
        openGoogleMapsPlace(context, lat, lng, label);
    }

    /** Opens a location pin in Google Maps or browser fallback. */
    public static void openGoogleMapsPlace(@NonNull Context context, double lat, double lng, @NonNull String label) {
        try {
            String encoded = Uri.encode(label);
            Uri geoUri = Uri.parse(String.format(Locale.US, "geo:%f,%f?q=%f,%f(%s)", lat, lng, lat, lng, encoded));
            context.startActivity(new Intent(Intent.ACTION_VIEW, geoUri));
        } catch (Exception e) {
            try {
                Uri webUri = Uri.parse(String.format(Locale.US, "https://www.google.com/maps/search/?api=1&query=%f,%f", lat, lng));
                context.startActivity(new Intent(Intent.ACTION_VIEW, webUri));
            } catch (Exception ex) {
                Toast.makeText(context, "Tidak ada aplikasi peta tersedia.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private static int dp(@NonNull Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
