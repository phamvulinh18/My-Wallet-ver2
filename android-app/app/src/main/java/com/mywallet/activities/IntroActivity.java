package com.mywallet.activities;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.viewpager2.widget.ViewPager2;

import com.mywallet.R;
import com.mywallet.utils.AppToast;
import com.mywallet.adapters.IntroSlideAdapter;
import com.mywallet.databinding.ActivityIntroBinding;
import com.mywallet.models.IntroSlideModel;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Activity trình chiếu 6 màn hình giới thiệu tính năng (Onboarding Features).
 * 100% SVG Vector Icons, không dùng emoji, đã loại bỏ toàn bộ nhãn PRO.
 */
public class IntroActivity extends AppCompatActivity {

    private ActivityIntroBinding binding;
    private final List<IntroSlideModel> slides = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityIntroBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        initSlidesData();
        setupViewPager();
        setupListeners();
    }

    private void initSlidesData() {
        slides.clear();

        // Slide 1: Ví tiền
        slides.add(new IntroSlideModel(
                R.drawable.ic_intro_card,
                Color.parseColor("#60A5FA"),
                Color.parseColor("#2563EB"),
                "Mọi ví tiền trong một chỗ",
                "Tiền mặt, ngân hàng, thẻ tín dụng — luôn biết mình đang có bao nhiêu.",
                Arrays.asList(
                        new IntroSlideModel.FeatureItem(R.drawable.ic_intro_card, "Thẻ tín dụng có hạn mức và ngày sao kê", Color.parseColor("#38BDF8")),
                        new IntroSlideModel.FeatureItem(R.drawable.ic_f_bank, "Sổ tiết kiệm, đầu tư vàng và chứng khoán", Color.parseColor("#0284C7")),
                        new IntroSlideModel.FeatureItem(R.drawable.ic_f_transfer, "Theo dõi khoản cho vay và đi vay", Color.parseColor("#0D9488"))
                )
        ));

        // Slide 2: Nhìn lại chi tiêu
        slides.add(new IntroSlideModel(
                R.drawable.ic_intro_chart,
                Color.parseColor("#FBBF24"),
                Color.parseColor("#D97706"),
                "Nhìn lại để tiêu tốt hơn",
                "Biểu đồ, lịch chi tiêu và báo cáo — tất cả tự động.",
                Arrays.asList(
                        new IntroSlideModel.FeatureItem(R.drawable.ic_f_pie, "Thống kê theo danh mục và xu hướng theo thời gian", Color.parseColor("#EAB308")),
                        new IntroSlideModel.FeatureItem(R.drawable.ic_f_calendar, "Lịch chi tiêu từng ngày trong tháng", Color.parseColor("#F97316")),
                        new IntroSlideModel.FeatureItem(R.drawable.ic_f_export, "Xuất báo cáo PDF/Excel bất cứ lúc nào", Color.parseColor("#D97706"))
                )
        ));

        // Slide 3: Chụp ảnh ghi chép
        slides.add(new IntroSlideModel(
                R.drawable.ic_camera,
                Color.parseColor("#F472B6"),
                Color.parseColor("#A855F7"),
                "Chụp một tấm, ghi xong ngay",
                "Mỗi khoản chi là một khoảnh khắc — chụp ảnh, nhập số tiền, lưu lại.",
                Arrays.asList(
                        new IntroSlideModel.FeatureItem(R.drawable.ic_f_scan, "Quét hóa đơn thông minh tự điền số tiền", Color.parseColor("#8B5CF6")),
                        new IntroSlideModel.FeatureItem(R.drawable.ic_f_video, "Quay clip 3 giây cho khoảnh khắc đáng nhớ", Color.parseColor("#EC4899")),
                        new IntroSlideModel.FeatureItem(R.drawable.ic_f_note, "Thêm ghi chú, cảm xúc và vị trí", Color.parseColor("#6366F1"))
                )
        ));

        // Slide 4: Tiền chung chia bill
        slides.add(new IntroSlideModel(
                R.drawable.ic_intro_users,
                Color.parseColor("#FB7185"),
                Color.parseColor("#E11D48"),
                "Tiền chung, chia cho rõ ràng",
                "Chia hóa đơn với bạn bè, quản lý chi tiêu cùng gia đình.",
                Arrays.asList(
                        new IntroSlideModel.FeatureItem(R.drawable.ic_intro_users, "Chia bill và theo dõi ai đã trả", Color.parseColor("#FB7185")),
                        new IntroSlideModel.FeatureItem(R.drawable.ic_f_home, "Chia sẻ tài khoản, ngân sách với người thân", Color.parseColor("#F43F5E")),
                        new IntroSlideModel.FeatureItem(R.drawable.ic_f_note, "Gửi khoảnh khắc chi tiêu cho bạn bè và nhắn tin ngay trong app", Color.parseColor("#E11D48"))
                )
        ));

        // Slide 5: Ngân sách
        slides.add(new IntroSlideModel(
                R.drawable.ic_intro_target,
                Color.parseColor("#34D399"),
                Color.parseColor("#059669"),
                "Đặt ngân sách, giữ đúng kế hoạch",
                "Biết mình còn được tiêu bao nhiêu, trước khi lỡ tay.",
                Arrays.asList(
                        new IntroSlideModel.FeatureItem(R.drawable.ic_f_calendar, "Ngân sách theo tuần, tháng hoặc kỳ tùy chọn", Color.parseColor("#10B981")),
                        new IntroSlideModel.FeatureItem(R.drawable.ic_f_goal, "Quỹ tiết kiệm riêng cho từng mục tiêu", Color.parseColor("#059669")),
                        new IntroSlideModel.FeatureItem(R.drawable.ic_f_sync, "Giao dịch định kỳ tự động ghi mỗi kỳ", Color.parseColor("#14B8A6"))
                )
        ));

        // Slide 6: Tiện ích ghi nhanh
        slides.add(new IntroSlideModel(
                R.drawable.ic_intro_grid,
                Color.parseColor("#22D3EE"),
                Color.parseColor("#0891B2"),
                "Ghi nhanh mọi lúc mọi nơi",
                "Những tiện ích nhỏ giúp bạn không bao giờ quên ghi chép.",
                Arrays.asList(
                        new IntroSlideModel.FeatureItem(R.drawable.ic_intro_grid, "Widget màn hình chính xem số dư và ngân sách", Color.parseColor("#06B6D4")),
                        new IntroSlideModel.FeatureItem(R.drawable.ic_f_lightning, "Lối tắt và lưu nhanh từ ảnh chụp màn hình", Color.parseColor("#0891B2")),
                        new IntroSlideModel.FeatureItem(R.drawable.ic_f_bell, "Nhắc nhở hóa đơn, khoản vay và sao kê thẻ", Color.parseColor("#0EA5E9"))
                )
        ));
    }

    private void setupViewPager() {
        IntroSlideAdapter adapter = new IntroSlideAdapter(slides);
        binding.viewPagerIntro.setAdapter(adapter);

        setupIndicators(0);

        binding.viewPagerIntro.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                super.onPageSelected(position);
                setupIndicators(position);
                if (position == slides.size() - 1) {
                    binding.btnNextIntro.setText("Bắt đầu ngay");
                } else {
                    binding.btnNextIntro.setText("Tiếp tục");
                }
            }
        });
    }

    private void setupIndicators(int activePosition) {
        binding.layoutIndicators.removeAllViews();
        int count = slides.size();

        for (int i = 0; i < count; i++) {
            View dot = new View(this);
            int width = (i == activePosition) ? dpToPx(24) : dpToPx(7);
            int height = dpToPx(7);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(width, height);
            lp.setMargins(dpToPx(3), 0, dpToPx(3), 0);
            dot.setLayoutParams(lp);

            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.RECTANGLE);
            gd.setCornerRadius(dpToPx(4));

            if (i == activePosition) {
                gd.setColor(Color.parseColor("#3B82F6"));
            } else {
                gd.setColor(Color.parseColor("#CBD5E1"));
            }

            dot.setBackground(gd);
            binding.layoutIndicators.addView(dot);
        }
    }

    private void setupListeners() {
        binding.btnSkipIntro.setOnClickListener(v -> finishIntro());

        binding.btnNextIntro.setOnClickListener(v -> {
            int current = binding.viewPagerIntro.getCurrentItem();
            if (current < slides.size() - 1) {
                binding.viewPagerIntro.setCurrentItem(current + 1, true);
            } else {
                finishIntro();
            }
        });
    }

    private void finishIntro() {
        AppToast.success(this, "Chào mừng bạn đến với My Wallet!");
        android.content.Intent intent = new android.content.Intent(this, HomeActivity.class);
        startActivity(intent);
        finish();
    }

    private int dpToPx(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density);
    }
}
