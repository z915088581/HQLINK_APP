package com.hqzl.car;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.hardware.Camera;
import android.os.Bundle;
import android.view.Gravity;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** 轻量扫码页（Camera1 + ZXing core），只识别二维码，结果放在 Intent extra "text" 里返回。 */
public class ScanActivity extends Activity implements SurfaceHolder.Callback, Camera.PreviewCallback {
    private static final int REQ_CAM = 11;
    private SurfaceView sv;
    private Camera cam;
    private final Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
    private boolean busy = false;
    private boolean finished = false;

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        sv = new SurfaceView(this);
        root.addView(sv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView tv = new TextView(this);
        tv.setText("将二维码放入取景画面内，自动识别");
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(15);
        tv.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(96);
        lp.gravity = Gravity.BOTTOM;
        root.addView(tv, lp);

        setContentView(root);
        sv.getHolder().addCallback(this);

        List<BarcodeFormat> fmts = new ArrayList<>();
        fmts.add(BarcodeFormat.QR_CODE);
        hints.put(DecodeHintType.POSSIBLE_FORMATS, fmts);
        hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        hints.put(DecodeHintType.CHARACTER_SET, "UTF-8");

        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAM);
        }
    }

    @Override
    public void onRequestPermissionsResult(int rc, String[] perms, int[] grant) {
        super.onRequestPermissionsResult(rc, perms, grant);
        if (rc == REQ_CAM) {
            if (grant.length > 0 && grant[0] == PackageManager.PERMISSION_GRANTED) {
                openCamera();
            } else {
                failAndFinish("未授予相机权限，无法扫码");
            }
        }
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        openCamera();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int w, int h) {
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        releaseCamera();
    }

    private void openCamera() {
        if (cam != null) return;
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return;
        try {
            cam = Camera.open();
            if (cam == null) {
                failAndFinish("无法打开摄像头");
                return;
            }
            Camera.Parameters p = cam.getParameters();
            List<Camera.Size> sizes = p.getSupportedPreviewSizes();
            Camera.Size best = null;
            if (sizes != null) {
                for (Camera.Size s : sizes) {
                    if (s.width >= 640 && s.width <= 1280) {
                        if (best == null || s.width < best.width) best = s;
                    }
                }
            }
            if (best != null) p.setPreviewSize(best.width, best.height);
            List<String> fm = p.getSupportedFocusModes();
            if (fm != null && fm.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) {
                p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            } else if (fm != null && fm.contains(Camera.Parameters.FOCUS_MODE_AUTO)) {
                p.setFocusMode(Camera.Parameters.FOCUS_MODE_AUTO);
            }
            cam.setParameters(p);
            cam.setDisplayOrientation(90);
            cam.setPreviewDisplay(sv.getHolder());
            cam.setPreviewCallback(this);
            cam.startPreview();
        } catch (Exception e) {
            releaseCamera();
            failAndFinish("打开摄像头失败：" + e.getMessage());
        }
    }

    private void releaseCamera() {
        if (cam != null) {
            try {
                cam.setPreviewCallback(null);
                cam.stopPreview();
                cam.release();
            } catch (Exception ignored) {
            }
            cam = null;
        }
    }

    @Override
    public void onPreviewFrame(byte[] data, Camera camera) {
        if (busy || finished || data == null || camera == null) return;
        busy = true;
        try {
            Camera.Size sz = camera.getParameters().getPreviewSize();
            PlanarYUVLuminanceSource src = new PlanarYUVLuminanceSource(data, sz.width, sz.height, 0, 0, sz.width, sz.height, false);
            BinaryBitmap bmp = new BinaryBitmap(new HybridBinarizer(src));
            MultiFormatReader reader = new MultiFormatReader();
            Result r = reader.decode(bmp, hints);
            if (r != null && r.getText() != null && !r.getText().isEmpty()) {
                finished = true;
                final String t = r.getText();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Intent i = new Intent();
                        i.putExtra("text", t);
                        setResult(RESULT_OK, i);
                        finish();
                    }
                });
                return;
            }
        } catch (Exception ignored) {
        }
        busy = false;
    }

    private void failAndFinish(final String msg) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (msg != null) Toast.makeText(ScanActivity.this, msg, Toast.LENGTH_SHORT).show();
                setResult(RESULT_CANCELED);
                finish();
            }
        });
    }

    @Override
    protected void onDestroy() {
        releaseCamera();
        super.onDestroy();
    }
}