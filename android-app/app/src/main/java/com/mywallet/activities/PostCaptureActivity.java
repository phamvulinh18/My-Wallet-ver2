package com.mywallet.activities;

import android.app.DatePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.Selection;
import android.text.TextWatcher;
import android.text.method.DigitsKeyListener;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.mywallet.R;
import com.mywallet.databinding.ActivityPostCaptureBinding;
import com.mywallet.utils.AppToast;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public class PostCaptureActivity extends AppCompatActivity {

    public static final String EXTRA_IMAGE_URI = "extra_image_uri";
    public static final String EXTRA_IS_NO_PHOTO = "extra_is_no_photo";

    private ActivityPostCaptureBinding binding;
    private Uri imageUri;
    private boolean isNoPhoto = false;
    private boolean isExpense = true;
    private double amountValue = 0;
    private String currentNote = "";
    private String currentCategory = "Ăn uống";
    private int currentCategoryIcon = R.drawable.ic_cart;
    private int currentCategoryColor = Color.parseColor("#15803D");
    private String currentAccount = "Wallet";
    private int currentAccountColor = Color.parseColor("#166534");
    private final Calendar selectedDate = Calendar.getInstance();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityPostCaptureBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        String uriStr = getIntent().getStringExtra(EXTRA_IMAGE_URI);
        boolean noPhotoExtra = getIntent().getBooleanExtra(EXTRA_IS_NO_PHOTO, false);
        if (uriStr != null) {
            imageUri = Uri.parse(uriStr);
            binding.ivCapturedPhoto.setImageURI(imageUri);
            isNoPhoto = false;
        } else {
            isNoPhoto = true;
        }
        if (noPhotoExtra) {
            isNoPhoto = true;
        }

        setupUI();
        setupListeners();
    }

    private void setupUI() {
        setExpenseMode(true);
        updateAccountUI("Wallet", Color.parseColor("#166534"));
        updateDateUI();
        updatePhotoDisplayMode();
    }

    private void updatePhotoDisplayMode() {
        if (isNoPhoto) {
            binding.ivCapturedPhoto.setVisibility(View.GONE);
            binding.btnClosePhoto.setVisibility(View.GONE);
            binding.viewCardGradient.setVisibility(View.VISIBLE);
            binding.layoutNoPhotoHeader.setVisibility(View.VISIBLE);
            updateNoPhotoCardBackground(currentCategoryColor);
        } else {
            binding.ivCapturedPhoto.setVisibility(View.VISIBLE);
            binding.btnClosePhoto.setVisibility(View.VISIBLE);
            binding.viewCardGradient.setVisibility(View.GONE);
            binding.layoutNoPhotoHeader.setVisibility(View.GONE);
            binding.cardCapturedPhoto.setCardBackgroundColor(Color.parseColor("#121316"));
        }
    }

    private void updateNoPhotoCardBackground(int rootColor) {
        int startColor = brightenColor(rootColor, 1.55f);
        int endColor = darkenColor(rootColor, 0.60f);
        GradientDrawable gradient = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{startColor, endColor});
        gradient.setCornerRadius(dpToPx(40));
        binding.viewCardGradient.setBackground(gradient);

        binding.ivBigCatIcon.setImageResource(currentCategoryIcon);
        binding.tvBigCatTitle.setText(currentCategory);
    }

    private int brightenColor(int color, float factor) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hsv[2] = Math.min(1.0f, hsv[2] * factor);
        hsv[1] = Math.max(0.0f, hsv[1] * 0.9f);
        return Color.HSVToColor(hsv);
    }

    private int darkenColor(int color, float factor) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hsv[2] = Math.max(0.0f, hsv[2] * factor);
        return Color.HSVToColor(hsv);
    }

    private int dpToPx(int dp) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics());
    }

    private void setExpenseMode(boolean expense) {
        isExpense = expense;
        if (isExpense) {
            // Expense mode: Red sign and red translucent box
            binding.tvAmountSign.setText("-");
            binding.tvAmountSign.setTextColor(Color.parseColor("#F43F5E"));
            binding.layoutGlassAmount.setBackgroundResource(R.drawable.bg_glass_amount_box_expense);

            binding.btnToggleExpense.setBackgroundResource(R.drawable.bg_toggle_red_active);
            binding.ivToggleExpense.setColorFilter(Color.WHITE);
            binding.btnToggleIncome.setBackgroundResource(R.drawable.bg_toggle_inactive);
            binding.ivToggleIncome.setColorFilter(Color.parseColor("#71717A"));

            // Bottom bar left button (Chia bill) visible in Expense mode
            binding.btnShare.setVisibility(View.VISIBLE);

            // Category default
            updateCategoryUI("Ăn uống", R.drawable.ic_cart, Color.parseColor("#15803D"));
            binding.layoutExpenseItems.setVisibility(View.VISIBLE);
            binding.layoutIncomeItems.setVisibility(View.GONE);
        } else {
            // Income mode: Green sign and green translucent box
            binding.tvAmountSign.setText("+");
            binding.tvAmountSign.setTextColor(Color.parseColor("#22C55E"));
            binding.layoutGlassAmount.setBackgroundResource(R.drawable.bg_glass_amount_box_income);

            binding.btnToggleIncome.setBackgroundResource(R.drawable.bg_toggle_green_active);
            binding.ivToggleIncome.setColorFilter(Color.WHITE);
            binding.btnToggleExpense.setBackgroundResource(R.drawable.bg_toggle_inactive);
            binding.ivToggleExpense.setColorFilter(Color.parseColor("#71717A"));

            // Bottom bar left button hidden in Income mode (matches image!)
            binding.btnShare.setVisibility(View.INVISIBLE);

            // Category default
            updateCategoryUI("Lương", R.drawable.ic_cat_salary, Color.parseColor("#059669"));
            binding.layoutExpenseItems.setVisibility(View.GONE);
            binding.layoutIncomeItems.setVisibility(View.VISIBLE);
        }
        closeAllDropdowns();
    }

    private void updateCategoryUI(String title, int iconRes, int rootColor) {
        currentCategory = title;
        currentCategoryIcon = iconRes;
        currentCategoryColor = rootColor;
        binding.tvCatTitle.setText(title);
        binding.ivCatIcon.setImageResource(iconRes);
        binding.ivCatIcon.setColorFilter(Color.WHITE);

        // Apple iOS Pill: Translucent root color, absolutely NO BORDER!
        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setShape(GradientDrawable.RECTANGLE);
        pillBg.setCornerRadius(dpToPx(20));
        int translucentColor = Color.argb(80, Color.red(rootColor), Color.green(rootColor), Color.blue(rootColor));
        pillBg.setColor(translucentColor);
        binding.btnCategoryPill.setBackground(pillBg);

        if (isNoPhoto) {
            updateNoPhotoCardBackground(rootColor);
        }

        // Update dropdown item states
        resetCategoryCheckmarks();
        if ("Ăn uống".equals(title)) {
            binding.itemDropFood.setBackgroundResource(R.drawable.bg_dropdown_item_selected);
            binding.checkDropFood.setVisibility(View.VISIBLE);
        } else if ("Mua sắm".equals(title)) {
            binding.itemDropShopping.setBackgroundResource(R.drawable.bg_dropdown_item_selected);
            binding.checkDropShopping.setVisibility(View.VISIBLE);
        } else if ("Di chuyển".equals(title)) {
            binding.itemDropTransport.setBackgroundResource(R.drawable.bg_dropdown_item_selected);
            binding.checkDropTransport.setVisibility(View.VISIBLE);
        } else if ("Cà phê".equals(title)) {
            binding.itemDropCoffee.setBackgroundResource(R.drawable.bg_dropdown_item_selected);
            binding.checkDropCoffee.setVisibility(View.VISIBLE);
        } else if ("Giải trí".equals(title)) {
            binding.itemDropEntertainment.setBackgroundResource(R.drawable.bg_dropdown_item_selected);
            binding.checkDropEntertainment.setVisibility(View.VISIBLE);
        } else if ("Sức khỏe".equals(title)) {
            binding.itemDropHealth.setBackgroundResource(R.drawable.bg_dropdown_item_selected);
            binding.checkDropHealth.setVisibility(View.VISIBLE);
        } else if ("Giáo dục".equals(title)) {
            binding.itemDropEducation.setBackgroundResource(R.drawable.bg_dropdown_item_selected);
            binding.checkDropEducation.setVisibility(View.VISIBLE);
        } else if ("Khác".equals(title)) {
            binding.itemDropOther.setBackgroundResource(R.drawable.bg_dropdown_item_selected);
            binding.checkDropOther.setVisibility(View.VISIBLE);
        } else if ("Lương".equals(title)) {
            binding.itemDropSalary.setBackgroundResource(R.drawable.bg_dropdown_item_selected);
            binding.checkDropSalary.setVisibility(View.VISIBLE);
        } else if ("Quà tặng".equals(title)) {
            binding.itemDropGift.setBackgroundResource(R.drawable.bg_dropdown_item_selected);
            binding.checkDropGift.setVisibility(View.VISIBLE);
        } else if ("Thưởng".equals(title)) {
            binding.itemDropBonus.setBackgroundResource(R.drawable.bg_dropdown_item_selected);
            binding.checkDropBonus.setVisibility(View.VISIBLE);
        } else if ("Khác (Thu)".equals(title)) {
            binding.itemDropIncomeOther.setBackgroundResource(R.drawable.bg_dropdown_item_selected);
            binding.checkDropIncomeOther.setVisibility(View.VISIBLE);
        }
    }

    private void resetCategoryCheckmarks() {
        binding.itemDropFood.setBackground(null);
        binding.checkDropFood.setVisibility(View.GONE);
        binding.itemDropShopping.setBackground(null);
        binding.checkDropShopping.setVisibility(View.GONE);
        binding.itemDropTransport.setBackground(null);
        binding.checkDropTransport.setVisibility(View.GONE);
        binding.itemDropCoffee.setBackground(null);
        binding.checkDropCoffee.setVisibility(View.GONE);
        binding.itemDropEntertainment.setBackground(null);
        binding.checkDropEntertainment.setVisibility(View.GONE);
        binding.itemDropHealth.setBackground(null);
        binding.checkDropHealth.setVisibility(View.GONE);
        binding.itemDropEducation.setBackground(null);
        binding.checkDropEducation.setVisibility(View.GONE);
        binding.itemDropOther.setBackground(null);
        binding.checkDropOther.setVisibility(View.GONE);

        binding.itemDropSalary.setBackground(null);
        binding.checkDropSalary.setVisibility(View.GONE);
        binding.itemDropGift.setBackground(null);
        binding.checkDropGift.setVisibility(View.GONE);
        binding.itemDropBonus.setBackground(null);
        binding.checkDropBonus.setVisibility(View.GONE);
        binding.itemDropIncomeOther.setBackground(null);
        binding.checkDropIncomeOther.setVisibility(View.GONE);
    }

    private void updateAccountUI(String account, int rootColor) {
        currentAccount = account;
        currentAccountColor = rootColor;
        binding.tvAccountTitle.setText(account);

        // Apple iOS Pill: Translucent root color, absolutely NO BORDER!
        GradientDrawable accBg = new GradientDrawable();
        accBg.setShape(GradientDrawable.RECTANGLE);
        accBg.setCornerRadius(dpToPx(20));
        int translucentColor = Color.argb(80, Color.red(rootColor), Color.green(rootColor), Color.blue(rootColor));
        accBg.setColor(translucentColor);
        binding.btnAccountPill.setBackground(accBg);

        if ("Bank".equalsIgnoreCase(account)) {
            binding.ivAccountIcon.setImageResource(R.drawable.ic_f_bank);
            binding.itemDropBank.setBackgroundResource(R.drawable.bg_dropdown_item_selected);
            binding.checkDropBank.setVisibility(View.VISIBLE);
            binding.itemDropWallet.setBackground(null);
            binding.checkDropWallet.setVisibility(View.GONE);
        } else {
            binding.ivAccountIcon.setImageResource(R.drawable.ic_wallet_capsule);
            binding.itemDropWallet.setBackgroundResource(R.drawable.bg_dropdown_item_selected);
            binding.checkDropWallet.setVisibility(View.VISIBLE);
            binding.itemDropBank.setBackground(null);
            binding.checkDropBank.setVisibility(View.GONE);
        }
    }

    private void updateDateUI() {
        Calendar today = Calendar.getInstance();
        if (today.get(Calendar.YEAR) == selectedDate.get(Calendar.YEAR)
                && today.get(Calendar.DAY_OF_YEAR) == selectedDate.get(Calendar.DAY_OF_YEAR)) {
            binding.tvDateDisplay.setText("Hôm nay");
        } else {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
            binding.tvDateDisplay.setText(sdf.format(selectedDate.getTime()));
        }
    }

    private void setupListeners() {
        // Cancel / Retake
        binding.btnCancel.setOnClickListener(v -> finish());
        binding.btnClosePhoto.setOnClickListener(v -> {
            imageUri = null;
            isNoPhoto = true;
            updatePhotoDisplayMode();
        });
        binding.btnShare.setOnClickListener(v -> AppToast.info(this, "Tính năng chia bill đang được chuẩn bị"));

        // Toggle Switch
        binding.btnToggleExpense.setOnClickListener(v -> setExpenseMode(true));
        binding.btnToggleIncome.setOnClickListener(v -> setExpenseMode(false));

        // Category dropdown toggle
        binding.btnCategoryPill.setOnClickListener(v -> {
            boolean isShowing = binding.containerDropdown.getVisibility() == View.VISIBLE
                    && binding.scrollCategoryDropdown.getVisibility() == View.VISIBLE;
            if (isShowing) {
                closeAllDropdowns();
            } else {
                openCategoryDropdown();
            }
        });

        // Account dropdown toggle
        binding.btnAccountPill.setOnClickListener(v -> {
            boolean isShowing = binding.containerDropdown.getVisibility() == View.VISIBLE
                    && binding.layoutAccountDropdown.getVisibility() == View.VISIBLE;
            if (isShowing) {
                closeAllDropdowns();
            } else {
                openAccountDropdown();
            }
        });

        // ALL 8 Expense Category items click
        binding.itemDropFood.setOnClickListener(v -> {
            updateCategoryUI("Ăn uống", R.drawable.ic_cart, Color.parseColor("#15803D"));
            closeAllDropdowns();
        });
        binding.itemDropShopping.setOnClickListener(v -> {
            updateCategoryUI("Mua sắm", R.drawable.ic_shopping_bag_white, Color.parseColor("#9D174D"));
            closeAllDropdowns();
        });
        binding.itemDropTransport.setOnClickListener(v -> {
            updateCategoryUI("Di chuyển", R.drawable.ic_cat_bus, Color.parseColor("#0284C7"));
            closeAllDropdowns();
        });
        binding.itemDropCoffee.setOnClickListener(v -> {
            updateCategoryUI("Cà phê", R.drawable.ic_cat_coffee, Color.parseColor("#78350F"));
            closeAllDropdowns();
        });
        binding.itemDropEntertainment.setOnClickListener(v -> {
            updateCategoryUI("Giải trí", R.drawable.ic_cat_game, Color.parseColor("#7C3AED"));
            closeAllDropdowns();
        });
        binding.itemDropHealth.setOnClickListener(v -> {
            updateCategoryUI("Sức khỏe", R.drawable.ic_cat_heart, Color.parseColor("#DC2626"));
            closeAllDropdowns();
        });
        binding.itemDropEducation.setOnClickListener(v -> {
            updateCategoryUI("Giáo dục", R.drawable.ic_cat_book, Color.parseColor("#854D0E"));
            closeAllDropdowns();
        });
        binding.itemDropOther.setOnClickListener(v -> {
            updateCategoryUI("Khác", R.drawable.ic_cat_more, Color.parseColor("#475569"));
            closeAllDropdowns();
        });

        // ALL 4 Income Category items click
        binding.itemDropSalary.setOnClickListener(v -> {
            updateCategoryUI("Lương", R.drawable.ic_cat_salary, Color.parseColor("#059669"));
            closeAllDropdowns();
        });
        binding.itemDropGift.setOnClickListener(v -> {
            updateCategoryUI("Quà tặng", R.drawable.ic_cat_gift, Color.parseColor("#DB2777"));
            closeAllDropdowns();
        });
        binding.itemDropBonus.setOnClickListener(v -> {
            updateCategoryUI("Thưởng", R.drawable.ic_sparkle, Color.parseColor("#D97706"));
            closeAllDropdowns();
        });
        binding.itemDropIncomeOther.setOnClickListener(v -> {
            updateCategoryUI("Khác", R.drawable.ic_cat_more, Color.parseColor("#475569"));
            closeAllDropdowns();
        });

        // Account items click
        binding.itemDropWallet.setOnClickListener(v -> {
            updateAccountUI("Wallet", Color.parseColor("#166534"));
            closeAllDropdowns();
        });
        binding.itemDropBank.setOnClickListener(v -> {
            updateAccountUI("Bank", Color.parseColor("#0369A1"));
            closeAllDropdowns();
        });

        // Amount click -> Input dialog
        binding.layoutAmountClick.setOnClickListener(v -> showEditAmountDialog());

        // Note / Detail click -> Input dialog
        binding.btnEditDetail.setOnClickListener(v -> showEditDetailDialog());

        // Date selector
        binding.btnDateSelector.setOnClickListener(v -> showDatePicker());

        // Share button
        binding.btnShare.setOnClickListener(v -> sharePhoto());

        // Confirm button (✓)
        binding.btnConfirm.setOnClickListener(v -> confirmAndSave());

        // Add more button (+)
        binding.btnAddMore.setOnClickListener(v -> addMoreAndRetake());
    }

    private void openCategoryDropdown() {
        binding.containerDropdown.setVisibility(View.VISIBLE);
        binding.scrollCategoryDropdown.setVisibility(View.VISIBLE);
        binding.layoutAccountDropdown.setVisibility(View.GONE);
        binding.layoutToggleSwitch.setVisibility(View.GONE);
        binding.btnDateSelector.setVisibility(View.GONE);
        binding.ivCatChevron.setImageResource(R.drawable.ic_chevron_up);
        binding.ivAccountChevron.setImageResource(R.drawable.ic_chevron_down);
    }

    private void openAccountDropdown() {
        binding.containerDropdown.setVisibility(View.VISIBLE);
        binding.scrollCategoryDropdown.setVisibility(View.GONE);
        binding.layoutAccountDropdown.setVisibility(View.VISIBLE);
        binding.layoutToggleSwitch.setVisibility(View.GONE);
        binding.btnDateSelector.setVisibility(View.GONE);
        binding.ivAccountChevron.setImageResource(R.drawable.ic_chevron_up);
        binding.ivCatChevron.setImageResource(R.drawable.ic_chevron_down);
    }

    private void closeAllDropdowns() {
        binding.containerDropdown.setVisibility(View.GONE);
        binding.scrollCategoryDropdown.setVisibility(View.GONE);
        binding.layoutAccountDropdown.setVisibility(View.GONE);
        binding.layoutToggleSwitch.setVisibility(View.VISIBLE);
        binding.btnDateSelector.setVisibility(View.VISIBLE);
        binding.ivCatChevron.setImageResource(R.drawable.ic_chevron_down);
        binding.ivAccountChevron.setImageResource(R.drawable.ic_chevron_down);
    }

    private void showEditAmountDialog() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_edit_amount, null);
        dialog.setContentView(dialogView);
        if (dialog.getWindow() != null) {
            View bs = dialog.getWindow().findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bs != null) bs.setBackgroundResource(android.R.color.transparent);
        }

        EditText etAmount = dialogView.findViewById(R.id.et_amount_input);
        Button btnCancel = dialogView.findViewById(R.id.btn_cancel_amount);
        Button btnSave = dialogView.findViewById(R.id.btn_save_amount);

        // Explicitly allow digits, dot and comma so the keyboard and IME don't strip formatting
        etAmount.setKeyListener(DigitsKeyListener.getInstance("0123456789.,"));

        // Live text formatting watcher (thousand separator and decimals)
        TextWatcher amountWatcher = new TextWatcher() {
            private boolean isFormatting = false;

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                if (isFormatting) return;
                isFormatting = true;

                String original = s.toString();
                if (original.isEmpty()) {
                    isFormatting = false;
                    return;
                }

                String cleanNoCommas = original.replace(",", "");
                if (cleanNoCommas.isEmpty()) {
                    s.clear();
                    isFormatting = false;
                    return;
                }

                String[] parts = cleanNoCommas.split("\\.", -1);
                String intDigits = parts[0].replaceAll("[^0-9]", "");

                String formattedInt = "";
                if (!intDigits.isEmpty()) {
                    try {
                        long intVal = Long.parseLong(intDigits);
                        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
                        symbols.setGroupingSeparator(',');
                        DecimalFormat df = new DecimalFormat("#,###", symbols);
                        formattedInt = df.format(intVal);
                    } catch (Exception e) {
                        formattedInt = intDigits;
                    }
                } else if (cleanNoCommas.contains(".")) {
                    formattedInt = "0";
                }

                String result;
                if (parts.length > 1) {
                    String decDigits = parts[1].replaceAll("[^0-9]", "");
                    result = formattedInt + "." + decDigits;
                } else if (cleanNoCommas.contains(".")) {
                    result = formattedInt + ".";
                } else {
                    result = formattedInt;
                }

                try {
                    s.replace(0, s.length(), result);
                    int pos = Math.min(result.length(), s.length());
                    Selection.setSelection(s, pos);
                } catch (Exception ignored) {
                } finally {
                    isFormatting = false;
                }
            }
        };
        etAmount.addTextChangedListener(amountWatcher);

        if (amountValue > 0) {
            DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
            symbols.setGroupingSeparator(',');
            DecimalFormat df = (amountValue == (long) amountValue) ?
                    new DecimalFormat("#,###", symbols) :
                    new DecimalFormat("#,###.##", symbols);
            etAmount.setText(df.format(amountValue));
            etAmount.setSelection(etAmount.getText().length());
        }

        etAmount.requestFocus();
        etAmount.postDelayed(() -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(etAmount, InputMethodManager.SHOW_IMPLICIT);
        }, 200);

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnSave.setOnClickListener(v -> {
            String valStr = etAmount.getText().toString().replace(",", "").trim();
            if (!valStr.isEmpty()) {
                try {
                    amountValue = Double.parseDouble(valStr);
                    DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
                    symbols.setGroupingSeparator(',');
                    DecimalFormat df;
                    if (amountValue == (long) amountValue) {
                        df = new DecimalFormat("#,###", symbols);
                        binding.tvAmountValue.setText(df.format((long) amountValue));
                    } else {
                        df = new DecimalFormat("#,###.##", symbols);
                        binding.tvAmountValue.setText(df.format(amountValue));
                    }
                } catch (Exception ignored) {
                }
            } else {
                amountValue = 0;
                binding.tvAmountValue.setText("0");
            }
            dialog.dismiss();
        });

        dialog.show();
    }

    private void showEditDetailDialog() {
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
            if (imm != null) imm.showSoftInput(etNote, InputMethodManager.SHOW_IMPLICIT);
        }, 200);

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnSave.setOnClickListener(v -> {
            currentNote = etNote.getText().toString().trim();
            if (!currentNote.isEmpty()) {
                binding.tvDetailNote.setText(currentNote);
                binding.tvDetailNote.setTextColor(Color.WHITE);
            } else {
                binding.tvDetailNote.setText("Thêm chi tiết");
                binding.tvDetailNote.setTextColor(Color.parseColor("#D4D4D8"));
            }
            dialog.dismiss();
        });

        dialog.show();
    }

    private void showDatePicker() {
        DatePickerDialog dpd = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    selectedDate.set(year, month, dayOfMonth);
                    updateDateUI();
                },
                selectedDate.get(Calendar.YEAR),
                selectedDate.get(Calendar.MONTH),
                selectedDate.get(Calendar.DAY_OF_MONTH)
        );
        dpd.show();
    }

    private void sharePhoto() {
        if (imageUri != null) {
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("image/*");
            shareIntent.putExtra(Intent.EXTRA_STREAM, imageUri);
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(shareIntent, "Chia sẻ hóa đơn giao dịch"));
        } else {
            AppToast.info(this, "Không tìm thấy ảnh để chia sẻ");
        }
    }

    private void confirmAndSave() {
        long signedAmount = isExpense ? -Math.round(amountValue) : Math.round(amountValue);
        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.US);
        String dateStr = iso.format(selectedDate.getTime());
        String timeStr = timeFmt.format(new java.util.Date());
        String title = currentNote.isEmpty() ? currentCategory : currentNote;

        if (signedAmount != 0) {
            com.mywallet.utils.LocationHelper.GeoPoint geo = com.mywallet.utils.LocationHelper.getCurrentBestLocation(this);
            com.mywallet.repositories.TransactionRepository.getInstance(this).addTransaction(
                    new com.mywallet.models.TransactionModel(
                            "cap_" + System.currentTimeMillis(),
                            title,
                            currentCategory,
                            currentAccount,
                            timeStr,
                            dateStr,
                            signedAmount,
                            currentCategoryIcon,
                            currentCategoryColor,
                            !isNoPhoto && imageUri != null,
                            geo.lat,
                            geo.lng,
                            geo.areaName,
                            imageUri != null ? imageUri.toString() : null
                    )
            );
        }

        AppToast.success(this, "Đã lưu giao dịch thành công!");
        Intent resultIntent = new Intent();
        if (imageUri != null) {
            resultIntent.putExtra(EXTRA_IMAGE_URI, imageUri.toString());
        }
        setResult(RESULT_OK, resultIntent);
        finish();
    }

    private void addMoreAndRetake() {
        AppToast.info(this, "Đã lưu ảnh hiện tại. Vui lòng chụp ảnh tiếp theo!");
        finish();
    }
}
