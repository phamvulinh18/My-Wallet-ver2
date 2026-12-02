package com.mywallet.views;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.PathInterpolator;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Biểu đồ hình khuyên (Donut Chart) chuẩn Apple iOS Health / Finance style.
 * Vẽ các cung danh mục sắc nét, có khe hở nhẹ khi nhiều danh mục, hiển thị thông tin ở giữa.
 */
public class DonutChartView extends View {

    public static class Slice {
        public final String category;
        public final long amount;
        public final int color;

        public Slice(String category, long amount, int color) {
            this.category = category;
            this.amount = amount;
            this.color = color;
        }
    }

    public interface OnSliceClickListener {
        void onSliceClick(int index, Slice slice);
    }

    private final List<Slice> slices = new ArrayList<>();
    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint emptyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint amountPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcRect = new RectF();

    private String centerTitle = "Chi tiêu";
    private String centerAmount = "0đ";
    private long numericCenterAmount = 0L;
    private String centerSubtitle = "0 danh mục";
    private int centerAmountColor = Color.parseColor("#E56B73");
    private int selectedIndex = -1;
    private float sweepProgress = 1f;
    private ValueAnimator sweepAnimator;
    private OnSliceClickListener listener;

    public DonutChartView(Context context) {
        super(context);
        init();
    }

    public DonutChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public DonutChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        float density = getResources().getDisplayMetrics().density;

        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeCap(Paint.Cap.BUTT);

        emptyPaint.setStyle(Paint.Style.STROKE);
        emptyPaint.setColor(Color.parseColor("#E2EEFA"));

        titlePaint.setColor(Color.parseColor("#64748B"));
        titlePaint.setTextSize(11f * density);
        titlePaint.setTextAlign(Paint.Align.CENTER);

        amountPaint.setColor(centerAmountColor);
        amountPaint.setTextSize(14.5f * density);
        amountPaint.setFakeBoldText(true);
        amountPaint.setTextAlign(Paint.Align.CENTER);

        subPaint.setColor(Color.parseColor("#64748B"));
        subPaint.setTextSize(10.5f * density);
        subPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setSlices(List<Slice> newSlices, String title, String formattedAmount, String subtitle, int amountColor) {
        setSlices(newSlices, title, formattedAmount, subtitle, amountColor, false);
    }

    public void setSlices(List<Slice> newSlices, String title, String formattedAmount, String subtitle, int amountColor, boolean animate) {
        setSlices(newSlices, title, formattedAmount, subtitle, amountColor, -1L, animate);
    }

    public void setSlicesWithCounter(List<Slice> newSlices, String title, long targetAmount, String subtitle, int amountColor, boolean animate) {
        setSlices(newSlices, title, com.mywallet.utils.MoneyAnimator.formatCurrency(targetAmount), subtitle, amountColor, targetAmount, animate);
    }

    private void setSlices(List<Slice> newSlices, String title, String formattedAmount, String subtitle, int amountColor, long targetNumeric, boolean animate) {
        slices.clear();
        if (newSlices != null) {
            slices.addAll(newSlices);
        }
        final long prevAmount = this.numericCenterAmount;
        if (targetNumeric >= 0) {
            this.numericCenterAmount = targetNumeric;
        }
        this.centerTitle = title;
        this.centerAmount = formattedAmount;
        this.centerSubtitle = subtitle;
        this.centerAmountColor = amountColor;
        this.amountPaint.setColor(amountColor);
        this.selectedIndex = -1;

        if (animate && (!slices.isEmpty() || targetNumeric >= 0)) {
            if (sweepAnimator != null) sweepAnimator.cancel();
            sweepProgress = 0.05f;
            sweepAnimator = ValueAnimator.ofFloat(0.05f, 1f);
            sweepAnimator.setDuration(420);
            sweepAnimator.setInterpolator(new PathInterpolator(0.22f, 1f, 0.36f, 1f));
            sweepAnimator.addUpdateListener(anim -> {
                sweepProgress = (float) anim.getAnimatedValue();
                if (targetNumeric >= 0) {
                    long cur = Math.round(prevAmount + (targetNumeric - prevAmount) * (double) sweepProgress);
                    this.centerAmount = com.mywallet.utils.MoneyAnimator.formatCurrency(cur);
                }
                invalidate();
            });
            sweepAnimator.start();
        } else {
            sweepProgress = 1f;
            invalidate();
        }
    }

    public void setSelectedIndex(int index) {
        this.selectedIndex = index;
        invalidate();
    }

    public void setOnSliceClickListener(OnSliceClickListener listener) {
        this.listener = listener;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) return;

        float density = getResources().getDisplayMetrics().density;
        float strokeWidth = 22f * density;
        float padding = strokeWidth / 2f + 6f * density;
        float size = Math.min(width, height) - padding * 2;
        float left = (width - size) / 2f;
        float top = (height - size) / 2f;

        arcRect.set(left, top, left + size, top + size);
        arcPaint.setStrokeWidth(strokeWidth);
        emptyPaint.setStrokeWidth(strokeWidth);

        long total = 0;
        for (Slice s : slices) {
            total += Math.max(0, s.amount);
        }

        if (total <= 0 || slices.isEmpty()) {
            canvas.drawOval(arcRect, emptyPaint);
        } else if (slices.size() == 1) {
            arcPaint.setColor(slices.get(0).color);
            canvas.drawArc(arcRect, -90f, 360f * sweepProgress, false, arcPaint);
        } else {
            float gapDeg = 2.5f;
            float availableDeg = (360f - (slices.size() * gapDeg)) * sweepProgress;
            float currentAngle = -90f;

            for (int i = 0; i < slices.size(); i++) {
                Slice s = slices.get(i);
                float sweep = (float) s.amount / total * availableDeg;
                if (sweep < 1f) sweep = 1f;

                arcPaint.setColor(s.color);
                if (selectedIndex != -1 && selectedIndex == i) {
                    arcPaint.setStrokeWidth(strokeWidth + 4f * density);
                } else {
                    arcPaint.setStrokeWidth(strokeWidth);
                }
                canvas.drawArc(arcRect, currentAngle, sweep, false, arcPaint);
                currentAngle += sweep + (gapDeg * sweepProgress);
            }
        }

        // Center text stack (vertical center alignment)
        float cx = width / 2f;
        float cy = height / 2f;

        canvas.drawText(centerTitle, cx, cy - 13f * density, titlePaint);
        canvas.drawText(centerAmount, cx, cy + 5f * density, amountPaint);
        canvas.drawText(centerSubtitle, cx, cy + 21f * density, subPaint);
    }

    private float downX, downY;

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            downX = event.getX();
            downY = event.getY();
            return true;
        }
        if (event.getAction() == MotionEvent.ACTION_UP && listener != null && !slices.isEmpty()) {
            float slop = 14f * getResources().getDisplayMetrics().density;
            if (Math.hypot(event.getX() - downX, event.getY() - downY) > slop) {
                return true;
            }
            float dx = event.getX() - getWidth() / 2f;
            float dy = event.getY() - getHeight() / 2f;
            double angle = Math.toDegrees(Math.atan2(dy, dx)) + 90.0;
            if (angle < 0) angle += 360.0;

            long total = 0;
            for (Slice s : slices) total += s.amount;
            if (total > 0) {
                double accum = 0;
                for (int i = 0; i < slices.size(); i++) {
                    double span = (double) slices.get(i).amount / total * 360.0;
                    if (angle >= accum && angle <= accum + span) {
                        selectedIndex = (selectedIndex == i) ? -1 : i;
                        invalidate();
                        listener.onSliceClick(selectedIndex, selectedIndex == -1 ? null : slices.get(i));
                        performClick();
                        return true;
                    }
                    accum += span;
                }
            }
        }
        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
