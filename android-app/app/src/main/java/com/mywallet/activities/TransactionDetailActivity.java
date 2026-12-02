package com.mywallet.activities;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.mywallet.R;
import com.mywallet.databinding.ActivityTransactionDetailBinding;

public class TransactionDetailActivity extends AppCompatActivity {

    public static final String EXTRA_AMOUNT = "extra_amount";
    public static final String EXTRA_CATEGORY = "extra_category";
    public static final String EXTRA_WALLET = "extra_wallet";
    public static final String EXTRA_DATETIME = "extra_datetime";
    public static final String EXTRA_NOTE = "extra_note";
    public static final String EXTRA_IMAGE_RES = "extra_image_res";
    public static final String EXTRA_IMAGE_URI = "extra_image_uri";
    public static final String EXTRA_BG_COLOR = "extra_bg_color";
    public static final String EXTRA_COUNTER = "extra_counter";

    public static void start(Context context, String amount, String category, String wallet,
                             String dateTime, String note, int imageRes, int bgColor, String counter) {
        startWithPhotoUri(context, amount, category, wallet, dateTime, note, null, imageRes, bgColor, counter);
    }

    public static void startWithPhotoUri(Context context, String amount, String category, String wallet,
                                         String dateTime, String note, String photoUri,
                                         int imageRes, int bgColor, String counter) {
        Intent intent = new Intent(context, TransactionDetailActivity.class);
        intent.putExtra(EXTRA_AMOUNT, amount);
        intent.putExtra(EXTRA_CATEGORY, category);
        intent.putExtra(EXTRA_WALLET, wallet);
        intent.putExtra(EXTRA_DATETIME, dateTime);
        intent.putExtra(EXTRA_NOTE, note);
        if (photoUri != null && !photoUri.isEmpty()) {
            intent.putExtra(EXTRA_IMAGE_URI, photoUri);
        }
        intent.putExtra(EXTRA_IMAGE_RES, imageRes);
        intent.putExtra(EXTRA_BG_COLOR, bgColor);
        intent.putExtra(EXTRA_COUNTER, counter);
        context.startActivity(intent);
    }

    private ActivityTransactionDetailBinding binding;
    private String currentNote = "";
    private String currentAccount = "Wallet";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityTransactionDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Read intent data
        String amount = getIntent().getStringExtra(EXTRA_AMOUNT);
        String category = getIntent().getStringExtra(EXTRA_CATEGORY);
        String wallet = getIntent().getStringExtra(EXTRA_WALLET);
        String dateTime = getIntent().getStringExtra(EXTRA_DATETIME);
        String note = getIntent().getStringExtra(EXTRA_NOTE);
        String imageUriStr = getIntent().getStringExtra(EXTRA_IMAGE_URI);
        int imageRes = getIntent().getIntExtra(EXTRA_IMAGE_RES, 0);
        int bgColor = getIntent().getIntExtra(EXTRA_BG_COLOR, 0);
        String counter = getIntent().getStringExtra(EXTRA_COUNTER);

        // Populate views
        if (amount != null && !amount.isEmpty()) {
            binding.tvDetailAmount.setText(amount);
        } else {
            binding.tvDetailAmount.setText("- 80,000đ");
        }

        if (category != null && !category.isEmpty()) {
            applyCategory(category);
        } else {
            applyCategory("Mua sắm");
        }

        if (wallet != null && !wallet.isEmpty()) {
            applyAccount(wallet);
        } else {
            applyAccount("Wallet");
        }

        if (dateTime != null && !dateTime.isEmpty()) {
            binding.tvDetailDatetime.setText(dateTime);
        }

        if (note != null && !note.isEmpty() && !"Thêm ghi chú...".equals(note)) {
            currentNote = note;
            binding.tvDetailNote.setText(note);
            binding.tvDetailNote.setTextColor(Color.parseColor("#0F172A"));
        } else {
            currentNote = "";
            binding.tvDetailNote.setText("Thêm ghi chú...");
            binding.tvDetailNote.setTextColor(Color.parseColor("#64748B"));
        }

        if (counter != null && !counter.isEmpty()) {
            binding.tvDetailCounter.setText(counter);
        }

        // Handle Image vs Fallback Color
        if (imageUriStr != null && !imageUriStr.isEmpty()) {
            binding.ivDetailPhoto.setVisibility(View.VISIBLE);
            binding.flDetailColorBg.setVisibility(View.GONE);
            binding.ivDetailPhoto.setImageURI(android.net.Uri.parse(imageUriStr));
        } else if (imageRes != 0) {
            binding.ivDetailPhoto.setVisibility(View.VISIBLE);
            binding.flDetailColorBg.setVisibility(View.GONE);
            binding.ivDetailPhoto.setImageResource(imageRes);
        } else if (bgColor != 0) {
            binding.ivDetailPhoto.setVisibility(View.GONE);
            binding.flDetailColorBg.setVisibility(View.VISIBLE);
            binding.flDetailColorBg.setBackgroundColor(bgColor);
        } else {
            binding.ivDetailPhoto.setVisibility(View.GONE);
            binding.flDetailColorBg.setVisibility(View.VISIBLE);
            binding.flDetailColorBg.setBackgroundColor(Color.parseColor("#3B82F6"));
        }

        // Navigation click listeners
        binding.btnDetailClose.setOnClickListener(v -> finish());
        binding.btnDetailOptions.setOnClickListener(v ->
                Toast.makeText(this, "Tùy chọn giao dịch", Toast.LENGTH_SHORT).show()
        );

        // Left pill: Chọn danh mục
        binding.layoutDetailCategoryPill.setOnClickListener(v -> showCategoryPickerSheet());

        // Right pill: Chọn tài khoản (Wallet / Bank)
        binding.layoutDetailWalletPill.setOnClickListener(v -> showAccountPickerSheet());

        // Note / Amount click -> Allow user to input note
        binding.tvDetailNote.setOnClickListener(v -> showEditNoteDialog());
        binding.layoutDetailAmountGlass.setOnClickListener(v -> showEditNoteDialog());
    }

    private void applyCategory(String categoryName) {
        binding.tvDetailCategory.setText(categoryName);
        int color;
        int iconRes;

        switch (categoryName) {
            case "Ăn uống":
                color = Color.parseColor("#15803D");
                iconRes = R.drawable.ic_cart;
                break;
            case "Di chuyển":
                color = Color.parseColor("#0284C7");
                iconRes = R.drawable.ic_cat_bus;
                break;
            case "Cà phê":
                color = Color.parseColor("#78350F");
                iconRes = R.drawable.ic_cat_coffee;
                break;
            case "Giải trí":
                color = Color.parseColor("#7C3AED");
                iconRes = R.drawable.ic_cat_game;
                break;
            case "Sức khỏe":
                color = Color.parseColor("#DC2626");
                iconRes = R.drawable.ic_cat_heart;
                break;
            case "Giáo dục":
                color = Color.parseColor("#D97706");
                iconRes = R.drawable.ic_cat_book;
                break;
            case "Lương":
                color = Color.parseColor("#059669");
                iconRes = R.drawable.ic_cat_salary;
                break;
            case "Quà tặng":
                color = Color.parseColor("#DB2777");
                iconRes = R.drawable.ic_cat_gift;
                break;
            case "Thưởng":
                color = Color.parseColor("#D97706");
                iconRes = R.drawable.ic_sparkle;
                break;
            case "Khác":
                color = Color.parseColor("#475569");
                iconRes = R.drawable.ic_cat_more;
                break;
            case "Mua sắm":
            default:
                color = Color.parseColor("#9D174D");
                iconRes = R.drawable.ic_shopping_bag_white;
                break;
        }

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(30f);
        bg.setColor(color);
        binding.layoutDetailCategoryPill.setBackground(bg);
        binding.ivDetailCatIcon.setImageResource(iconRes);
    }

    private void applyAccount(String accountName) {
        currentAccount = accountName;
        binding.tvDetailWallet.setText(accountName);

        int color = "Bank".equalsIgnoreCase(accountName)
                ? Color.parseColor("#0369A1")
                : Color.parseColor("#166534");

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(30f);
        bg.setColor(color);
        binding.layoutDetailWalletPill.setBackground(bg);
    }

    private void showCategoryPickerSheet() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View sheetView = LayoutInflater.from(this).inflate(R.layout.dialog_category_picker, null);
        dialog.setContentView(sheetView);
        if (dialog.getWindow() != null) {
            View bs = dialog.getWindow().findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bs != null) bs.setBackgroundResource(android.R.color.transparent);
        }

        // Close button inside sheet
        sheetView.findViewById(R.id.btn_sheet_close).setOnClickListener(v -> dialog.dismiss());

        // Segmented toggle & layout views
        TextView btnTabExpense = sheetView.findViewById(R.id.btn_tab_expense);
        TextView btnTabIncome = sheetView.findViewById(R.id.btn_tab_income);
        View layoutExpense = sheetView.findViewById(R.id.layout_expense_categories);
        View layoutIncome = sheetView.findViewById(R.id.layout_income_categories);

        btnTabExpense.setOnClickListener(v -> {
            btnTabExpense.setBackgroundResource(R.drawable.bg_toggle_segment_active_light);
            btnTabExpense.setTextColor(Color.parseColor("#0F172A"));
            btnTabIncome.setBackground(null);
            btnTabIncome.setTextColor(Color.parseColor("#64748B"));
            if (layoutExpense != null) layoutExpense.setVisibility(View.VISIBLE);
            if (layoutIncome != null) layoutIncome.setVisibility(View.GONE);
        });

        btnTabIncome.setOnClickListener(v -> {
            btnTabIncome.setBackgroundResource(R.drawable.bg_toggle_segment_active_light);
            btnTabIncome.setTextColor(Color.parseColor("#0F172A"));
            btnTabExpense.setBackground(null);
            btnTabExpense.setTextColor(Color.parseColor("#64748B"));
            if (layoutExpense != null) layoutExpense.setVisibility(View.GONE);
            if (layoutIncome != null) layoutIncome.setVisibility(View.VISIBLE);
        });

        // 8 Expense Categories click handlers
        setupCategoryClick(dialog, sheetView, R.id.cat_item_food, "Ăn uống");
        setupCategoryClick(dialog, sheetView, R.id.cat_item_shopping, "Mua sắm");
        setupCategoryClick(dialog, sheetView, R.id.cat_item_transport, "Di chuyển");
        setupCategoryClick(dialog, sheetView, R.id.cat_item_coffee, "Cà phê");
        setupCategoryClick(dialog, sheetView, R.id.cat_item_entertainment, "Giải trí");
        setupCategoryClick(dialog, sheetView, R.id.cat_item_health, "Sức khỏe");
        setupCategoryClick(dialog, sheetView, R.id.cat_item_education, "Giáo dục");
        setupCategoryClick(dialog, sheetView, R.id.cat_item_other, "Khác");

        // Income Categories click handlers (Lương, Quà tặng, Thưởng, Khác)
        setupCategoryClick(dialog, sheetView, R.id.cat_item_salary, "Lương");
        setupCategoryClick(dialog, sheetView, R.id.cat_item_gift, "Quà tặng");
        setupCategoryClick(dialog, sheetView, R.id.cat_item_bonus, "Thưởng");
        setupCategoryClick(dialog, sheetView, R.id.cat_item_income_other, "Khác");

        dialog.show();
    }

    private void setupCategoryClick(BottomSheetDialog dialog, View parent, int viewId, String categoryName) {
        View view = parent.findViewById(viewId);
        if (view != null) {
            view.setOnClickListener(v -> {
                applyCategory(categoryName);
                dialog.dismiss();
                Toast.makeText(this, "Đã chọn: " + categoryName, Toast.LENGTH_SHORT).show();
            });
        }
    }

    private void showAccountPickerSheet() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View sheetView = LayoutInflater.from(this).inflate(R.layout.dialog_account_picker, null);
        dialog.setContentView(sheetView);
        if (dialog.getWindow() != null) {
            View bs = dialog.getWindow().findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bs != null) bs.setBackgroundResource(android.R.color.transparent);
        }

        // Close button inside sheet
        sheetView.findViewById(R.id.btn_account_sheet_close).setOnClickListener(v -> dialog.dismiss());

        View itemWallet = sheetView.findViewById(R.id.item_account_wallet);
        View itemBank = sheetView.findViewById(R.id.item_account_bank);
        ImageView ivCheckWallet = sheetView.findViewById(R.id.iv_check_wallet);
        ImageView ivCheckBank = sheetView.findViewById(R.id.iv_check_bank);

        // Highlight currently selected account
        boolean isBank = "Bank".equalsIgnoreCase(currentAccount);
        if (isBank) {
            itemBank.setBackgroundResource(R.drawable.bg_item_account_selected);
            ivCheckBank.setVisibility(View.VISIBLE);
            itemWallet.setBackgroundResource(R.drawable.bg_item_account_unselected);
            ivCheckWallet.setVisibility(View.GONE);
        } else {
            itemWallet.setBackgroundResource(R.drawable.bg_item_account_selected);
            ivCheckWallet.setVisibility(View.VISIBLE);
            itemBank.setBackgroundResource(R.drawable.bg_item_account_unselected);
            ivCheckBank.setVisibility(View.GONE);
        }

        itemWallet.setOnClickListener(v -> {
            applyAccount("Wallet");
            dialog.dismiss();
            Toast.makeText(this, "Đã chọn: Wallet", Toast.LENGTH_SHORT).show();
        });

        itemBank.setOnClickListener(v -> {
            applyAccount("Bank");
            dialog.dismiss();
            Toast.makeText(this, "Đã chọn: Bank", Toast.LENGTH_SHORT).show();
        });

        dialog.show();
    }

    private void showEditNoteDialog() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_edit_note, null);
        dialog.setContentView(dialogView);
        if (dialog.getWindow() != null) {
            View bs = dialog.getWindow().findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bs != null) bs.setBackgroundResource(android.R.color.transparent);
        }

        EditText etNote = dialogView.findViewById(R.id.et_note_input);
        Button btnCancel = dialogView.findViewById(R.id.btn_cancel_note);
        Button btnSave = dialogView.findViewById(R.id.btn_save_note);

        if (!currentNote.isEmpty()) {
            etNote.setText(currentNote);
            etNote.setSelection(currentNote.length());
        }

        etNote.requestFocus();
        etNote.postDelayed(() -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(etNote, InputMethodManager.SHOW_IMPLICIT);
            }
        }, 200);

        btnCancel.setOnClickListener(v -> dialog.dismiss());

        btnSave.setOnClickListener(v -> {
            String newNote = etNote.getText().toString().trim();
            if (!newNote.isEmpty()) {
                currentNote = newNote;
                binding.tvDetailNote.setText(newNote);
                binding.tvDetailNote.setTextColor(Color.parseColor("#0F172A"));
                Toast.makeText(this, "Đã lưu ghi chú", Toast.LENGTH_SHORT).show();
            } else {
                currentNote = "";
                binding.tvDetailNote.setText("Thêm ghi chú...");
                binding.tvDetailNote.setTextColor(Color.parseColor("#64748B"));
            }
            dialog.dismiss();
        });

        dialog.show();
    }
}
