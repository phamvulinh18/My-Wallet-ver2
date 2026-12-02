package com.mywallet.activities;

import android.app.DatePickerDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.mywallet.R;
import com.mywallet.databinding.ActivityBatchInputBinding;
import com.mywallet.databinding.ItemBatchPreviewBinding;
import com.mywallet.models.BatchItemModel;
import com.mywallet.utils.AppToast;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class BatchInputActivity extends AppCompatActivity {

    private ActivityBatchInputBinding binding;
    private final List<BatchItemModel> parsedItems = new ArrayList<>();
    private final DecimalFormat currencyFormatter = new DecimalFormat("#,###");

    private final Calendar selectedCalendar = Calendar.getInstance();
    private String selectedAccount = "Wallet";
    private int selectedAccountColor = Color.parseColor("#166534");

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityBatchInputBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        setupListeners();
        updateDateUI();
        updateAccountUI(selectedAccount, selectedAccountColor);

        // KHÔNG ĐIỀN SẴN NỘI DUNG (theo đúng yêu cầu của He)
        binding.etBatchInput.setText("");
        parseAndRender();
    }

    private void setupListeners() {
        binding.btnCancel.setOnClickListener(v -> finish());

        // Chọn ngày
        binding.btnDateSelector.setOnClickListener(v -> showDatePicker());

        // Chọn loại ví tiền
        binding.btnAccountPill.setOnClickListener(v -> showAccountPicker());

        binding.etBatchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                parseAndRender();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        // Nút Nói
        binding.btnVoice.setOnClickListener(v -> {
            AppToast.info(this, "Đang lắng nghe...");
        });

        // Nút Dán
        binding.btnPaste.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null && clipboard.hasPrimaryClip() && clipboard.getPrimaryClip().getItemCount() > 0) {
                CharSequence text = clipboard.getPrimaryClip().getItemAt(0).getText();
                if (text != null && text.length() > 0) {
                    String current = binding.etBatchInput.getText().toString();
                    if (!current.isEmpty() && !current.endsWith("\n")) {
                        current += "\n";
                    }
                    current += text;
                    binding.etBatchInput.setText(current);
                    binding.etBatchInput.setSelection(binding.etBatchInput.getText().length());
                }
            } else {
                AppToast.info(this, "Bộ nhớ tạm trống");
            }
        });

        // Gợi ý cú pháp
        binding.chip35k.setOnClickListener(v -> appendText("cà phê 35k"));
        binding.chip1tr2.setOnClickListener(v -> appendText("mua sắm 1tr2"));

        // Nút Lưu
        binding.btnSaveBatch.setOnClickListener(v -> saveAllTransactions());
    }

    private void showDatePicker() {
        DatePickerDialog dpd = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    selectedCalendar.set(Calendar.YEAR, year);
                    selectedCalendar.set(Calendar.MONTH, month);
                    selectedCalendar.set(Calendar.DAY_OF_MONTH, dayOfMonth);
                    updateDateUI();
                },
                selectedCalendar.get(Calendar.YEAR),
                selectedCalendar.get(Calendar.MONTH),
                selectedCalendar.get(Calendar.DAY_OF_MONTH)
        );
        dpd.show();
    }

    private void updateDateUI() {
        Calendar today = Calendar.getInstance();
        if (isSameDay(selectedCalendar, today)) {
            binding.tvDateDisplay.setText("Hôm nay");
        } else {
            Calendar yesterday = Calendar.getInstance();
            yesterday.add(Calendar.DAY_OF_YEAR, -1);
            if (isSameDay(selectedCalendar, yesterday)) {
                binding.tvDateDisplay.setText("Hôm qua");
            } else {
                SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
                binding.tvDateDisplay.setText(sdf.format(selectedCalendar.getTime()));
            }
        }
    }

    private boolean isSameDay(Calendar cal1, Calendar cal2) {
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
                cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR);
    }

    private void showAccountPicker() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_bottom_sheet_account, null, false);
        dialog.setContentView(dialogView);

        View itemWallet = dialogView.findViewById(R.id.item_account_wallet);
        View itemBank = dialogView.findViewById(R.id.item_account_bank);
        View itemCash = dialogView.findViewById(R.id.item_account_cash);

        if (itemWallet != null) {
            itemWallet.setOnClickListener(v -> {
                updateAccountUI("Wallet", Color.parseColor("#166534"));
                dialog.dismiss();
                parseAndRender();
            });
        }
        if (itemBank != null) {
            itemBank.setOnClickListener(v -> {
                updateAccountUI("Bank", Color.parseColor("#0369A1"));
                dialog.dismiss();
                parseAndRender();
            });
        }
        if (itemCash != null) {
            itemCash.setOnClickListener(v -> {
                updateAccountUI("Tiền mặt", Color.parseColor("#B45309"));
                dialog.dismiss();
                parseAndRender();
            });
        }

        dialog.show();
    }

    private void updateAccountUI(String account, int color) {
        selectedAccount = account;
        selectedAccountColor = color;
        binding.tvAccountTitle.setText(account);

        // Nền pill
        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setShape(GradientDrawable.RECTANGLE);
        pillBg.setCornerRadius(18 * getResources().getDisplayMetrics().density);
        pillBg.setColor(Color.argb(55, Color.red(color), Color.green(color), Color.blue(color)));
        binding.btnAccountPill.setBackground(pillBg);

        if ("Bank".equalsIgnoreCase(account)) {
            binding.ivAccountIcon.setImageResource(R.drawable.ic_f_bank);
        } else if ("Tiền mặt".equalsIgnoreCase(account)) {
            binding.ivAccountIcon.setImageResource(R.drawable.ic_cat_money_note);
        } else {
            binding.ivAccountIcon.setImageResource(R.drawable.ic_wallet_capsule);
        }
    }

    private void appendText(String text) {
        String current = binding.etBatchInput.getText().toString();
        if (!current.isEmpty() && !current.endsWith("\n")) {
            current += "\n";
        }
        current += text;
        binding.etBatchInput.setText(current);
        binding.etBatchInput.setSelection(binding.etBatchInput.getText().length());
    }

    private void parseAndRender() {
        parsedItems.clear();
        String text = binding.etBatchInput.getText().toString();
        String[] lines = text.split("\n");

        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.isEmpty()) continue;

            BatchItemModel item = parseLine(line);
            if (item != null) {
                parsedItems.add(item);
            }
        }

        renderPreviewList();
    }

    private BatchItemModel parseLine(String line) {
        // Regex bóc tách số tiền nhận diện mọi kiểu viết tắt:
        // 35, 35k, 50k, 2tr, 2m, 1tr2, 1m2, 2.5tr, 2,5m, 3 củ, 2 lít, 35000, 35.000...
        Pattern pattern = Pattern.compile("(?i)(\\d+(?:[.,]\\d+)?(?:k|nghìn|ng|tr|triệu|m|củ|cu|lít|lit)?|\\d+tr\\d+|\\d+m\\d+)\\b");
        Matcher matcher = pattern.matcher(line);

        String amountStr = "";
        int startPos = -1;
        int endPos = -1;

        while (matcher.find()) {
            amountStr = matcher.group(1);
            startPos = matcher.start();
            endPos = matcher.end();
        }

        if (amountStr.isEmpty()) {
            return null;
        }

        double amount = parseAmount(amountStr);
        if (amount <= 0) return null;

        String title = line.substring(0, startPos).trim();
        if (title.isEmpty()) {
            title = line.substring(endPos).trim();
        }
        if (title.isEmpty()) {
            title = "Giao dịch";
        }

        // Nhận diện phân loại, icon, màu sắc và loại giao dịch (chi tiêu hay thu nhập)
        String lowerTitle = title.toLowerCase();
        boolean isExpense = true;
        String categoryName = "Khác";
        int iconRes = R.drawable.ic_cat_more;
        int iconBgColor = Color.parseColor("#4B5563");

        if (lowerTitle.contains("lương") || lowerTitle.contains("luong") || lowerTitle.contains("thưởng") || lowerTitle.contains("thuong") ||
                lowerTitle.contains("thu nhập") || lowerTitle.contains("thu nhap") || lowerTitle.contains("tiền vào") || lowerTitle.contains("tien vao") || lowerTitle.contains("bán") || lowerTitle.contains("ban")) {
            isExpense = false;
            categoryName = "Lương";
            iconRes = R.drawable.ic_cat_money_note;
            iconBgColor = Color.parseColor("#15803D"); // Green
        } else if (lowerTitle.contains("cà phê") || lowerTitle.contains("ca phe") || lowerTitle.contains("cafe") || lowerTitle.contains("coffee")) {
            categoryName = "Cà phê";
            iconRes = R.drawable.ic_cat_cup_saucer;
            iconBgColor = Color.parseColor("#78350F"); // Warm Brown / Bronze
        } else if (lowerTitle.contains("ăn") || lowerTitle.contains("an ") || lowerTitle.contains("sang") || lowerTitle.contains("trưa") || lowerTitle.contains("trua") ||
                lowerTitle.contains("tối") || lowerTitle.contains("toi") || lowerTitle.contains("bún") || lowerTitle.contains("bun") || lowerTitle.contains("phở") || lowerTitle.contains("pho") || lowerTitle.contains("cơm") || lowerTitle.contains("com")) {
            categoryName = "Ăn uống";
            iconRes = R.drawable.ic_cat_shopping_cart_solid;
            iconBgColor = Color.parseColor("#16A34A"); // Emerald Green
        } else if (lowerTitle.contains("mua") || lowerTitle.contains("shopping") || lowerTitle.contains("áo") || lowerTitle.contains("ao") || lowerTitle.contains("quần") || lowerTitle.contains("quan")) {
            categoryName = "Mua sắm";
            iconRes = R.drawable.ic_shopping_bag_white;
            iconBgColor = Color.parseColor("#BE185D"); // Pink/Magenta
        } else if (lowerTitle.contains("xăng") || lowerTitle.contains("xang") || lowerTitle.contains("xe") || lowerTitle.contains("grab") || lowerTitle.contains("taxi")) {
            categoryName = "Di chuyển";
            iconRes = R.drawable.ic_cat_bus;
            iconBgColor = Color.parseColor("#D97706"); // Amber
        }

        return new BatchItemModel(title, categoryName, selectedAccount, amount, isExpense, iconRes, iconBgColor);
    }

    private double parseAmount(String raw) {
        try {
            String lower = raw.toLowerCase().trim();

            // 1tr2 hoặc 1m2 -> 1,200,000
            if ((lower.contains("tr") && !lower.endsWith("tr")) || (lower.contains("m") && !lower.endsWith("m"))) {
                String separator = lower.contains("tr") ? "tr" : "m";
                String[] parts = lower.split(separator);
                if (parts.length == 2) {
                    double millions = Double.parseDouble(parts[0].replace(",", "."));
                    double fraction = Double.parseDouble(parts[1].replace(",", "."));
                    return (millions * 1_000_000) + (fraction * 100_000);
                }
            }

            // Hàng triệu: 2tr, 2m, 2 triệu, 2 củ -> 2.000.000
            if (lower.endsWith("tr") || lower.endsWith("triệu") || lower.endsWith("trieu") ||
                    lower.endsWith("m") || lower.endsWith("củ") || lower.endsWith("cu")) {
                String num = lower.replaceAll("[^0-9.,]", "").replace(",", ".");
                return Double.parseDouble(num) * 1_000_000;
            }

            // Hàng lít: 2 lít -> 200.000
            if (lower.endsWith("lít") || lower.endsWith("lit")) {
                String num = lower.replaceAll("[^0-9.,]", "").replace(",", ".");
                return Double.parseDouble(num) * 100_000;
            }

            // Hàng nghìn: 35k, 35nghìn, 35ng, 50k... -> 35.000
            if (lower.endsWith("k") || lower.endsWith("nghìn") || lower.endsWith("nghin") || lower.endsWith("ng")) {
                String num = lower.replaceAll("[^0-9.,]", "").replace(",", ".");
                return Double.parseDouble(num) * 1_000;
            }

            // Số nguyên thuần túy: ví dụ 35 -> 35.000đ; 35000 -> 35.000đ; 2000000 -> 2.000.000đ
            String clean = lower.replace(".", "").replace(",", "");
            double val = Double.parseDouble(clean);
            if (val < 1000) {
                // Viết tắt: 35 -> 35.000đ
                return val * 1_000;
            }
            return val;
        } catch (Exception e) {
            return 0;
        }
    }

    private void renderPreviewList() {
        binding.layoutPreviewItems.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);

        double totalExpense = 0;
        double totalIncome = 0;

        for (int i = 0; i < parsedItems.size(); i++) {
            BatchItemModel item = parsedItems.get(i);
            ItemBatchPreviewBinding itemBinding = ItemBatchPreviewBinding.inflate(inflater, binding.layoutPreviewItems, false);

            itemBinding.tvItemTitle.setText(item.getTitle());
            itemBinding.tvItemSubtitle.setText(item.getCategoryName() + " · " + item.getAccountName());
            itemBinding.ivItemCatIcon.setImageResource(item.getIconRes());

            // Background circle cho icon
            GradientDrawable circleBg = new GradientDrawable();
            circleBg.setShape(GradientDrawable.OVAL);
            circleBg.setColor(item.getIconBgColor());
            itemBinding.layoutItemIconBg.setBackground(circleBg);

            if (item.isExpense()) {
                totalExpense += item.getAmount();
                itemBinding.tvItemAmount.setText("-" + currencyFormatter.format(item.getAmount()) + "đ");
                itemBinding.tvItemAmount.setTextColor(Color.parseColor("#F43F5E")); // Đỏ
            } else {
                totalIncome += item.getAmount();
                itemBinding.tvItemAmount.setText("+" + currencyFormatter.format(item.getAmount()) + "đ");
                itemBinding.tvItemAmount.setTextColor(Color.parseColor("#10B981")); // Xanh lá
            }

            binding.layoutPreviewItems.addView(itemBinding.getRoot());
        }

        // Cập nhật số lượng
        int count = parsedItems.size();
        binding.tvPreviewCountBadge.setText(String.valueOf(count));
        binding.tvSaveButtonLabel.setText(count > 0 ? ("Lưu " + count + " giao dịch") : "Lưu giao dịch");

        // Cập nhật tổng chi và thu
        binding.tvExpenseTotal.setText("-" + currencyFormatter.format(totalExpense) + "đ");
        binding.tvIncomeTotal.setText("+" + currencyFormatter.format(totalIncome) + "đ");
    }

    private void saveAllTransactions() {
        if (parsedItems.isEmpty()) {
            AppToast.info(this, "Không có giao dịch nào để lưu");
            return;
        }

        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.US);
        String dateStr = iso.format(selectedCalendar.getTime());
        String timeStr = timeFmt.format(new Date());

        com.mywallet.utils.LocationHelper.GeoPoint geo = com.mywallet.utils.LocationHelper.getCurrentBestLocation(this);
        List<com.mywallet.models.TransactionModel> toSave = new ArrayList<>();
        for (int i = 0; i < parsedItems.size(); i++) {
            BatchItemModel item = parsedItems.get(i);
            long signedAmount = item.isExpense() ? -Math.round(item.getAmount()) : Math.round(item.getAmount());
            String walletName = "Tiền mặt".equals(item.getAccountName()) ? "Wallet" : item.getAccountName();
            toSave.add(new com.mywallet.models.TransactionModel(
                    "batch_" + System.currentTimeMillis() + "_" + i,
                    item.getTitle(),
                    item.getCategoryName(),
                    walletName,
                    timeStr,
                    dateStr,
                    signedAmount,
                    item.getIconRes(),
                    item.getIconBgColor(),
                    false,
                    geo.lat,
                    geo.lng,
                    geo.areaName,
                    null
            ));
        }
        com.mywallet.repositories.TransactionRepository.getInstance(this).addTransactions(toSave);

        AppToast.success(this, "Đã lưu thành công " + parsedItems.size() + " giao dịch!");

        Intent intent = new Intent(this, HomeActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }
}
