package com.mywallet.activities;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Matrix;
import android.net.Uri;
import android.os.Bundle;
import android.util.Size;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraControl;
import androidx.camera.core.CameraInfo;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.core.content.ContextCompat;
import android.media.ExifInterface;

import com.google.common.util.concurrent.ListenableFuture;
import com.mywallet.R;
import com.mywallet.databinding.ActivityCameraBinding;
import com.mywallet.utils.AppToast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CameraActivity extends AppCompatActivity {

    public static final String EXTRA_IMAGE_URI = "extra_image_uri";
    public static final String EXTRA_MODE = "extra_mode";
    public static final String MODE_AVATAR = "mode_avatar";
    public static final String MODE_TRANSACTION = "mode_transaction";
    private static final long MAX_FILE_SIZE_BYTES = 6 * 1024 * 1024; // 6MB

    private ActivityCameraBinding binding;
    private ImageCapture imageCapture;
    private Camera camera;
    private CameraSelector cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA;
    private int flashMode = ImageCapture.FLASH_MODE_OFF;
    private ExecutorService cameraExecutor;

    // Gallery Picker launcher
    private final ActivityResultLauncher<String> galleryLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    handleSelectedUri(uri);
                }
            }
    );

    // Post Capture launcher
    private final ActivityResultLauncher<Intent> postCaptureLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK) {
                    Intent resultIntent = new Intent();
                    if (result.getData() != null) {
                        resultIntent.putExtras(result.getData());
                    }
                    setResult(RESULT_OK, resultIntent);
                    finish();
                }
            }
    );

    // Permission launcher
    private final ActivityResultLauncher<String> permissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),
            isGranted -> {
                if (isGranted) {
                    startCamera();
                } else {
                    AppToast.info(this, "Cần cấp quyền máy ảnh để chụp ảnh đại diện!");
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityCameraBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        cameraExecutor = Executors.newSingleThreadExecutor();

        setupListeners();
        checkPermissionAndStartCamera();
    }

    private void checkPermissionAndStartCamera() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(this);

        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();

                Preview preview = new Preview.Builder()
                        .setTargetResolution(new Size(1024, 1024))
                        .build();
                preview.setSurfaceProvider(binding.previewView.getSurfaceProvider());

                imageCapture = new ImageCapture.Builder()
                        .setFlashMode(flashMode)
                        .setTargetResolution(new Size(1024, 1024))
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build();

                cameraProvider.unbindAll();
                camera = cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageCapture);

                updateZoomUI(1);

            } catch (ExecutionException | InterruptedException e) {
                AppToast.error(this, "Không thể khởi động máy ảnh: " + e.getMessage());
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void setupListeners() {
        // Top Cancel Button
        binding.btnCancelTop.setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });

        // Shutter Button -> Take Photo
        binding.btnShutter.setOnClickListener(v -> takePhoto());

        // Switch Camera (Flip front/back)
        binding.btnSwitchCamera.setOnClickListener(v -> {
            if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
                cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA;
            } else {
                cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA;
            }
            startCamera();
        });

        // Flash Toggle: Off -> On -> Auto
        binding.btnFlash.setOnClickListener(v -> toggleFlash());

        // Zoom buttons
        binding.btnZoom05.setOnClickListener(v -> setZoom(0.5f, 0));
        binding.btnZoom1x.setOnClickListener(v -> setZoom(1.0f, 1));
        binding.btnZoom2x.setOnClickListener(v -> setZoom(2.0f, 2));

        // Choose From Gallery
        binding.btnChooseFromGallery.setOnClickListener(v -> galleryLauncher.launch("image/*"));

        // Skip photo -> Open PostCaptureActivity in No Photo mode
        binding.btnSkipPhoto.setOnClickListener(v -> {
            Intent intent = new Intent(this, PostCaptureActivity.class);
            intent.putExtra(PostCaptureActivity.EXTRA_IS_NO_PHOTO, true);
            startActivity(intent);
            finish();
        });

        // Menu click -> Open BatchInputActivity (Nhập hàng loạt)
        binding.btnMenu.setOnClickListener(v -> {
            Intent intent = new Intent(this, BatchInputActivity.class);
            startActivity(intent);
        });
    }

    private void toggleFlash() {
        if (imageCapture == null) return;

        if (flashMode == ImageCapture.FLASH_MODE_OFF) {
            flashMode = ImageCapture.FLASH_MODE_ON;
            binding.ivFlashIcon.setImageResource(R.drawable.ic_camera_flash_on);
            binding.tvFlashLabel.setText("Bật");
            binding.tvFlashLabel.setTextColor(Color.parseColor("#FACC15"));
        } else if (flashMode == ImageCapture.FLASH_MODE_ON) {
            flashMode = ImageCapture.FLASH_MODE_AUTO;
            binding.ivFlashIcon.setImageResource(R.drawable.ic_camera_flash_on);
            binding.tvFlashLabel.setText("Tự động");
            binding.tvFlashLabel.setTextColor(Color.WHITE);
        } else {
            flashMode = ImageCapture.FLASH_MODE_OFF;
            binding.ivFlashIcon.setImageResource(R.drawable.ic_camera_flash_off);
            binding.tvFlashLabel.setText("Tắt");
            binding.tvFlashLabel.setTextColor(Color.WHITE);
        }

        imageCapture.setFlashMode(flashMode);
    }

    private void setZoom(float zoomRatio, int index) {
        if (camera != null) {
            CameraControl control = camera.getCameraControl();
            CameraInfo info = camera.getCameraInfo();
            float max = info.getZoomState().getValue() != null ? info.getZoomState().getValue().getMaxZoomRatio() : 1.0f;
            float min = info.getZoomState().getValue() != null ? info.getZoomState().getValue().getMinZoomRatio() : 1.0f;

            float target = Math.max(min, Math.min(zoomRatio, max));
            control.setZoomRatio(target);
        }
        updateZoomUI(index);
    }

    private void updateZoomUI(int activeIndex) {
        binding.btnZoom05.setTextColor(activeIndex == 0 ? Color.parseColor("#FACC15") : Color.WHITE);
        binding.btnZoom1x.setTextColor(activeIndex == 1 ? Color.parseColor("#FACC15") : Color.WHITE);
        binding.btnZoom2x.setTextColor(activeIndex == 2 ? Color.parseColor("#FACC15") : Color.WHITE);
    }

    private void takePhoto() {
        if (imageCapture == null) return;

        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(System.currentTimeMillis());
        File rawPhotoFile = new File(getCacheDir(), "raw_" + timeStamp + ".jpg");

        ImageCapture.OutputFileOptions outputOptions = new ImageCapture.OutputFileOptions.Builder(rawPhotoFile).build();

        imageCapture.takePicture(
                outputOptions,
                ContextCompat.getMainExecutor(this),
                new ImageCapture.OnImageSavedCallback() {
                    @Override
                    public void onImageSaved(@NonNull ImageCapture.OutputFileResults outputFileResults) {
                        // Process, crop to 1:1 square and resize to exactly 1024x1024
                        cameraExecutor.execute(() -> {
                            File squareFile = processAndCropTo1024Square(rawPhotoFile, timeStamp);
                            runOnUiThread(() -> {
                                if (squareFile != null && squareFile.exists()) {
                                    if (squareFile.length() > MAX_FILE_SIZE_BYTES) {
                                        AppToast.error(CameraActivity.this, "Ảnh vượt quá kích thước 6MB, vui lòng thử lại!");
                                        squareFile.delete();
                                        return;
                                    }
                                    Uri savedUri = Uri.fromFile(squareFile);
                                    returnResultWithUri(savedUri);
                                } else {
                                    AppToast.error(CameraActivity.this, "Lỗi xử lý ảnh vuông 1024x1024!");
                                }
                            });
                        });
                    }

                    @Override
                    public void onError(@NonNull ImageCaptureException exception) {
                        AppToast.error(CameraActivity.this, "Chụp ảnh thất bại: " + exception.getMessage());
                    }
                }
        );
    }

    private File processAndCropTo1024Square(File sourceFile, String timeStamp) {
        try {
            // Read orientation from EXIF
            ExifInterface exif = new ExifInterface(sourceFile.getAbsolutePath());
            int orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            int rotationAngle = 0;
            if (orientation == ExifInterface.ORIENTATION_ROTATE_90) {
                rotationAngle = 90;
            } else if (orientation == ExifInterface.ORIENTATION_ROTATE_180) {
                rotationAngle = 180;
            } else if (orientation == ExifInterface.ORIENTATION_ROTATE_270) {
                rotationAngle = 270;
            }

            Bitmap bitmap = BitmapFactory.decodeFile(sourceFile.getAbsolutePath());
            if (bitmap == null) return null;

            // Rotate if needed
            if (rotationAngle != 0) {
                Matrix matrix = new Matrix();
                matrix.postRotate(rotationAngle);
                Bitmap rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
                if (rotated != bitmap) {
                    bitmap.recycle();
                    bitmap = rotated;
                }
            }

            // Center crop to 1:1
            int width = bitmap.getWidth();
            int height = bitmap.getHeight();
            int squareDimension = Math.min(width, height);
            int xOffset = (width - squareDimension) / 2;
            int yOffset = (height - squareDimension) / 2;

            Bitmap croppedBitmap = Bitmap.createBitmap(bitmap, xOffset, yOffset, squareDimension, squareDimension);
            if (croppedBitmap != bitmap) {
                bitmap.recycle();
            }

            // Scale to exactly 1024x1024
            Bitmap scaledBitmap = Bitmap.createScaledBitmap(croppedBitmap, 1024, 1024, true);
            if (scaledBitmap != croppedBitmap) {
                croppedBitmap.recycle();
            }

            // Save to final square file
            File squareFile = new File(getCacheDir(), "square_1024_" + timeStamp + ".jpg");
            FileOutputStream fos = new FileOutputStream(squareFile);
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos);
            fos.flush();
            fos.close();
            scaledBitmap.recycle();

            // Clean up raw file
            sourceFile.delete();

            return squareFile;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    private void handleSelectedUri(Uri uri) {
        cameraExecutor.execute(() -> {
            try {
                InputStream inputStream = getContentResolver().openInputStream(uri);
                if (inputStream == null) return;

                Bitmap bitmap = BitmapFactory.decodeStream(inputStream);
                inputStream.close();
                if (bitmap == null) return;

                // Center crop to 1:1
                int width = bitmap.getWidth();
                int height = bitmap.getHeight();
                int squareDim = Math.min(width, height);
                int xOffset = (width - squareDim) / 2;
                int yOffset = (height - squareDim) / 2;

                Bitmap croppedBitmap = Bitmap.createBitmap(bitmap, xOffset, yOffset, squareDim, squareDim);
                if (croppedBitmap != bitmap) {
                    bitmap.recycle();
                }

                // Scale to 1024x1024
                Bitmap scaledBitmap = Bitmap.createScaledBitmap(croppedBitmap, 1024, 1024, true);
                if (scaledBitmap != croppedBitmap) {
                    croppedBitmap.recycle();
                }

                String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(System.currentTimeMillis());
                File squareFile = new File(getCacheDir(), "gallery_1024_" + timeStamp + ".jpg");
                FileOutputStream fos = new FileOutputStream(squareFile);
                scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 92, fos);
                fos.flush();
                fos.close();
                scaledBitmap.recycle();

                runOnUiThread(() -> returnResultWithUri(Uri.fromFile(squareFile)));
            } catch (Exception e) {
                runOnUiThread(() -> AppToast.error(this, "Lỗi xử lý ảnh thư viện: " + e.getMessage()));
            }
        });
    }

    private void returnResultWithUri(Uri uri) {
        String mode = getIntent().getStringExtra(EXTRA_MODE);
        if (MODE_AVATAR.equals(mode)) {
            AppToast.success(this, "Đã cập nhật ảnh đại diện!");
            Intent resultIntent = new Intent();
            resultIntent.putExtra(EXTRA_IMAGE_URI, uri.toString());
            setResult(RESULT_OK, resultIntent);
            finish();
        } else {
            // Transaction mode -> Transition to PostCaptureActivity (giao diện khi chụp xong)
            Intent postCaptureIntent = new Intent(this, PostCaptureActivity.class);
            postCaptureIntent.putExtra(PostCaptureActivity.EXTRA_IMAGE_URI, uri.toString());
            postCaptureLauncher.launch(postCaptureIntent);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (cameraExecutor != null) {
            cameraExecutor.shutdown();
        }
    }
}
