package com.mywallet.views;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.PathInterpolator;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Biểu đồ cột Thu - Chi cho tab phụ "Bản đồ" (Xu hướng theo từng cột trong kỳ).
 */
public class TrendChartView extends View {

    public static class BarBucket {
        public final String label;
        public final long income;
        public final long expense;

        public BarBucket(String label, long income, long expense) {
            this.label = label;
            this.income = income;
            this.expense = expense;
        }
    }

    private final List<BarBucket> buckets = new ArrayList<>();
    private final Paint incomePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint expensePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF barRect = new RectF();
    private float growProgress = 1f;
    private ValueAnimator growAnimator;

    public TrendChartView(Context context) {
        super(context);
        init();
    }

    public TrendChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public TrendChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        float density = getResources().getDisplayMetrics().density;

        incomePaint.setColor(Color.parseColor("#10B981"));
        incomePaint.setStyle(Paint.Style.FILL);

        expensePaint.setColor(Color.parseColor("#F43F5E"));
        expensePaint.setStyle(Paint.Style.FILL);

        gridPaint.setColor(Color.parseColor("#DCEBFA"));
        gridPaint.setStrokeWidth(1f * density);

        labelPaint.setColor(Color.parseColor("#64748B"));
        labelPaint.setTextSize(10.5f * density);
        labelPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setBuckets(List<BarBucket> newBuckets) {
        buckets.clear();
        if (newBuckets != null) {
            buckets.addAll(newBuckets);
        }
        if (growAnimator != null) growAnimator.cancel();
        growProgress = 0.05f;
        growAnimator = ValueAnimator.ofFloat(0.05f, 1f);
        growAnimator.setDuration(420);
        growAnimator.setInterpolator(new PathInterpolator(0.22f, 1f, 0.36f, 1f));
        growAnimator.addUpdateListener(anim -> {
            growProgress = (float) anim.getAnimatedValue();
            invalidate();
        });
        growAnimator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (buckets.isEmpty()) return;

        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) return;

        float density = getResources().getDisplayMetrics().density;
        float bottomPadding = 26f * density;
        float topPadding = 12f * density;
        float chartHeight = height - bottomPadding - topPadding;

        // Draw 3 subtle horizontal grid lines
        for (int i = 0; i <= 2; i++) {
            float y = topPadding + chartHeight * (i / 2f);
            canvas.drawLine(0, y, width, y, gridPaint);
        }

        long maxVal = 1;
        for (BarBucket b : buckets) {
            if (b.income > maxVal) maxVal = b.income;
            if (b.expense > maxVal) maxVal = b.expense;
        }

        int n = buckets.size();
        float slotWidth = (float) width / n;
        float barWidth = Math.min(12f * density, slotWidth * 0.28f);
        float gap = 3f * density;
        float cornerRadius = 4f * density;
        float baselineY = topPadding + chartHeight;

        for (int i = 0; i < n; i++) {
            BarBucket b = buckets.get(i);
            float centerX = slotWidth * i + slotWidth / 2f;

            if (b.income > 0) {
                float h = Math.max(4f * density, (float) b.income / maxVal * chartHeight * growProgress);
                barRect.set(centerX - barWidth - gap / 2f, baselineY - h, centerX - gap / 2f, baselineY);
                canvas.drawRoundRect(barRect, cornerRadius, cornerRadius, incomePaint);
            } else {
                barRect.set(centerX - barWidth - gap / 2f, baselineY - 2f * density, centerX - gap / 2f, baselineY);
                incomePaint.setAlpha(45);
                canvas.drawRoundRect(barRect, 2f, 2f, incomePaint);
                incomePaint.setAlpha(255);
            }

            if (b.expense > 0) {
                float h = Math.max(4f * density, (float) b.expense / maxVal * chartHeight * growProgress);
                barRect.set(centerX + gap / 2f, baselineY - h, centerX + barWidth + gap / 2f, baselineY);
                canvas.drawRoundRect(barRect, cornerRadius, cornerRadius, expensePaint);
            } else {
                barRect.set(centerX + gap / 2f, baselineY - 2f * density, centerX + barWidth + gap / 2f, baselineY);
                expensePaint.setAlpha(45);
                canvas.drawRoundRect(barRect, 2f, 2f, expensePaint);
                expensePaint.setAlpha(255);
            }

            canvas.drawText(b.label, centerX, height - 6f * density, labelPaint);
        }
    }
}
