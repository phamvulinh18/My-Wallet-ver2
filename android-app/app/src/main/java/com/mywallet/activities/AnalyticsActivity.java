package com.mywallet.activities;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.WindowInsetsController;
import android.view.animation.PathInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.mywallet.R;
import com.mywallet.databinding.ActivityAnalyticsBinding;
import com.mywallet.databinding.ItemAnalyticsCategoryBinding;
import com.mywallet.databinding.ItemAnalyticsTopTxBinding;
import com.mywallet.databinding.ItemMapPlaceBinding;
import com.mywallet.models.TransactionModel;
import com.mywallet.repositories.TransactionRepository;
import com.mywallet.utils.AppToast;
import com.mywallet.utils.LocationHelper;
import com.mywallet.utils.MoneyAnimator;
import com.mywallet.views.DonutChartView;
import com.mywallet.views.SpendingMapView;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class AnalyticsActivity extends AppCompatActivity {

    private enum Granularity { WEEK, MONTH, YEAR }
    private enum SubTab { CATEGORY, MAP }

    private static class PeriodOption {
        final String label;
        final String startDate;
        final String endDate;
        final String prevStartDate;
        final String prevEndDate;

        PeriodOption(String label, String startDate, String endDate, String prevStartDate, String prevEndDate) {
            this.label = label;
            this.startDate = startDate;
            this.endDate = endDate;
            this.prevStartDate = prevStartDate;
            this.prevEndDate = prevEndDate;
        }
    }

    private static class CategoryStat {
        final String name;
        long amount;
        long prevAmount;
        int iconRes;
        int color;

        CategoryStat(String name, int iconRes, int color) {
            this.name = name;
            this.iconRes = iconRes;
            this.color = color;
        }
    }

    private ActivityAnalyticsBinding binding;
    private TransactionRepository repository;

    private Granularity currentGranularity = Granularity.WEEK;
    private SubTab currentSubTab = SubTab.CATEGORY;
    private String currentWallet = "ALL"; // ALL, Wallet, Bank
    private boolean showPercentMode = true;

    private final List<PeriodOption> periodOptions = new ArrayList<>();
    private int selectedPeriodIndex = 0;

    private final PathInterpolator liquidInterpolator = new PathInterpolator(0.22f, 1f, 0.36f, 1f);
    private boolean firstBindDone = false;
    private float touchDownX, touchDownY;
    private long touchDownTime;

    private final SimpleDateFormat isoFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    private final DecimalFormat moneyFormatter;

    public AnalyticsActivity() {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        symbols.setGroupingSeparator(',');
        moneyFormatter = new DecimalFormat("#,###", symbols);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAnalyticsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        configureSystemBarsDark();

        repository = TransactionRepository.getInstance(this);

        setupListeners();
        setupHorizontalSwipe();
        rebuildPeriods(Granularity.WEEK);
        refreshAllUI(false, false);
        binding.getRoot().post(() -> {
            syncAllPillIndicators(false);
            positionBottomNavPill(binding.navAnalytics, false);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        binding.mapPreview.onResume();
        if (firstBindDone) {
            positionBottomNavPill(binding.navAnalytics, false);
            binding.ivNavAnalytics.setColorFilter(Color.parseColor("#60A5FA"));
            binding.ivNavHome.setColorFilter(Color.parseColor("#9CA3AF"));
            binding.ivNavReceipt.setColorFilter(Color.parseColor("#9CA3AF"));
            refreshAllUI(false, false);
        }
        firstBindDone = true;
    }

    @Override
    protected void onPause() {
        super.onPause();
        binding.mapPreview.onPause();
    }

    @Override
    public void onBackPressed() {
        navigateBackToHome();
    }

    private void configureSystemBarsDark() {
        getWindow().setStatusBarColor(Color.parseColor("#F0F6FD"));
        getWindow().setNavigationBarColor(Color.parseColor("#F0F6FD"));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                controller.setSystemBarsAppearance(
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                );
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        }
    }

    private void setupListeners() {
        // Granularity tabs (Fluid slide)
        binding.tabGranularityWeek.setOnClickListener(v -> switchGranularityAnimated(Granularity.WEEK));
        binding.tabGranularityMonth.setOnClickListener(v -> switchGranularityAnimated(Granularity.MONTH));
        binding.tabGranularityYear.setOnClickListener(v -> switchGranularityAnimated(Granularity.YEAR));

        // Wallet filter chips (Subtle fluid data transition)
        binding.chipWalletAll.setOnClickListener(v -> switchWalletAnimated("ALL", v));
        binding.chipWalletCash.setOnClickListener(v -> switchWalletAnimated("Wallet", v));
        binding.chipWalletBank.setOnClickListener(v -> switchWalletAnimated("Bank", v));

        // Sub-tabs: Danh mục | Bản đồ (Horizontal water-slide)
        binding.tabSubCategory.setOnClickListener(v -> switchSubTabAnimated(SubTab.CATEGORY));
        binding.tabSubMap.setOnClickListener(v -> switchSubTabAnimated(SubTab.MAP));

        // Switch % | Số tiền (Fluid pill stretch + value crossfade)
        binding.btnModePercent.setOnClickListener(v -> {
            if (!showPercentMode) {
                showPercentMode = true;
                slideIndicatorPill(binding.viewModeIndicator, binding.btnModePercent, true);
                refreshPercentSwitchUI();
                computeAndBindAnalyticsData(false);
            }
        });
        binding.btnModeAmount.setOnClickListener(v -> {
            if (showPercentMode) {
                showPercentMode = false;
                slideIndicatorPill(binding.viewModeIndicator, binding.btnModeAmount, true);
                refreshPercentSwitchUI();
                computeAndBindAnalyticsData(false);
            }
        });

        // Receipt Photos quick jump
        binding.btnShowReceiptImages.setOnClickListener(v -> {
            PeriodOption p = periodOptions.get(selectedPeriodIndex);
            List<TransactionModel> list = repository.filterTransactions(p.startDate, p.endDate, currentWallet);
            int photoCount = 0;
            for (TransactionModel tx : list) {
                if (tx.isHasReceiptPhoto()) photoCount++;
            }
            if (photoCount > 0) {
                startActivity(new Intent(this, TransactionBrowseActivity.class));
                overridePendingTransition(R.anim.tab_slide_in_right, R.anim.tab_slide_out_left);
            } else {
                AppToast.info(this, "Kỳ này chưa có ảnh hóa đơn nào");
            }
        });

        // Open Fullscreen Map
        binding.btnOpenFullMap.setOnClickListener(v -> openFullMap(0));
        binding.mapPreview.setOnMapTapListener(() -> openFullMap(0));

        // Bottom Navigation
        binding.navHome.setOnClickListener(v -> navigateBackToHome());
        binding.navReceipt.setOnClickListener(v -> {
            positionBottomNavPill(binding.navReceipt, true);
            startActivity(new Intent(this, TransactionBrowseActivity.class));
            overridePendingTransition(R.anim.tab_slide_in_right, R.anim.tab_slide_out_left);
        });
        binding.navCard.setOnClickListener(v -> AppToast.info(this, "Quản lý Ví & Thẻ đang đồng bộ"));
        binding.navProfile.setOnClickListener(v -> AppToast.info(this, "Hồ sơ cá nhân"));
    }

    private void navigateBackToHome() {
        positionBottomNavPill(binding.navHome, true);
        binding.ivNavHome.setColorFilter(Color.parseColor("#60A5FA"));
        binding.ivNavAnalytics.setColorFilter(Color.parseColor("#9CA3AF"));
        Intent intent = new Intent(this, HomeActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        startActivity(intent);
        overridePendingTransition(R.anim.tab_slide_in_left, R.anim.tab_slide_out_right);
    }

    private void setupHorizontalSwipe() {
        // Global dispatchTouchEvent handles horizontal fluid swipe smoothly across clickable cards & charts
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev.getAction() == MotionEvent.ACTION_DOWN) {
            touchDownX = ev.getRawX();
            touchDownY = ev.getRawY();
            touchDownTime = System.currentTimeMillis();
        } else if (ev.getAction() == MotionEvent.ACTION_UP) {
            float dx = ev.getRawX() - touchDownX;
            float dy = ev.getRawY() - touchDownY;
            long dt = System.currentTimeMillis() - touchDownTime;
            float thresholdPx = 65f * getResources().getDisplayMetrics().density;

            // Bỏ qua nếu thao tác bắt đầu trên thanh cuộn ngang Period Chips
            int[] periodLoc = new int[2];
            binding.scrollPeriodChips.getLocationOnScreen(periodLoc);
            boolean insidePeriodStrip = touchDownY >= periodLoc[1]
                    && touchDownY <= periodLoc[1] + binding.scrollPeriodChips.getHeight();

            if (!insidePeriodStrip && dt < 500 && Math.abs(dx) > thresholdPx && Math.abs(dx) > Math.abs(dy) * 1.35f) {
                MotionEvent cancel = MotionEvent.obtain(ev);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
                if (dx < 0 && currentSubTab == SubTab.CATEGORY) {
                    switchSubTabAnimated(SubTab.MAP);
                    return true;
                } else if (dx > 0) {
                    if (currentSubTab == SubTab.MAP) {
                        switchSubTabAnimated(SubTab.CATEGORY);
                    } else {
                        navigateBackToHome();
                    }
                    return true;
                }
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    private void switchGranularityAnimated(Granularity next) {
        if (currentGranularity == next) return;
        int dir = next.ordinal() > currentGranularity.ordinal() ? 1 : -1;
        rebuildPeriods(next);
        refreshGranularityTabsUI();
        slideIndicatorPill(binding.viewGranularityIndicator, getGranularityTabView(next), true);
        glideDataBody(dir, () -> computeAndBindAnalyticsData(true));
    }

    private void switchWalletAnimated(String nextWallet, View chipView) {
        if (nextWallet.equals(currentWallet)) return;
        chipView.animate().scaleX(0.95f).scaleY(0.95f).setDuration(80)
                .withEndAction(() -> chipView.animate().scaleX(1f).scaleY(1f).setDuration(200).setInterpolator(liquidInterpolator).start())
                .start();

        int prevIdx = "ALL".equals(currentWallet) ? 0 : ("Wallet".equals(currentWallet) ? 1 : 2);
        int nextIdx = "ALL".equals(nextWallet) ? 0 : ("Wallet".equals(nextWallet) ? 1 : 2);
        int dir = nextIdx > prevIdx ? 1 : -1;

        currentWallet = nextWallet;
        refreshWalletChipsUI();
        glideDataBody(dir, () -> computeAndBindAnalyticsData(true));
    }

    private void switchSubTabAnimated(SubTab next) {
        if (currentSubTab == next) return;
        int dir = (next == SubTab.MAP) ? 1 : -1;
        currentSubTab = next;

        View activeTab = (next == SubTab.CATEGORY) ? binding.tabSubCategory : binding.tabSubMap;
        slideIndicatorPill(binding.viewSubTabIndicator, activeTab, true);
        applySegmentedTextOnly(binding.tabSubCategory, next == SubTab.CATEGORY);
        applySegmentedTextOnly(binding.tabSubMap, next == SubTab.MAP);

        final View incoming = (next == SubTab.MAP) ? binding.layoutMapSection : binding.layoutCategorySection;
        final View outgoing = (next == SubTab.MAP) ? binding.layoutCategorySection : binding.layoutMapSection;

        incoming.animate().cancel();
        outgoing.animate().cancel();

        float width = binding.flSubContentContainer.getWidth();
        if (width <= 0) width = getResources().getDisplayMetrics().widthPixels;
        float travel = width * 0.42f;

        incoming.setVisibility(View.VISIBLE);
        incoming.setTranslationX(dir * travel);
        incoming.setAlpha(0f);

        outgoing.setVisibility(View.VISIBLE);

        incoming.animate()
                .translationX(0f)
                .alpha(1f)
                .setDuration(340)
                .setInterpolator(liquidInterpolator)
                .start();

        outgoing.animate()
                .translationX(-dir * travel)
                .alpha(0f)
                .setDuration(280)
                .setInterpolator(liquidInterpolator)
                .setListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        if (currentSubTab != (outgoing == binding.layoutMapSection ? SubTab.MAP : SubTab.CATEGORY)) {
                            outgoing.setVisibility(View.GONE);
                        }
                        outgoing.setTranslationX(0f);
                        outgoing.setAlpha(1f);
                        outgoing.animate().setListener(null);
                    }
                })
                .start();

        if (next == SubTab.MAP) {
            PeriodOption period = periodOptions.get(selectedPeriodIndex);
            List<TransactionModel> curList = repository.filterTransactions(period.startDate, period.endDate, currentWallet);
            long exp = 0;
            for (TransactionModel tx : curList) if (tx.getAmount() < 0) exp += Math.abs(tx.getAmount());
            bindWhereSpentMapSection(curList, exp);
        }
    }

    private void openFullMap(int focusIndex) {
        if (periodOptions.isEmpty()) return;
        PeriodOption period = periodOptions.get(selectedPeriodIndex);
        Intent intent = new Intent(this, FullMapActivity.class);
        intent.putExtra(FullMapActivity.EXTRA_START_DATE, period.startDate);
        intent.putExtra(FullMapActivity.EXTRA_END_DATE, period.endDate);
        intent.putExtra(FullMapActivity.EXTRA_WALLET, currentWallet);
        intent.putExtra(FullMapActivity.EXTRA_FOCUS_INDEX, focusIndex);
        startActivity(intent);
        overridePendingTransition(R.anim.tab_slide_in_right, R.anim.tab_slide_out_left);
    }

    private void glideDataBody(int direction, Runnable dataUpdater) {
        View target = binding.llAnalyticsDataBody;
        target.animate().cancel();
        float dist = 28f * getResources().getDisplayMetrics().density;

        target.animate()
                .translationX(-direction * dist)
                .alpha(0.35f)
                .setDuration(120)
                .setInterpolator(liquidInterpolator)
                .withEndAction(() -> {
                    dataUpdater.run();
                    target.setTranslationX(direction * dist);
                    target.animate()
                            .translationX(0f)
                            .alpha(1f)
                            .setDuration(300)
                            .setInterpolator(liquidInterpolator)
                            .start();
                })
                .start();
    }

    private void syncAllPillIndicators(boolean animate) {
        slideIndicatorPill(binding.viewGranularityIndicator, getGranularityTabView(currentGranularity), animate);
        slideIndicatorPill(binding.viewSubTabIndicator, currentSubTab == SubTab.CATEGORY ? binding.tabSubCategory : binding.tabSubMap, animate);
        slideIndicatorPill(binding.viewModeIndicator, showPercentMode ? binding.btnModePercent : binding.btnModeAmount, animate);
    }

    private View getGranularityTabView(Granularity g) {
        if (g == Granularity.MONTH) return binding.tabGranularityMonth;
        if (g == Granularity.YEAR) return binding.tabGranularityYear;
        return binding.tabGranularityWeek;
    }

    private void slideIndicatorPill(View indicator, View target, boolean animate) {
        if (indicator == null || target == null) return;
        target.post(() -> {
            int targetWidth = target.getWidth();
            float targetX = target.getLeft();
            if (targetWidth <= 0) return;

            if (!animate) {
                ViewGroup.LayoutParams lp = indicator.getLayoutParams();
                lp.width = targetWidth;
                indicator.setLayoutParams(lp);
                indicator.setTranslationX(targetX);
                return;
            }

            final int startWidth = indicator.getWidth() > 0 ? indicator.getWidth() : targetWidth;
            final float startX = indicator.getTranslationX();

            ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(320);
            anim.setInterpolator(liquidInterpolator);
            anim.addUpdateListener(a -> {
                float f = (float) a.getAnimatedValue();
                int w = Math.round(startWidth + (targetWidth - startWidth) * f);
                float x = startX + (targetX - startX) * f;
                ViewGroup.LayoutParams lp = indicator.getLayoutParams();
                lp.width = w;
                indicator.setLayoutParams(lp);
                indicator.setTranslationX(x);
            });
            anim.start();
        });
    }

    private void positionBottomNavPill(View targetTab, boolean animate) {
        View pill = binding.viewBottomNavPill;
        if (pill == null || targetTab == null) return;
        targetTab.post(() -> {
            int targetCenterX = targetTab.getLeft() + targetTab.getWidth() / 2;
            float targetX = targetCenterX - pill.getWidth() / 2f;
            if (!animate) {
                pill.setTranslationX(targetX);
            } else {
                pill.animate()
                        .translationX(targetX)
                        .setDuration(240)
                        .setInterpolator(liquidInterpolator)
                        .start();
            }
        });
    }

    private void rebuildPeriods(Granularity granularity) {
        currentGranularity = granularity;
        periodOptions.clear();

        if (granularity == Granularity.WEEK) {
            // Tạo 7 tuần gần nhất kết thúc ở tuần thực tế hiện tại (Thứ 2 -> CN)
            Calendar curMonday = Calendar.getInstance();
            curMonday.setFirstDayOfWeek(Calendar.MONDAY);
            while (curMonday.get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY) {
                curMonday.add(Calendar.DAY_OF_MONTH, -1);
            }
            curMonday.add(Calendar.DAY_OF_MONTH, -6 * 7);
            for (int i = 0; i < 7; i++) {
                Calendar weekStart = (Calendar) curMonday.clone();
                Calendar weekEnd = (Calendar) curMonday.clone();
                weekEnd.add(Calendar.DAY_OF_MONTH, 6);

                Calendar prevStart = (Calendar) weekStart.clone();
                prevStart.add(Calendar.DAY_OF_MONTH, -7);
                Calendar prevEnd = (Calendar) weekEnd.clone();
                prevEnd.add(Calendar.DAY_OF_MONTH, -7);

                String label = formatWeekLabel(weekStart, weekEnd);
                periodOptions.add(new PeriodOption(
                        label,
                        isoFormat.format(weekStart.getTime()),
                        isoFormat.format(weekEnd.getTime()),
                        isoFormat.format(prevStart.getTime()),
                        isoFormat.format(prevEnd.getTime())
                ));
                curMonday.add(Calendar.DAY_OF_MONTH, 7);
            }
            selectedPeriodIndex = periodOptions.size() - 1;
        } else if (granularity == Granularity.MONTH) {
            Calendar curMonth = Calendar.getInstance();
            curMonth.set(Calendar.DAY_OF_MONTH, 1);
            curMonth.add(Calendar.MONTH, -4);
            for (int i = 0; i < 5; i++) {
                Calendar start = (Calendar) curMonth.clone();
                Calendar end = (Calendar) start.clone();
                end.set(Calendar.DAY_OF_MONTH, end.getActualMaximum(Calendar.DAY_OF_MONTH));

                Calendar prevStart = (Calendar) start.clone();
                prevStart.add(Calendar.MONTH, -1);
                Calendar prevEnd = (Calendar) prevStart.clone();
                prevEnd.set(Calendar.DAY_OF_MONTH, prevEnd.getActualMaximum(Calendar.DAY_OF_MONTH));

                String label = "Tháng " + (start.get(Calendar.MONTH) + 1);
                periodOptions.add(new PeriodOption(
                        label,
                        isoFormat.format(start.getTime()),
                        isoFormat.format(end.getTime()),
                        isoFormat.format(prevStart.getTime()),
                        isoFormat.format(prevEnd.getTime())
                ));
                curMonth.add(Calendar.MONTH, 1);
            }
            selectedPeriodIndex = periodOptions.size() - 1;
        } else {
            int curYear = Calendar.getInstance().get(Calendar.YEAR);
            for (int y = curYear - 2; y <= curYear; y++) {
                periodOptions.add(new PeriodOption(
                        String.valueOf(y),
                        y + "-01-01",
                        y + "-12-31",
                        (y - 1) + "-01-01",
                        (y - 1) + "-12-31"
                ));
            }
            selectedPeriodIndex = periodOptions.size() - 1;
        }

        renderPeriodChips();
    }

    private String formatWeekLabel(Calendar start, Calendar end) {
        int sDay = start.get(Calendar.DAY_OF_MONTH);
        int sMonth = start.get(Calendar.MONTH) + 1;
        int eDay = end.get(Calendar.DAY_OF_MONTH);
        int eMonth = end.get(Calendar.MONTH) + 1;

        if (sMonth == eMonth) {
            return String.format(Locale.US, "%d - %d thg %d", sDay, eDay, eMonth);
        }
        return String.format(Locale.US, "%d/%d - %d/%d", sDay, sMonth, eDay, eMonth);
    }

    private void renderPeriodChips() {
        binding.llPeriodChips.removeAllViews();
        float density = getResources().getDisplayMetrics().density;

        for (int i = 0; i < periodOptions.size(); i++) {
            final int index = i;
            PeriodOption option = periodOptions.get(i);
            boolean isSelected = (i == selectedPeriodIndex);

            TextView tv = new TextView(this);
            tv.setText(option.label);
            tv.setGravity(Gravity.CENTER);
            tv.setTextSize(13.5f);
            tv.setPadding((int) (16 * density), (int) (8 * density), (int) (16 * density), (int) (8 * density));

            if (isSelected) {
                tv.setBackgroundResource(R.drawable.bg_root_period_active);
                tv.setTextColor(Color.parseColor("#0F172A"));
                tv.setTypeface(null, android.graphics.Typeface.BOLD);
            } else {
                tv.setBackground(null);
                tv.setTextColor(Color.parseColor("#64748B"));
                tv.setTypeface(null, android.graphics.Typeface.NORMAL);
            }

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            lp.setMarginEnd((int) (6 * density));
            tv.setLayoutParams(lp);

            tv.setOnClickListener(v -> {
                if (selectedPeriodIndex != index) {
                    int dir = index > selectedPeriodIndex ? 1 : -1;
                    selectedPeriodIndex = index;
                    renderPeriodChips();
                    scrollToCenter(tv);
                    glideDataBody(dir, () -> computeAndBindAnalyticsData(true));
                }
            });

            binding.llPeriodChips.addView(tv);
            if (isSelected) {
                binding.scrollPeriodChips.post(() -> scrollToCenter(tv));
            }
        }
    }

    private void scrollToCenter(View targetView) {
        if (targetView == null) return;
        int scrollX = targetView.getLeft() - (binding.scrollPeriodChips.getWidth() - targetView.getWidth()) / 2;
        binding.scrollPeriodChips.smoothScrollTo(Math.max(0, scrollX), 0);
    }

    private void refreshAllUI(boolean animatePills, boolean animateCharts) {
        refreshGranularityTabsUI();
        refreshWalletChipsUI();
        refreshSubTabUI();
        refreshPercentSwitchUI();
        if (animatePills) {
            syncAllPillIndicators(true);
        }
        computeAndBindAnalyticsData(animateCharts);
    }

    private void refreshGranularityTabsUI() {
        applySegmentedTextOnly(binding.tabGranularityWeek, currentGranularity == Granularity.WEEK);
        applySegmentedTextOnly(binding.tabGranularityMonth, currentGranularity == Granularity.MONTH);
        applySegmentedTextOnly(binding.tabGranularityYear, currentGranularity == Granularity.YEAR);
    }

    private void refreshSubTabUI() {
        applySegmentedTextOnly(binding.tabSubCategory, currentSubTab == SubTab.CATEGORY);
        applySegmentedTextOnly(binding.tabSubMap, currentSubTab == SubTab.MAP);
        binding.layoutCategorySection.setVisibility(currentSubTab == SubTab.CATEGORY ? View.VISIBLE : View.GONE);
        binding.layoutMapSection.setVisibility(currentSubTab == SubTab.MAP ? View.VISIBLE : View.GONE);
    }

    private void applySegmentedTextOnly(TextView tv, boolean active) {
        tv.setBackground(null);
        tv.setTextColor(active ? Color.WHITE : Color.parseColor("#475569"));
    }

    private void refreshWalletChipsUI() {
        setWalletChipStyle(binding.chipWalletAll, binding.ivWalletAll, binding.tvWalletAll, "ALL".equals(currentWallet));
        setWalletChipStyle(binding.chipWalletCash, binding.ivWalletCash, binding.tvWalletCash, "Wallet".equals(currentWallet));
        setWalletChipStyle(binding.chipWalletBank, binding.ivWalletBank, binding.tvWalletBank, "Bank".equals(currentWallet));
    }

    private void setWalletChipStyle(LinearLayout chip, android.widget.ImageView icon, TextView text, boolean active) {
        if (active) {
            chip.setBackgroundResource(R.drawable.bg_pill_account_active);
            icon.setColorFilter(Color.WHITE);
            text.setTextColor(Color.WHITE);
        } else {
            chip.setBackgroundResource(R.drawable.bg_pill_account_inactive);
            icon.setColorFilter(Color.parseColor("#64748B"));
            text.setTextColor(Color.parseColor("#64748B"));
        }
    }

    private void refreshPercentSwitchUI() {
        if (showPercentMode) {
            binding.btnModePercent.setBackground(null);
            binding.btnModePercent.setTextColor(Color.WHITE);
            binding.btnModeAmount.setBackground(null);
            binding.btnModeAmount.setTextColor(Color.parseColor("#475569"));
        } else {
            binding.btnModeAmount.setBackground(null);
            binding.btnModeAmount.setTextColor(Color.WHITE);
            binding.btnModePercent.setBackground(null);
            binding.btnModePercent.setTextColor(Color.parseColor("#475569"));
        }
    }

    private void computeAndBindAnalyticsData(boolean animateCharts) {
        if (periodOptions.isEmpty()) return;
        PeriodOption period = periodOptions.get(selectedPeriodIndex);

        List<TransactionModel> currentList = repository.filterTransactions(period.startDate, period.endDate, currentWallet);
        List<TransactionModel> prevList = repository.filterTransactions(period.prevStartDate, period.prevEndDate, currentWallet);

        long curIncome = 0;
        long curExpense = 0;
        for (TransactionModel tx : currentList) {
            if (tx.getAmount() > 0) curIncome += tx.getAmount();
            else curExpense += Math.abs(tx.getAmount());
        }

        long prevIncome = 0;
        long prevExpense = 0;
        for (TransactionModel tx : prevList) {
            if (tx.getAmount() > 0) prevIncome += tx.getAmount();
            else prevExpense += Math.abs(tx.getAmount());
        }

        // 1. Income card (Hiệu ứng nhảy số mượt)
        MoneyAnimator.animateAmount(binding.tvAnalyticsIncome, curIncome, "", "đ", 440);
        binding.cardSummaryIncome.setBackgroundResource(curIncome > 0 ? R.drawable.bg_root_card_income : R.drawable.bg_summary_card);
        bindDeltaText(binding.tvIncomeDelta, curIncome, prevIncome, true);

        // 2. Expense card (Hiệu ứng nhảy số mượt)
        MoneyAnimator.animateAmount(binding.tvAnalyticsExpense, curExpense, "", "đ", 440);
        bindDeltaText(binding.tvExpenseDelta, curExpense, prevExpense, false);

        // 3. Balance & Savings rate (Hiệu ứng nhảy số mượt)
        long balance = curIncome - curExpense;
        MoneyAnimator.animateSignedAmount(binding.tvAnalyticsBalance, balance, 460);
        binding.tvAnalyticsBalance.setTextColor(balance >= 0 ? Color.parseColor("#10B981") : Color.parseColor("#E11D48"));

        if (curIncome > 0) {
            int rate = (int) Math.round(((double) (curIncome - curExpense) / curIncome) * 100.0);
            int targetProgress = Math.max(0, Math.min(100, rate));
            binding.tvSavingsRate.setTextColor(rate >= 0 ? Color.parseColor("#10B981") : Color.parseColor("#E11D48"));

            ValueAnimator rateAnim = ValueAnimator.ofInt(0, rate);
            rateAnim.setDuration(400);
            rateAnim.setInterpolator(liquidInterpolator);
            rateAnim.addUpdateListener(a -> binding.tvSavingsRate.setText(a.getAnimatedValue() + "%"));
            rateAnim.start();

            if (animateCharts) {
                ObjectAnimator pbAnim = ObjectAnimator.ofInt(binding.pbSavingsRate, "progress", 0, targetProgress);
                pbAnim.setDuration(420);
                pbAnim.setInterpolator(liquidInterpolator);
                pbAnim.start();
            } else {
                binding.pbSavingsRate.setProgress(targetProgress);
            }
        } else {
            binding.tvSavingsRate.setText("—");
            binding.tvSavingsRate.setTextColor(Color.parseColor("#0F172A"));
            binding.pbSavingsRate.setProgress(0);
        }

        // 4. Category Breakdown & Donut Chart
        bindCategoryBreakdown(currentList, prevList, curExpense, animateCharts);

        // 5. Map ("Chi tiêu ở đâu")
        bindWhereSpentMapSection(currentList, curExpense);

        // 6. Top Transactions
        bindTopTransactions(currentList);
    }

    private void bindDeltaText(TextView tv, long curVal, long prevVal, boolean isIncome) {
        if (prevVal <= 0) {
            tv.setText("— Chưa có dữ liệu kỳ trước");
            tv.setTextColor(Color.parseColor("#64748B"));
            return;
        }
        long diffPct = Math.round(((double) (curVal - prevVal) / prevVal) * 100.0);
        if (diffPct == 0) {
            tv.setText("— Bằng kỳ trước");
            tv.setTextColor(Color.parseColor("#64748B"));
        } else if (diffPct > 0) {
            tv.setText("↑ " + diffPct + "% so với kỳ trước");
            tv.setTextColor(isIncome ? Color.parseColor("#10B981") : Color.parseColor("#E11D48"));
        } else {
            tv.setText("↓ " + Math.abs(diffPct) + "% so với kỳ trước");
            tv.setTextColor(isIncome ? Color.parseColor("#E11D48") : Color.parseColor("#10B981"));
        }
    }

    private void bindCategoryBreakdown(List<TransactionModel> curList, List<TransactionModel> prevList, long totalExpense, boolean animateDonut) {
        Map<String, CategoryStat> map = new LinkedHashMap<>();

        for (TransactionModel tx : curList) {
            if (tx.getAmount() >= 0) continue;
            String cat = tx.getCategory();
            CategoryStat stat = map.get(cat);
            if (stat == null) {
                stat = new CategoryStat(cat, resolveCategoryIcon(cat), resolveCategoryColor(cat));
                map.put(cat, stat);
            }
            stat.amount += Math.abs(tx.getAmount());
        }

        for (TransactionModel tx : prevList) {
            if (tx.getAmount() >= 0) continue;
            CategoryStat stat = map.get(tx.getCategory());
            if (stat != null) {
                stat.prevAmount += Math.abs(tx.getAmount());
            }
        }

        List<CategoryStat> stats = new ArrayList<>(map.values());
        stats.sort((a, b) -> Long.compare(b.amount, a.amount));

        binding.tvCategorySummarySub.setText("Tổng chi tiêu " + formatMoney(totalExpense) + " · " + stats.size() + " danh mục");

        List<DonutChartView.Slice> slices = new ArrayList<>();
        for (CategoryStat s : stats) {
            slices.add(new DonutChartView.Slice(s.name, s.amount, s.color));
        }

        final String totalSub = stats.size() + " danh mục";
        binding.donutChart.setSlicesWithCounter(slices, "Chi tiêu", totalExpense, totalSub, Color.parseColor("#E11D48"), animateDonut);

        binding.donutChart.setOnSliceClickListener((index, slice) -> {
            if (slice == null) {
                binding.donutChart.setSlicesWithCounter(slices, "Chi tiêu", totalExpense, totalSub, Color.parseColor("#E11D48"), true);
            } else {
                long pct = totalExpense > 0 ? Math.round((double) slice.amount / totalExpense * 100.0) : 0;
                binding.donutChart.setSlicesWithCounter(slices, slice.category, slice.amount, pct + "% chi tiêu", slice.color, true);
                binding.donutChart.setSelectedIndex(index);
            }
        });

        binding.llCategoryBreakdownList.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);

        if (stats.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Chưa có chi tiêu");
            empty.setTextColor(Color.parseColor("#64748B"));
            empty.setTextSize(13f);
            binding.llCategoryBreakdownList.addView(empty);
            return;
        }

        for (int i = 0; i < stats.size(); i++) {
            final int idx = i;
            CategoryStat s = stats.get(i);
            ItemAnalyticsCategoryBinding row = ItemAnalyticsCategoryBinding.inflate(inflater, binding.llCategoryBreakdownList, false);

            row.tvCatName.setText(s.name);
            row.ivCatIcon.setImageResource(s.iconRes);

            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(s.color);
            row.flCatBadge.setBackground(circle);

            if (s.prevAmount > 0) {
                long delta = Math.round(((double) (s.amount - s.prevAmount) / s.prevAmount) * 100.0);
                if (delta > 0) {
                    row.tvCatDelta.setText("▲ " + delta + "%");
                    row.tvCatDelta.setTextColor(Color.parseColor("#E11D48"));
                } else if (delta < 0) {
                    row.tvCatDelta.setText("▼ " + Math.abs(delta) + "%");
                    row.tvCatDelta.setTextColor(Color.parseColor("#10B981"));
                } else {
                    row.tvCatDelta.setText("— 0%");
                    row.tvCatDelta.setTextColor(Color.parseColor("#64748B"));
                }
            } else {
                row.tvCatDelta.setText("Mới kỳ này");
                row.tvCatDelta.setTextColor(Color.parseColor("#3B82F6"));
            }

            if (showPercentMode) {
                long pct = totalExpense > 0 ? Math.round((double) s.amount / totalExpense * 100.0) : 0;
                MoneyAnimator.animateAmount(row.tvCatValue, pct, "", "%", 340);
            } else {
                MoneyAnimator.animateAmount(row.tvCatValue, s.amount, "", "đ", 400);
            }
            row.tvCatValue.setTextColor(s.color);

            row.getRoot().setOnClickListener(v -> {
                long pct = totalExpense > 0 ? Math.round((double) s.amount / totalExpense * 100.0) : 0;
                binding.donutChart.setSlicesWithCounter(slices, s.name, s.amount, pct + "% chi tiêu", s.color, true);
                binding.donutChart.setSelectedIndex(idx);
            });

            binding.llCategoryBreakdownList.addView(row.getRoot());
        }
    }

    private void bindTopTransactions(List<TransactionModel> curList) {
        binding.llTopTransactionsList.removeAllViews();

        List<TransactionModel> sorted = new ArrayList<>(curList);
        Collections.sort(sorted, (a, b) -> Long.compare(Math.abs(b.getAmount()), Math.abs(a.getAmount())));

        int limit = Math.min(5, sorted.size());
        binding.tvTopTxCount.setText(sorted.size() + " giao dịch");

        if (sorted.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Không có giao dịch trong kỳ lọc này");
            empty.setTextColor(Color.parseColor("#64748B"));
            empty.setTextSize(13f);
            empty.setPadding(0, 12, 0, 12);
            binding.llTopTransactionsList.addView(empty);
            return;
        }

        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < limit; i++) {
            TransactionModel tx = sorted.get(i);
            ItemAnalyticsTopTxBinding row = ItemAnalyticsTopTxBinding.inflate(inflater, binding.llTopTransactionsList, false);

            row.tvTxTitle.setText(tx.getTitle());
            row.tvTxMeta.setText(tx.getCategory() + " · " + tx.getWallet() + " · " + formatShortDate(tx.getDate()));
            float iconRadius = 12f * getResources().getDisplayMetrics().density;
            row.flTxIconBg.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), iconRadius);
                }
            });
            row.flTxIconBg.setClipToOutline(true);

            String photoUri = tx.getPhotoUri();
            if (photoUri != null && !photoUri.isEmpty()) {
                row.ivTxPhoto.setVisibility(View.VISIBLE);
                row.ivTxIcon.setVisibility(View.GONE);
                row.ivTxPhoto.setImageURI(Uri.parse(photoUri));
                row.flTxIconBg.setBackgroundColor(Color.WHITE);
            } else {
                row.ivTxPhoto.setVisibility(View.GONE);
                row.ivTxIcon.setVisibility(View.VISIBLE);
                row.ivTxIcon.setImageResource(resolveCategoryIcon(tx.getCategory()));
                GradientDrawable bg = new GradientDrawable();
                bg.setShape(GradientDrawable.RECTANGLE);
                bg.setCornerRadius(iconRadius);
                bg.setColor(tx.getAmount() > 0 ? Color.parseColor("#10B981") : resolveCategoryColor(tx.getCategory()));
                row.flTxIconBg.setBackground(bg);
            }

            if (tx.getAmount() >= 0) {
                row.tvTxAmount.setText("+" + formatMoney(tx.getAmount()));
                row.tvTxAmount.setTextColor(Color.parseColor("#10B981"));
            } else {
                row.tvTxAmount.setText("-" + formatMoney(Math.abs(tx.getAmount())));
                row.tvTxAmount.setTextColor(Color.parseColor("#E11D48"));
            }

            row.getRoot().setOnClickListener(v -> {
                String amtStr = (tx.getAmount() >= 0 ? "+" : "- ") + formatMoney(Math.abs(tx.getAmount()));
                String dtStr = "lúc " + tx.getTime() + " ngày " + formatShortDate(tx.getDate());
                int bgClr = tx.getAmount() >= 0 ? Color.parseColor("#166534") : resolveCategoryColor(tx.getCategory());
                TransactionDetailActivity.startWithPhotoUri(
                        this,
                        amtStr,
                        tx.getCategory(),
                        tx.getWallet(),
                        dtStr,
                        tx.getTitle(),
                        tx.getPhotoUri(),
                        0,
                        bgClr,
                        "1 / " + limit
                );
            });

            binding.llTopTransactionsList.addView(row.getRoot());
        }
    }

    private void bindWhereSpentMapSection(List<TransactionModel> curList, long totalExpense) {
        // Clip bo góc 16dp cho container bản đồ
        float radiusPx = 16f * getResources().getDisplayMetrics().density;
        binding.flMapPreviewWrapper.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radiusPx);
            }
        });
        binding.flMapPreviewWrapper.setClipToOutline(true);

        int expenseCount = 0;
        int locatedCount = 0;
        Map<String, List<TransactionModel>> bySpot = new LinkedHashMap<>();

        for (TransactionModel tx : curList) {
            if (tx.getAmount() >= 0) continue;
            expenseCount++;
            if (tx.hasLocation()) {
                locatedCount++;
                String spotKey = tx.getLocationName() + "|"
                        + Math.round(tx.getLatitude() * 10000) + ","
                        + Math.round(tx.getLongitude() * 10000);
                bySpot.computeIfAbsent(spotKey, k -> new ArrayList<>()).add(tx);
            }
        }

        List<SpendingMapView.MapPin> pins = new ArrayList<>();
        Map<String, String> latestDateBySpot = new LinkedHashMap<>();

        for (Map.Entry<String, List<TransactionModel>> entry : bySpot.entrySet()) {
            List<TransactionModel> group = entry.getValue();
            long spotTotal = 0;
            long maxItemAmt = 0;
            String mainCat = group.get(0).getCategory();
            String area = group.get(0).getLocationName();
            double lat = group.get(0).getLatitude();
            double lng = group.get(0).getLongitude();
            String photoUri = null;
            boolean hasPhotoSample = false;
            String latestDate = group.get(0).getDate();

            for (TransactionModel tx : group) {
                long absAmt = Math.abs(tx.getAmount());
                spotTotal += absAmt;
                if (absAmt >= maxItemAmt) {
                    maxItemAmt = absAmt;
                    mainCat = tx.getCategory();
                }
                if (tx.getDate() != null && tx.getDate().compareTo(latestDate) > 0) {
                    latestDate = tx.getDate();
                }
                if (tx.getPhotoUri() != null && !tx.getPhotoUri().isEmpty()) {
                    photoUri = tx.getPhotoUri();
                }
                if (tx.isHasReceiptPhoto()) {
                    hasPhotoSample = true;
                }
            }

            pins.add(new SpendingMapView.MapPin(
                    entry.getKey(),
                    mainCat,
                    area,
                    lat,
                    lng,
                    spotTotal,
                    group.size(),
                    resolveCategoryIcon(mainCat),
                    resolveCategoryColor(mainCat),
                    photoUri,
                    hasPhotoSample
            ));
            latestDateBySpot.put(entry.getKey(), latestDate);
        }

        pins.sort((a, b) -> Long.compare(b.totalAmount, a.totalAmount));

        LocationHelper.GeoPoint userLoc = LocationHelper.getCurrentBestLocation(this);
        binding.mapPreview.setInteractive(false);
        binding.mapPreview.setShowPriceBadges(false);
        binding.mapPreview.setUserLocation(userLoc.lat, userLoc.lng);
        binding.mapPreview.setPins(pins, 0, true);

        binding.tvMapWhereSub.setText(pins.size() + " địa điểm · " + locatedCount + "/" + expenseCount + " giao dịch có vị trí");

        binding.llMapPlacesList.removeAllViews();
        if (pins.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Chưa có vị trí chi tiêu trong kỳ này");
            empty.setTextColor(Color.parseColor("#64748B"));
            empty.setTextSize(13f);
            empty.setPadding(0, 12, 0, 8);
            binding.llMapPlacesList.addView(empty);
            return;
        }

        LayoutInflater inflater = LayoutInflater.from(this);
        float thumbRadius = 10f * getResources().getDisplayMetrics().density;

        for (int i = 0; i < pins.size(); i++) {
            final int pinIndex = i;
            SpendingMapView.MapPin pin = pins.get(i);
            ItemMapPlaceBinding row = ItemMapPlaceBinding.inflate(inflater, binding.llMapPlacesList, false);

            row.tvPlaceTitle.setText(pin.label + " · " + pin.areaName);
            String latest = formatShortDate(latestDateBySpot.get(pin.id));
            row.tvPlaceSubtitle.setText(pin.txCount + " lần · Gần nhất " + latest);

            int pct = totalExpense > 0 ? (int) Math.round((double) pin.totalAmount / totalExpense * 100.0) : 0;
            MoneyAnimator.animateAmount(row.tvPlaceAmount, pin.totalAmount, "", "đ", 380);
            row.tvPlacePct.setText(pct + "%");
            row.pbPlaceShare.setProgressTintList(android.content.res.ColorStateList.valueOf(pin.color));
            row.pbPlaceShare.setProgress(Math.max(4, Math.min(100, pct)));

            row.flPlaceThumb.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), thumbRadius);
                }
            });
            row.flPlaceThumb.setClipToOutline(true);

            if (pin.photoUri != null && !pin.photoUri.isEmpty()) {
                row.ivPlacePhoto.setVisibility(View.VISIBLE);
                row.ivPlaceIcon.setVisibility(View.GONE);
                row.ivPlacePhoto.setImageURI(Uri.parse(pin.photoUri));
            } else {
                row.ivPlacePhoto.setVisibility(View.GONE);
                row.ivPlaceIcon.setVisibility(View.VISIBLE);
                row.ivPlaceIcon.setImageResource(pin.iconRes);
                GradientDrawable bg = new GradientDrawable();
                bg.setShape(GradientDrawable.RECTANGLE);
                bg.setCornerRadius(thumbRadius);
                bg.setColor(pin.color);
                row.flPlaceThumb.setBackground(bg);
            }

            row.getRoot().setOnClickListener(v -> openFullMap(pinIndex));
            binding.llMapPlacesList.addView(row.getRoot());
        }
    }

    private int resolveCategoryColor(String category) {
        if ("Mua sắm".equalsIgnoreCase(category)) return Color.parseColor("#EC0068");
        if ("Ăn uống".equalsIgnoreCase(category)) return Color.parseColor("#22C55E");
        if ("Cà phê".equalsIgnoreCase(category)) return Color.parseColor("#F59E0B");
        if ("Di chuyển".equalsIgnoreCase(category)) return Color.parseColor("#38BDF8");
        if ("Hóa đơn".equalsIgnoreCase(category)) return Color.parseColor("#A855F7");
        if ("Lương".equalsIgnoreCase(category)) return Color.parseColor("#10B981");
        return Color.parseColor("#64748B");
    }

    private int resolveCategoryIcon(String category) {
        if ("Mua sắm".equalsIgnoreCase(category)) return R.drawable.ic_shopping_bag_white;
        if ("Ăn uống".equalsIgnoreCase(category)) return R.drawable.ic_cat_shopping_cart_solid;
        if ("Cà phê".equalsIgnoreCase(category)) return R.drawable.ic_cat_cup_saucer;
        if ("Di chuyển".equalsIgnoreCase(category)) return R.drawable.ic_cat_bus;
        if ("Lương".equalsIgnoreCase(category)) return R.drawable.ic_cat_money_note;
        return R.drawable.ic_cat_more;
    }

    private String formatMoney(long amount) {
        return moneyFormatter.format(amount) + "đ";
    }

    private String formatShortDate(String isoDate) {
        if (isoDate == null || isoDate.length() < 10) return "";
        try {
            int m = Integer.parseInt(isoDate.substring(5, 7));
            int d = Integer.parseInt(isoDate.substring(8, 10));
            return d + " thg " + m;
        } catch (Exception e) {
            return isoDate;
        }
    }
}
