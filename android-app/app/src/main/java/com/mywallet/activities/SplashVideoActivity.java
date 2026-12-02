package com.mywallet.activities;

import android.content.Intent;
import android.content.res.AssetFileDescriptor;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Bundle;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.WindowInsetsController;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.mywallet.R;
import com.mywallet.databinding.ActivitySplashVideoBinding;
import com.mywallet.network.AuthSessionManager;

/**
 * Màn hình Intro Video toàn màn hình khi khởi động ứng dụng.
 * Tự động phát trọn vẹn intro_video.mp4 rồi chuyển mượt sang AuthActivity / HomeActivity.
 */
public class SplashVideoActivity extends AppCompatActivity implements TextureView.SurfaceTextureListener {

    private ActivitySplashVideoBinding binding;
    private MediaPlayer mediaPlayer;
    private boolean hasNavigated = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivitySplashVideoBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        configureEdgeToEdgeLight();

        binding.textureSplashVideo.setSurfaceTextureListener(this);
        binding.btnSkipVideoIntro.setOnClickListener(v -> proceedNext());
    }

    private void configureEdgeToEdgeLight() {
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            getWindow().setStatusBarContrastEnforced(false);
            getWindow().setNavigationBarContrastEnforced(false);
        }
        int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        getWindow().getDecorView().setSystemUiVisibility(flags);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) {
                c.setSystemBarsAppearance(
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                );
            }
        }
    }

    @Override
    public void onSurfaceTextureAvailable(@NonNull SurfaceTexture surfaceTexture, int width, int height) {
        startVideoPlayback(new Surface(surfaceTexture), width, height);
    }

    @Override
    public void onSurfaceTextureSizeChanged(@NonNull SurfaceTexture surface, int width, int height) {
        if (mediaPlayer != null) {
            applyCenterCropTransform(width, height, mediaPlayer.getVideoWidth(), mediaPlayer.getVideoHeight());
        }
    }

    @Override
    public boolean onSurfaceTextureDestroyed(@NonNull SurfaceTexture surface) {
        releaseMediaPlayer();
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(@NonNull SurfaceTexture surface) {
    }

    private void startVideoPlayback(Surface surface, int viewW, int viewH) {
        try {
            mediaPlayer = new MediaPlayer();
            AssetFileDescriptor afd = getResources().openRawResourceFd(R.raw.intro_video);
            mediaPlayer.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            afd.close();

            mediaPlayer.setSurface(surface);
            mediaPlayer.setLooping(false);
            mediaPlayer.setVolume(1f, 1f);

            mediaPlayer.setOnVideoSizeChangedListener((mp, videoW, videoH) ->
                    applyCenterCropTransform(viewW, viewH, videoW, videoH));

            mediaPlayer.setOnInfoListener((mp, what, extra) -> {
                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                    binding.textureSplashVideo.animate().alpha(1f).setDuration(140).start();
                }
                return false;
            });

            mediaPlayer.setOnPreparedListener(mp -> {
                applyCenterCropTransform(viewW, viewH, mp.getVideoWidth(), mp.getVideoHeight());
                mp.start();
            });

            mediaPlayer.setOnCompletionListener(mp -> proceedNext());
            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                proceedNext();
                return true;
            });

            mediaPlayer.prepareAsync();
        } catch (Exception e) {
            proceedNext();
        }
    }

    private void applyCenterCropTransform(int viewW, int viewH, int videoW, int videoH) {
        if (viewW <= 0 || viewH <= 0 || videoW <= 0 || videoH <= 0) return;

        float viewRatio = (float) viewW / viewH;
        float videoRatio = (float) videoW / videoH;
        float scaleX = 1f;
        float scaleY = 1f;

        if (videoRatio > viewRatio) {
            // Full-bleed edge-to-edge fill across height so zero horizontal seams or bars ever appear
            scaleX = videoRatio / viewRatio;
        } else {
            scaleY = viewRatio / videoRatio;
        }

        Matrix matrix = new Matrix();
        matrix.setScale(scaleX, scaleY, viewW / 2f, viewH / 2f);
        binding.textureSplashVideo.setTransform(matrix);
    }

    private synchronized void proceedNext() {
        if (hasNavigated) return;
        hasNavigated = true;
        releaseMediaPlayer();

        AuthSessionManager sm = AuthSessionManager.getInstance(this);
        Intent nextIntent;
        if (sm.isLoggedIn()) {
            nextIntent = new Intent(this, sm.isOnboardingCompleted() ? HomeActivity.class : MainActivity.class);
        } else {
            nextIntent = new Intent(this, AuthActivity.class);
        }
        startActivity(nextIntent);
        overridePendingTransition(R.anim.splash_fade_in, R.anim.splash_fade_out);
        finish();
    }

    private void releaseMediaPlayer() {
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) {
                    mediaPlayer.stop();
                }
            } catch (Exception ignored) {
            }
            try {
                mediaPlayer.release();
            } catch (Exception ignored) {
            }
            mediaPlayer = null;
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) mediaPlayer.pause();
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mediaPlayer != null && !hasNavigated) {
            try {
                if (!mediaPlayer.isPlaying()) mediaPlayer.start();
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        releaseMediaPlayer();
    }
}
