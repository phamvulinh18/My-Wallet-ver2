package com.mywallet.activities;

import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.StaggeredGridLayoutManager;

import com.mywallet.R;
import com.mywallet.adapters.BrowseTransactionAdapter;
import com.mywallet.databinding.ActivityTransactionBrowseBinding;
import com.mywallet.models.BrowseCardModel;
import com.mywallet.utils.AppToast;

import java.util.ArrayList;
import java.util.List;

public class TransactionBrowseActivity extends AppCompatActivity {

    private ActivityTransactionBrowseBinding binding;
    private BrowseTransactionAdapter adapter;
    private final List<BrowseCardModel> cardList = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityTransactionBrowseBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        setupListeners();
        setupRecyclerView();
    }

    private void setupListeners() {
        binding.btnClose.setOnClickListener(v -> finish());

        // Toggle Liquid Glass Time Filter Overlay
        binding.pillFilterTime.setOnClickListener(v -> {
            binding.layoutTimeFilterOverlay.setVisibility(View.VISIBLE);
        });

        // Click outside closes overlay
        binding.viewDismissBackdrop.setOnClickListener(v -> {
            binding.layoutTimeFilterOverlay.setVisibility(View.GONE);
        });

        // Setup filter choices
        binding.menuTimeAll.setOnClickListener(v -> selectTimeFilter("Tất cả", binding.ivCheckAll));
        binding.menuTimeToday.setOnClickListener(v -> selectTimeFilter("Hôm nay", binding.ivCheckToday));
        binding.menuTime7Days.setOnClickListener(v -> selectTimeFilter("7 ngày qua", binding.ivCheck7Days));
        binding.menuTimeThisMonth.setOnClickListener(v -> selectTimeFilter("Tháng này", binding.ivCheckThisMonth));
        binding.menuTimePrevMonth.setOnClickListener(v -> selectTimeFilter("Tháng trước", binding.ivCheckPrevMonth));
        binding.menuTimeThisYear.setOnClickListener(v -> selectTimeFilter("Năm nay", binding.ivCheckThisYear));
    }

    private void selectTimeFilter(String label, ImageView activeCheck) {
        binding.layoutTimeFilterOverlay.setVisibility(View.GONE);

        // Update pill text
        if ("Tất cả".equals(label)) {
            binding.tvFilterTime.setText("Thời gian");
        } else {
            binding.tvFilterTime.setText(label);
        }

        // Hide all checkmarks
        binding.ivCheckAll.setVisibility(View.INVISIBLE);
        binding.ivCheckToday.setVisibility(View.INVISIBLE);
        binding.ivCheck7Days.setVisibility(View.INVISIBLE);
        binding.ivCheckThisMonth.setVisibility(View.INVISIBLE);
        binding.ivCheckPrevMonth.setVisibility(View.INVISIBLE);
        binding.ivCheckThisYear.setVisibility(View.INVISIBLE);

        // Show active checkmark
        if (activeCheck != null) {
            activeCheck.setVisibility(View.VISIBLE);
        }

        loadRealTransactions(label);
    }

    private void setupRecyclerView() {
        StaggeredGridLayoutManager layoutManager = new StaggeredGridLayoutManager(2,
                StaggeredGridLayoutManager.VERTICAL);
        binding.rvBrowseCards.setLayoutManager(layoutManager);

        adapter = new BrowseTransactionAdapter(this, cardList);
        binding.rvBrowseCards.setAdapter(adapter);
        loadRealTransactions("Tất cả");
    }

    private void loadRealTransactions(String timeFilter) {
        cardList.clear();
        java.text.SimpleDateFormat iso = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US);
        java.util.Calendar now = java.util.Calendar.getInstance();
        String todayStr = iso.format(now.getTime());

        String startDate = "0000-01-01";
        String endDate = "9999-12-31";
        if ("Hôm nay".equals(timeFilter)) {
            startDate = todayStr;
            endDate = todayStr;
        } else if ("7 ngày qua".equals(timeFilter)) {
            java.util.Calendar c = (java.util.Calendar) now.clone();
            c.add(java.util.Calendar.DAY_OF_MONTH, -6);
            startDate = iso.format(c.getTime());
            endDate = todayStr;
        } else if ("Tháng này".equals(timeFilter)) {
            java.util.Calendar c = (java.util.Calendar) now.clone();
            c.set(java.util.Calendar.DAY_OF_MONTH, 1);
            startDate = iso.format(c.getTime());
        } else if ("Tháng trước".equals(timeFilter)) {
            java.util.Calendar c = (java.util.Calendar) now.clone();
            c.add(java.util.Calendar.MONTH, -1);
            c.set(java.util.Calendar.DAY_OF_MONTH, 1);
            startDate = iso.format(c.getTime());
            java.util.Calendar e = (java.util.Calendar) c.clone();
            e.set(java.util.Calendar.DAY_OF_MONTH, e.getActualMaximum(java.util.Calendar.DAY_OF_MONTH));
            endDate = iso.format(e.getTime());
        } else if ("Năm nay".equals(timeFilter)) {
            int y = now.get(java.util.Calendar.YEAR);
            startDate = y + "-01-01";
            endDate = y + "-12-31";
        }

        java.text.DecimalFormat fmt = new java.text.DecimalFormat("#,###");
        List<com.mywallet.models.TransactionModel> list =
                com.mywallet.repositories.TransactionRepository.getInstance(this).filterTransactions(startDate, endDate, "ALL");

        for (com.mywallet.models.TransactionModel tx : list) {
            long amt = tx.getAmount();
            String amtText = (amt < 0 ? "-" : "+") + fmt.format(Math.abs(amt)) + "đ";
            String shortDate = formatShortDate(tx.getDate());
            boolean hasPhoto = tx.getPhotoUri() != null && !tx.getPhotoUri().isEmpty();
            int cardHeight = hasPhoto ? 240 : 190;
            cardList.add(new BrowseCardModel(
                    tx.getId(),
                    amtText,
                    shortDate,
                    tx.getCategory(),
                    "#3B82F6",
                    0,
                    tx.getIconBgColor(),
                    tx.getIconRes(),
                    cardHeight,
                    tx.getPhotoUri(),
                    tx.getWallet(),
                    tx.getTime()
            ));
        }

        adapter.notifyDataSetChanged();
    }

    private String formatShortDate(String iso) {
        if (iso == null || iso.length() < 10) return "";
        try {
            int m = Integer.parseInt(iso.substring(5, 7));
            int d = Integer.parseInt(iso.substring(8, 10));
            return d + " thg " + m;
        } catch (Exception e) {
            return iso;
        }
    }
}
