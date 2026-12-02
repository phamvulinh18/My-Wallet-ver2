package com.mywallet.utils;

import android.app.Activity;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import com.mywallet.R;

public class AppToast {

    public enum Type {
        SUCCESS, ERROR, INFO
    }

    public static void success(Activity activity, String message) {
        show(activity, message, Type.SUCCESS);
    }

    public static void error(Activity activity, String message) {
        show(activity, message, Type.ERROR);
    }

    public static void info(Activity activity, String message) {
        show(activity, message, Type.INFO);
    }

    public static void show(Activity activity, String message, Type type) {
        if (activity == null || activity.isFinishing()) return;

        LayoutInflater inflater = activity.getLayoutInflater();
        View layout = inflater.inflate(R.layout.layout_custom_toast, null);

        ImageView ivIcon = layout.findViewById(R.id.iv_toast_icon);
        TextView tvMsg = layout.findViewById(R.id.tv_toast_message);

        tvMsg.setText(message);

        switch (type) {
            case SUCCESS:
                ivIcon.setImageResource(R.drawable.ic_toast_success);
                break;
            case ERROR:
                ivIcon.setImageResource(R.drawable.ic_toast_error);
                break;
            case INFO:
            default:
                ivIcon.setImageResource(R.drawable.ic_toast_info);
                break;
        }

        Toast toast = new Toast(activity.getApplicationContext());
        toast.setDuration(type == Type.ERROR ? Toast.LENGTH_LONG : Toast.LENGTH_SHORT);
        toast.setView(layout);
        // Hiển thị ở góc trên bên phải màn hình theo yêu cầu
        toast.setGravity(Gravity.TOP | Gravity.END, 32, 110);
        toast.show();
    }
}
