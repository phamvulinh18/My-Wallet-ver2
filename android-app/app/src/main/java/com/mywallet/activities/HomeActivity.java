package com.mywallet.activities;

import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.mywallet.R;
import com.mywallet.adapters.CalendarDayAdapter;
import com.mywallet.adapters.TransactionAdapter;
import com.mywallet.adapters.WeekDayAdapter;
import com.mywallet.databinding.ActivityHomeBinding;
import com.mywallet.models.CalendarDayModel;
import com.mywallet.models.TransactionModel;
import com.mywallet.models.WeekDayModel;
import com.mywallet.utils.AppToast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class HomeActivity extends AppCompatActivity {

    private ActivityHomeBinding binding;

    // Calendar & Navigation State
    private Calendar currentCalendar = Calendar.getInstance();
    private final Calendar todayCalendar = Calendar.getInstance();
    private Calendar monthCalendar = Calendar.getInstance();

    private final List<CalendarDayModel> calendarMonthDays = new ArrayList<>();
    private final List<WeekDayModel> weekDays = new ArrayList<>();
    private final Map<String, List<TransactionModel>> transactionsByDate = new HashMap<>();

    private CalendarDayAdapter calendarMonthAdapter;
    private WeekDayAdapter weekDayAdapter;
    private TransactionAdapter transactionAdapter;

    private final ActivityResultLauncher<Intent> cameraLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    refreshDateAndWeekUI();
                    AppToast.success(this, "Đã lưu giao dịch mới!");
                }
            }
    );

    private final SimpleDateFormat isoFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
    private boolean isDayMode = true;
    private final PathInterpolator liquidInterpolator = new PathInterpolator(0.22f, 1f, 0.36f, 1f);
    private float touchDownX, touchDownY;
    private long touchDownTime;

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
            float thresholdPx = 75f * getResources().getDisplayMetrics().density;

            if (dt < 500 && dx < -thresholdPx && Math.abs(dx) > Math.abs(dy) * 1.45f) {
                MotionEvent cancel = MotionEvent.obtain(ev);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
                binding.navAnalytics.performClick();
                return true;
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityHomeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Khởi tạo ngày thực tế hôm nay
        currentCalendar = Calendar.getInstance();
        todayCalendar.setTime(currentCalendar.getTime());
        monthCalendar.setTime(currentCalendar.getTime());
        monthCalendar.set(Calendar.DAY_OF_MONTH, 1);

        loadUserData();
        reloadTransactionsFromDb();
        com.mywallet.repositories.TransactionRepository.getInstance(this).syncWithServerAsync(fromServer -> {
            if (fromServer) {
                reloadTransactionsFromDb();
                refreshDateAndWeekUI();
                refreshMonthCalendarUI();
            }
        });
        setupWeekRecyclerView();
        setupMonthCalendarRecyclerView();
        setupListeners();

        // Khởi tạo mặc định ở chế độ Ngày
        setMode(true, false);
        refreshDateAndWeekUI();
        refreshMonthCalendarUI();
        binding.getRoot().post(() -> positionHomeNavPill(binding.navHome, false));
    }

    private void loadUserData() {
        com.mywallet.network.AuthSessionManager sm = com.mywallet.network.AuthSessionManager.getInstance(this);
        String authName = sm.getFullName();
        if (authName != null && !authName.trim().isEmpty()) {
            binding.tvUserName.setText(authName.trim());
            return;
        }
        SharedPreferences prefs = getSharedPreferences("my_wallet_prefs", MODE_PRIVATE);
        String savedName = prefs.getString("user_name", "Bạn");
        binding.tvUserName.setText(savedName);
    }

    private void reloadTransactionsFromDb() {
        transactionsByDate.clear();
        List<TransactionModel> all = com.mywallet.repositories.TransactionRepository.getInstance(this).getAllTransactions();
        for (TransactionModel tx : all) {
            List<TransactionModel> list = transactionsByDate.get(tx.getDate());
            if (list == null) {
                list = new ArrayList<>();
                transactionsByDate.put(tx.getDate(), list);
            }
            list.add(tx);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        reloadTransactionsFromDb();
        refreshDateAndWeekUI();
        refreshMonthCalendarUI();
        positionHomeNavPill(binding.navHome, false);
        binding.ivNavHome.setColorFilter(Color.parseColor("#60A5FA"));
        binding.ivNavAnalytics.setColorFilter(Color.parseColor("#9CA3AF"));
    }

    private void setupWeekRecyclerView() {
        binding.rvWeekDays.setLayoutManager(new GridLayoutManager(this, 7));
        weekDayAdapter = new WeekDayAdapter(weekDays, (item, position) -> {
            String[] parts = item.getFullDate().split("-");
            int year = Integer.parseInt(parts[0]);
            int month = Integer.parseInt(parts[1]) - 1;
            int day = Integer.parseInt(parts[2]);

            currentCalendar.set(year, month, day);
            refreshDateAndWeekUI();
        });
        binding.rvWeekDays.setAdapter(weekDayAdapter);
    }

    private void refreshDateAndWeekUI() {
        String currentDateStr = isoFormat.format(currentCalendar.getTime());
        int dayOfMonth = currentCalendar.get(Calendar.DAY_OF_MONTH);
        int month = currentCalendar.get(Calendar.MONTH) + 1;
        int year = currentCalendar.get(Calendar.YEAR);

        binding.tvCurrentDateDisplay.setText(String.format("%d thg %d, %d", dayOfMonth, month, year));

        Calendar weekStart = (Calendar) currentCalendar.clone();
        int dayOfWeek = weekStart.get(Calendar.DAY_OF_WEEK);
        int daysFromMonday = (dayOfWeek == Calendar.SUNDAY) ? 6 : (dayOfWeek - Calendar.MONDAY);
        weekStart.add(Calendar.DAY_OF_MONTH, -daysFromMonday);

        Calendar weekEnd = (Calendar) weekStart.clone();
        weekEnd.add(Calendar.DAY_OF_MONTH, 6);

        int startDay = weekStart.get(Calendar.DAY_OF_MONTH);
        int endDay = weekEnd.get(Calendar.DAY_OF_MONTH);
        int endMonth = weekEnd.get(Calendar.MONTH) + 1;
        int endYear = weekEnd.get(Calendar.YEAR);
        binding.tvWeekRangeText.setText(String.format("%d - %d thg %d, %d", startDay, endDay, endMonth, endYear));

        weekDays.clear();
        String[] dayNames = {"THỨ 2", "THỨ 3", "THỨ 4", "THỨ 5", "THỨ 6", "THỨ 7", "CN"};
        Calendar tempCal = (Calendar) weekStart.clone();

        for (int i = 0; i < 7; i++) {
            String dateStr = isoFormat.format(tempCal.getTime());
            boolean isSelected = dateStr.equals(currentDateStr);
            weekDays.add(new WeekDayModel(dayNames[i], tempCal.get(Calendar.DAY_OF_MONTH), dateStr, isSelected));
            tempCal.add(Calendar.DAY_OF_MONTH, 1);
        }
        weekDayAdapter.notifyDataSetChanged();

        List<TransactionModel> list = transactionsByDate.get(currentDateStr);
        if (list != null && !list.isEmpty()) {
            binding.rvTransactions.setVisibility(View.VISIBLE);
            binding.layoutEmptyState.setVisibility(View.GONE);

            transactionAdapter = new TransactionAdapter(list);
            binding.rvTransactions.setLayoutManager(new LinearLayoutManager(this));
            binding.rvTransactions.setAdapter(transactionAdapter);

            long totalExpense = 0;
            long totalIncome = 0;
            for (TransactionModel t : list) {
                if (t.getAmount() < 0) totalExpense += Math.abs(t.getAmount());
                else totalIncome += t.getAmount();
            }
            com.mywallet.utils.MoneyAnimator.animateAmount(binding.tvTotalExpense, totalExpense, "", "đ", 400);
            com.mywallet.utils.MoneyAnimator.animateAmount(binding.tvTotalIncome, totalIncome, "", "đ", 400);
        } else {
            binding.rvTransactions.setVisibility(View.GONE);
            binding.layoutEmptyState.setVisibility(View.VISIBLE);
            com.mywallet.utils.MoneyAnimator.animateAmount(binding.tvTotalExpense, 0L, "", "đ", 400);
            com.mywallet.utils.MoneyAnimator.animateAmount(binding.tvTotalIncome, 0L, "", "đ", 400);
        }
    }

    private void setupMonthCalendarRecyclerView() {
        binding.rvCalendarDates.setLayoutManager(new GridLayoutManager(this, 7));
        calendarMonthAdapter = new CalendarDayAdapter(calendarMonthDays, day -> {
            if (day.getDay() > 0) {
                int selMonth = monthCalendar.get(Calendar.MONTH);
                int selYear = monthCalendar.get(Calendar.YEAR);
                currentCalendar.set(selYear, selMonth, day.getDay());

                setMode(true);
                refreshDateAndWeekUI();
                AppToast.info(this, String.format("Đã chọn ngày %d/%d", day.getDay(), selMonth + 1));
            }
        });
        binding.rvCalendarDates.setAdapter(calendarMonthAdapter);
    }

    /**
     * Cập nhật số tháng watermark đằng sau và tính toán lại toàn bộ lưới ngày trong tháng
     */
    private void refreshMonthCalendarUI() {
        int monthNum = monthCalendar.get(Calendar.MONTH) + 1; // 1 to 12
        int yearNum = monthCalendar.get(Calendar.YEAR);

        // 1. Cập nhật số watermark bo tròn to đằng sau (100% VectorDrawable chuẩn Apple bo tròn)
        int resId = getResources().getIdentifier("wm_month_" + monthNum, "drawable", getPackageName());
        if (resId != 0) {
            binding.ivMonthWatermark.setImageResource(resId);
        }

        // 2. Tính toán ngày bắt đầu tháng (Monday = 0, Tuesday = 1, ... Sunday = 6)
        Calendar firstDay = (Calendar) monthCalendar.clone();
        firstDay.set(Calendar.DAY_OF_MONTH, 1);
        int dayOfWeek = firstDay.get(Calendar.DAY_OF_WEEK); // 1 = Sunday, 2 = Monday, ...
        int emptyCells = (dayOfWeek == Calendar.SUNDAY) ? 6 : (dayOfWeek - Calendar.MONDAY);

        int maxDays = monthCalendar.getActualMaximum(Calendar.DAY_OF_MONTH);

        calendarMonthDays.clear();

        // Ô trống trước ngày 1
        for (int i = 0; i < emptyCells; i++) {
            calendarMonthDays.add(new CalendarDayModel(0, false, false, false, false, false));
        }

        // Các ngày trong tháng
        for (int d = 1; d <= maxDays; d++) {
            String checkDate = String.format("%04d-%02d-%02d", yearNum, monthNum, d);
            boolean hasTrans = transactionsByDate.containsKey(checkDate);
            boolean isToday = (monthNum == 11 && d == 23 && yearNum == 2026);
            boolean isFuture = (monthNum == 11 && d > 23 && yearNum == 2026) || (monthNum > 11 && yearNum >= 2026);

            calendarMonthDays.add(new CalendarDayModel(d, true, isToday, isToday, hasTrans, isFuture));
        }

        // Lấp đầy cho chẵn lưới 35 hoặc 42 ô
        int totalCells = (calendarMonthDays.size() > 35) ? 42 : 35;
        while (calendarMonthDays.size() < totalCells) {
            calendarMonthDays.add(new CalendarDayModel(0, false, false, false, false, false));
        }

        calendarMonthAdapter.notifyDataSetChanged();
    }

    private void setMode(boolean dayMode) {
        setMode(dayMode, true);
    }

    private void setMode(boolean dayMode, boolean animate) {
        boolean changed = (isDayMode != dayMode);
        isDayMode = dayMode;

        binding.btnToggleDay.setBackground(null);
        binding.btnToggleMonth.setBackground(null);
        binding.btnToggleDay.setTextColor(dayMode ? Color.WHITE : Color.parseColor("#1E293B"));
        binding.btnToggleMonth.setTextColor(dayMode ? Color.parseColor("#1E293B") : Color.WHITE);

        View targetPill = dayMode ? binding.btnToggleDay : binding.btnToggleMonth;
        slideDayMonthIndicator(targetPill, animate);

        View incoming = dayMode ? binding.layoutDayContainer : binding.layoutMonthContainer;
        View outgoing = dayMode ? binding.layoutMonthContainer : binding.layoutDayContainer;

        if (!animate || !changed) {
            incoming.setVisibility(View.VISIBLE);
            incoming.setTranslationX(0f);
            incoming.setAlpha(1f);
            outgoing.setVisibility(View.GONE);
            return;
        }

        int dir = dayMode ? -1 : 1;
        float dist = 36f * getResources().getDisplayMetrics().density;
        outgoing.setVisibility(View.GONE);
        incoming.setVisibility(View.VISIBLE);
        incoming.setTranslationX(dir * dist);
        incoming.setAlpha(0.35f);
        incoming.animate()
                .translationX(0f)
                .alpha(1f)
                .setDuration(300)
                .setInterpolator(liquidInterpolator)
                .start();
    }

    private void slideDayMonthIndicator(View target, boolean animate) {
        View indicator = binding.viewDayMonthIndicator;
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
            int startW = indicator.getWidth() > 0 ? indicator.getWidth() : targetWidth;
            float startX = indicator.getTranslationX();
            ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
            va.setDuration(300);
            va.setInterpolator(liquidInterpolator);
            va.addUpdateListener(a -> {
                float f = (float) a.getAnimatedValue();
                ViewGroup.LayoutParams lp = indicator.getLayoutParams();
                lp.width = Math.round(startW + (targetWidth - startW) * f);
                indicator.setLayoutParams(lp);
                indicator.setTranslationX(startX + (targetX - startX) * f);
            });
            va.start();
        });
    }

    private void positionHomeNavPill(View targetTab, boolean animate) {
        View pill = binding.viewHomeNavPill;
        if (pill == null || targetTab == null) return;
        targetTab.post(() -> {
            int centerX = targetTab.getLeft() + targetTab.getWidth() / 2;
            float targetX = centerX - pill.getWidth() / 2f;
            if (!animate) {
                pill.setTranslationX(targetX);
            } else {
                pill.animate()
                        .translationX(targetX)
                        .setDuration(220)
                        .setInterpolator(liquidInterpolator)
                        .start();
            }
        });
    }

    private void setupListeners() {
        // FAB thêm nhanh giao dịch -> Mở giao diện Camera chuyên nghiệp
        binding.btnQuickAddTransaction.setOnClickListener(v -> {
            Intent intent = new Intent(this, CameraActivity.class);
            intent.putExtra(CameraActivity.EXTRA_MODE, CameraActivity.MODE_TRANSACTION);
            cameraLauncher.launch(intent);
        });

        // Toggle Ngày / Tháng
        binding.btnToggleDay.setOnClickListener(v -> {
            setMode(true);
            refreshDateAndWeekUI();
            AppToast.info(this, "Chế độ xem theo Ngày");
        });

        binding.btnToggleMonth.setOnClickListener(v -> {
            setMode(false);
            refreshMonthCalendarUI();
            AppToast.info(this, "Chế độ xem theo Tháng (Lịch)");
        });

        // 1. Mũi tên TRÊN (trong chế độ Ngày): lướt ngày tiếp theo / trước (+/- 1 ngày)
        binding.btnPrevDay.setOnClickListener(v -> {
            currentCalendar.add(Calendar.DAY_OF_MONTH, -1);
            refreshDateAndWeekUI();
        });

        binding.btnNextDay.setOnClickListener(v -> {
            currentCalendar.add(Calendar.DAY_OF_MONTH, 1);
            refreshDateAndWeekUI();
        });

        // Nút hoàn tác (quay lại ngày hôm nay)
        binding.btnResetToday.setOnClickListener(v -> {
            currentCalendar = (Calendar) todayCalendar.clone();
            refreshDateAndWeekUI();
            AppToast.info(this, "Đã quay về ngày hiện tại!");
        });

        // 2. Mũi tên DƯỚI (trong chế độ Ngày): giữ nguyên thứ đã chọn, lướt tuần (+/- 1 tuần)
        binding.btnPrevWeek.setOnClickListener(v -> {
            currentCalendar.add(Calendar.WEEK_OF_YEAR, -1);
            refreshDateAndWeekUI();
        });

        binding.btnNextWeek.setOnClickListener(v -> {
            currentCalendar.add(Calendar.WEEK_OF_YEAR, 1);
            refreshDateAndWeekUI();
        });

        // 3. MŨI TÊN TRONG LỊCH THÁNG: Next hoặc Lùi về tháng tiếp theo / trước, đổi số đằng sau
        binding.btnPrevMonth.setOnClickListener(v -> {
            monthCalendar.add(Calendar.MONTH, -1);
            refreshMonthCalendarUI();
            int m = monthCalendar.get(Calendar.MONTH) + 1;
            int y = monthCalendar.get(Calendar.YEAR);
            AppToast.info(this, String.format("Tháng %d năm %d", m, y));
        });

        binding.btnNextMonth.setOnClickListener(v -> {
            monthCalendar.add(Calendar.MONTH, 1);
            refreshMonthCalendarUI();
            int m = monthCalendar.get(Calendar.MONTH) + 1;
            int y = monthCalendar.get(Calendar.YEAR);
            AppToast.info(this, String.format("Tháng %d năm %d", m, y));
        });

        // Account selectors
        binding.btnAccountAll.setOnClickListener(v -> AppToast.info(this, "Đang lọc: Tất cả ví"));
        binding.btnAccountWallet.setOnClickListener(v -> AppToast.info(this, "Đang lọc: Ví tiền mặt"));
        binding.btnAccountBank.setOnClickListener(v -> AppToast.info(this, "Đang lọc: Tài khoản Ngân hàng"));

        // Search & More
        binding.btnHomeSearch.setOnClickListener(v -> {
            android.content.Intent intent = new android.content.Intent(this, TransactionBrowseActivity.class);
            startActivity(intent);
        });
        binding.btnHomeMore.setOnClickListener(v -> AppToast.info(this, "Tùy chọn bổ sung"));

        // Bottom Navigation Bar (Fluid Water Glide Transition)
        binding.navAnalytics.setOnClickListener(v -> {
            positionHomeNavPill(binding.navAnalytics, true);
            binding.ivNavHome.setColorFilter(Color.parseColor("#9CA3AF"));
            binding.ivNavAnalytics.setColorFilter(Color.parseColor("#60A5FA"));
            Intent intent = new Intent(this, AnalyticsActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            startActivity(intent);
            overridePendingTransition(R.anim.tab_slide_in_right, R.anim.tab_slide_out_left);
        });
        binding.navReceipt.setOnClickListener(v -> {
            positionHomeNavPill(binding.navReceipt, true);
            startActivity(new Intent(this, TransactionBrowseActivity.class));
            overridePendingTransition(R.anim.tab_slide_in_right, R.anim.tab_slide_out_left);
        });
        binding.navCard.setOnClickListener(v -> AppToast.info(this, "Quản lý Ví & Thẻ đang đồng bộ"));
        binding.navProfile.setOnClickListener(v -> showProfileAccountDialog());
    }

    private void showProfileAccountDialog() {
        com.mywallet.network.AuthSessionManager sm = com.mywallet.network.AuthSessionManager.getInstance(this);
        int txCount = com.mywallet.repositories.TransactionRepository.getInstance(this).getAllTransactions().size();
        String title = sm.isLoggedIn() ? sm.getFullName() + " (@" + sm.getUsername() + ")" : "Chế độ khách";
        String msg = (sm.isLoggedIn() ? "Email: " + sm.getEmail() + "\n" : "")
                + "Tiền tệ: " + sm.getDefaultCurrency() + "\n"
                + "Giao dịch trong DB: " + txCount;

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(msg)
                .setPositiveButton("Đồng bộ MySQL", (d, w) -> {
                    com.mywallet.repositories.TransactionRepository.getInstance(this).syncWithServerAsync(ok -> {
                        reloadTransactionsFromDb();
                        refreshDateAndWeekUI();
                        refreshMonthCalendarUI();
                        if (ok) AppToast.success(this, "Đã đồng bộ dữ liệu với MySQL!");
                        else AppToast.info(this, "Đang dùng dữ liệu SQLite ngoại tuyến");
                    });
                })
                .setNegativeButton("Đăng xuất", (d, w) -> {
                    sm.clearSession();
                    com.mywallet.repositories.TransactionRepository.getInstance(this).reloadForCurrentUser();
                    Intent i = new Intent(this, AuthActivity.class);
                    i.putExtra("force_auth", true);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(i);
                    finish();
                })
                .setNeutralButton("Đóng", null)
                .show();
    }
}
