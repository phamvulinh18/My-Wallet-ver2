package com.mywallet.activities;

import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.WindowInsetsController;

import androidx.appcompat.app.AppCompatActivity;

import com.mywallet.R;
import com.mywallet.databinding.ActivityFullMapBinding;
import com.mywallet.models.TransactionModel;
import com.mywallet.repositories.TransactionRepository;
import com.mywallet.utils.LocationHelper;
import com.mywallet.utils.MoneyAnimator;
import com.mywallet.views.SpendingMapView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Màn hình Bản đồ toàn màn hình "Chi tiêu ở đâu" (chuẩn Root Pastel Light Apple Maps).
 */
public class FullMapActivity extends AppCompatActivity {

    public static final String EXTRA_START_DATE = "extra_start_date";
    public static final String EXTRA_END_DATE = "extra_end_date";
    public static final String EXTRA_WALLET = "extra_wallet";
    public static final String EXTRA_FOCUS_INDEX = "extra_focus_index";

    private ActivityFullMapBinding binding;
    private final List<SpendingMapView.MapPin> mapPins = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityFullMapBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        configureSystemBarsLight();
        loadLocationsAndSetupMap();
    }

    @Override
    protected void onResume() {
        super.onResume();
        binding.fullSpendingMap.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        binding.fullSpendingMap.onPause();
    }

    private void configureSystemBarsLight() {
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        );
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) {
                c.setSystemBarsAppearance(WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
            }
        }
    }

    private void loadLocationsAndSetupMap() {
        String startDate = getIntent().getStringExtra(EXTRA_START_DATE);
        String endDate = getIntent().getStringExtra(EXTRA_END_DATE);
        String wallet = getIntent().getStringExtra(EXTRA_WALLET);
        int focusIndex = getIntent().getIntExtra(EXTRA_FOCUS_INDEX, 0);

        List<TransactionModel> txList = (startDate != null && endDate != null)
                ? TransactionRepository.getInstance(this).filterTransactions(startDate, endDate, wallet)
                : TransactionRepository.getInstance(this).getAllTransactions();

        // Group chi tiêu theo tọa độ / địa điểm
        Map<String, List<TransactionModel>> bySpot = new LinkedHashMap<>();
        long grandExpense = 0;

        for (TransactionModel tx : txList) {
            if (tx.getAmount() >= 0 || !tx.hasLocation()) continue;
            grandExpense += Math.abs(tx.getAmount());
            String key = tx.getLocationName() + "|" + Math.round(tx.getLatitude() * 10000) + "," + Math.round(tx.getLongitude() * 10000);
            bySpot.computeIfAbsent(key, k -> new ArrayList<>()).add(tx);
        }

        mapPins.clear();
        for (Map.Entry<String, List<TransactionModel>> e : bySpot.entrySet()) {
            List<TransactionModel> list = e.getValue();
            long spotSum = 0;
            String bestCategory = list.get(0).getCategory();
            long bestAmt = 0;
            String area = list.get(0).getLocationName();
            double lat = list.get(0).getLatitude();
            double lng = list.get(0).getLongitude();
            String photoUri = null;
            boolean hasPhotoSample = false;

            for (TransactionModel tx : list) {
                long abs = Math.abs(tx.getAmount());
                spotSum += abs;
                if (abs >= bestAmt) {
                    bestAmt = abs;
                    bestCategory = tx.getCategory();
                }
                if (tx.getPhotoUri() != null && !tx.getPhotoUri().isEmpty()) {
                    photoUri = tx.getPhotoUri();
                }
                if (tx.isHasReceiptPhoto()) {
                    hasPhotoSample = true;
                }
            }

            mapPins.add(new SpendingMapView.MapPin(
                    e.getKey(),
                    bestCategory,
                    area,
                    lat,
                    lng,
                    spotSum,
                    list.size(),
                    resolveCategoryIcon(bestCategory),
                    resolveCategoryColor(bestCategory),
                    photoUri,
                    hasPhotoSample
            ));
        }

        // Sort largest spot first
        mapPins.sort((a, b) -> Long.compare(b.totalAmount, a.totalAmount));

        LocationHelper.GeoPoint userLoc = LocationHelper.getCurrentBestLocation(this);

        binding.fullSpendingMap.setInteractive(true);
        binding.fullSpendingMap.setShowPriceBadges(true);
        binding.fullSpendingMap.setUserLocation(userLoc.lat, userLoc.lng);

        int safeIdx = Math.max(0, Math.min(focusIndex, Math.max(0, mapPins.size() - 1)));
        binding.fullSpendingMap.setPins(mapPins, safeIdx, true);

        if (!mapPins.isEmpty() && focusIndex >= 0 && focusIndex < mapPins.size()) {
            SpendingMapView.MapPin focused = mapPins.get(safeIdx);
            if (getIntent().hasExtra(EXTRA_FOCUS_INDEX)) {
                binding.fullSpendingMap.focusOnLocation(focused.lat, focused.lng, 16.0, safeIdx);
            }
            updateBottomCard(focused);
            binding.cardSelectedPlace.setVisibility(View.VISIBLE);
        } else {
            binding.cardSelectedPlace.setVisibility(View.GONE);
        }

        binding.tvFullMapSubtitle.setText(mapPins.size() + " địa điểm · " + MoneyAnimator.formatCurrency(grandExpense));

        binding.fullSpendingMap.setOnPinSelectedListener((index, pin) -> updateBottomCard(pin));

        binding.btnCloseFullMap.setOnClickListener(v -> {
            finish();
            overridePendingTransition(R.anim.tab_slide_in_left, R.anim.tab_slide_out_right);
        });

        binding.btnRecenterMap.setOnClickListener(v -> {
            binding.fullSpendingMap.recenterCamera();
        });
    }

    private void updateBottomCard(SpendingMapView.MapPin pin) {
        if (pin == null) return;
        binding.cardSelectedPlace.setVisibility(View.VISIBLE);
        binding.tvBottomPlaceName.setText(pin.label);
        binding.tvBottomPlaceSub.setText(pin.areaName + " · " + pin.txCount + " lần");
        MoneyAnimator.animateAmount(binding.tvBottomPlaceAmount, pin.totalAmount, "", "đ", 360);

        float r = 12f * getResources().getDisplayMetrics().density;
        binding.flBottomThumb.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), r);
            }
        });
        binding.flBottomThumb.setClipToOutline(true);

        if (pin.photoUri != null && !pin.photoUri.isEmpty()) {
            binding.ivBottomPhoto.setVisibility(View.VISIBLE);
            binding.ivBottomIcon.setVisibility(View.GONE);
            binding.ivBottomPhoto.setImageURI(Uri.parse(pin.photoUri));
        } else {
            binding.ivBottomPhoto.setVisibility(View.GONE);
            binding.ivBottomIcon.setVisibility(View.VISIBLE);
            binding.ivBottomIcon.setImageResource(pin.iconRes);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.RECTANGLE);
            bg.setCornerRadius(r);
            bg.setColor(pin.color);
            binding.flBottomThumb.setBackground(bg);
        }
    }

    private int resolveCategoryColor(String category) {
        if ("Mua sắm".equalsIgnoreCase(category)) return Color.parseColor("#EC0068");
        if ("Ăn uống".equalsIgnoreCase(category)) return Color.parseColor("#22C55E");
        if ("Cà phê".equalsIgnoreCase(category)) return Color.parseColor("#F59E0B");
        if ("Di chuyển".equalsIgnoreCase(category)) return Color.parseColor("#38BDF8");
        if ("Hóa đơn".equalsIgnoreCase(category)) return Color.parseColor("#A855F7");
        return Color.parseColor("#64748B");
    }

    private int resolveCategoryIcon(String category) {
        if ("Mua sắm".equalsIgnoreCase(category)) return R.drawable.ic_shopping_bag_white;
        if ("Ăn uống".equalsIgnoreCase(category)) return R.drawable.ic_cat_shopping_cart_solid;
        if ("Cà phê".equalsIgnoreCase(category)) return R.drawable.ic_cat_cup_saucer;
        if ("Di chuyển".equalsIgnoreCase(category)) return R.drawable.ic_cat_bus;
        return R.drawable.ic_cat_more;
    }
}
