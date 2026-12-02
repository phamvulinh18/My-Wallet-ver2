package com.mywallet.utils;

import android.animation.ValueAnimator;
import android.view.animation.PathInterpolator;
import android.widget.TextView;

import com.mywallet.R;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Hiệu ứng nhảy số tiền mượt (Rolling Counter) chuẩn Apple iOS Finance.
 */
public class MoneyAnimator {

    private static final PathInterpolator LIQUID_EASE = new PathInterpolator(0.22f, 1f, 0.36f, 1f);
    private static final DecimalFormat MONEY_FORMAT;

    static {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        symbols.setGroupingSeparator(',');
        MONEY_FORMAT = new DecimalFormat("#,###", symbols);
    }

    public static String formatCurrency(long value) {
        return MONEY_FORMAT.format(value) + "đ";
    }

    public static void animateAmount(TextView tv, long targetAmount, String prefix, String suffix, long durationMs) {
        if (tv == null) return;

        Object prevTag = tv.getTag(R.id.tag_money_value);
        long startAmount = (prevTag instanceof Long) ? (Long) prevTag : 0L;

        Object existingAnim = tv.getTag(R.id.tag_money_animator);
        if (existingAnim instanceof ValueAnimator) {
            ((ValueAnimator) existingAnim).cancel();
        }

        if (startAmount == targetAmount && prevTag != null) {
            tv.setText(prefix + MONEY_FORMAT.format(targetAmount) + suffix);
            return;
        }

        ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(durationMs);
        animator.setInterpolator(LIQUID_EASE);
        animator.addUpdateListener(anim -> {
            float f = (float) anim.getAnimatedValue();
            long current = Math.round(startAmount + (targetAmount - startAmount) * (double) f);
            tv.setTag(R.id.tag_money_value, current);
            tv.setText(prefix + MONEY_FORMAT.format(current) + suffix);
        });
        tv.setTag(R.id.tag_money_animator, animator);
        animator.start();
    }

    public static void animateSignedAmount(TextView tv, long targetSignedAmount, long durationMs) {
        if (tv == null) return;

        Object prevTag = tv.getTag(R.id.tag_money_value);
        long startAmount = (prevTag instanceof Long) ? (Long) prevTag : 0L;

        Object existingAnim = tv.getTag(R.id.tag_money_animator);
        if (existingAnim instanceof ValueAnimator) {
            ((ValueAnimator) existingAnim).cancel();
        }

        if (startAmount == targetSignedAmount && prevTag != null) {
            String sign = targetSignedAmount < 0 ? "-" : "";
            tv.setText(sign + MONEY_FORMAT.format(Math.abs(targetSignedAmount)) + "đ");
            return;
        }

        ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(durationMs);
        animator.setInterpolator(LIQUID_EASE);
        animator.addUpdateListener(anim -> {
            float f = (float) anim.getAnimatedValue();
            long current = Math.round(startAmount + (targetSignedAmount - startAmount) * (double) f);
            tv.setTag(R.id.tag_money_value, current);
            String sign = current < 0 ? "-" : "";
            tv.setText(sign + MONEY_FORMAT.format(Math.abs(current)) + "đ");
        });
        tv.setTag(R.id.tag_money_animator, animator);
        animator.start();
    }
}
