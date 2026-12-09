package com.stockfish.chessmind;

import android.app.*;
import android.content.Intent;
import android.graphics.*;
import android.hardware.display.*;
import android.media.*;
import android.media.projection.*;
import android.os.*;
import java.nio.ByteBuffer;

/** User-consented screen capture; frame processing runs off the UI thread and is rate-limited. */
public class ScreenCaptureService extends Service {
    public static final String EXTRA_RESULT_CODE = "result_code", EXTRA_RESULT_DATA = "result_data";
    private static final String CHANNEL = "chess_capture";
    private static final long MIN_FRAME_INTERVAL_MS = 900;

    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private HandlerThread visionThread;
    private Handler visionHandler;
    private volatile long lastFrameProcessedAt;
    private final Object lifecycleLock = new Object();
    private boolean destroyed;

    @Override public void onCreate() {
        super.onCreate();
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL, "التقاط شاشة الشطرنج", NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE))
                    .createNotificationChannel(channel);
        }
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        startForeground(42, builder.setContentTitle("مساعد الشطرنج")
                .setContentText("التقاط الشاشة نشط بإذنك")
                .setSmallIcon(android.R.drawable.ic_menu_camera).build());
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) { stopSelf(); return START_NOT_STICKY; }
        if (projection != null) return START_NOT_STICKY;

        int code = intent.getIntExtra(EXTRA_RESULT_CODE, 0);
        Intent data = intent.getParcelableExtra(EXTRA_RESULT_DATA);
        MediaProjectionManager manager =
                (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        projection = manager.getMediaProjection(code, data);
        if (projection == null) { stopSelf(); return START_NOT_STICKY; }

        visionThread = new HandlerThread("ChessMind-Vision");
        visionThread.start();
        visionHandler = new Handler(visionThread.getLooper());
        visionHandler.post(() -> {
            PieceClassifier classifier = null;
            String loadError = null;
            try {
                classifier = TFLitePieceClassifier.createIfAvailable(getApplicationContext());
            } catch (Exception error) {
                loadError = error.getMessage();
            }

            synchronized (lifecycleLock) {
                if (destroyed) {
                    if (classifier != null) classifier.close();
                    return;
                }
                if (loadError == null) {
                    BoardVision.setPieceClassifier(classifier);
                } else {
                    BoardVision.setPieceClassifier(null);
                    BoardVision.setClassifierStatus("تعذر تحميل نموذج الرؤية: " + loadError);
                }
            }
        });

        android.util.DisplayMetrics metrics = new android.util.DisplayMetrics();
        android.view.WindowManager windowManager =
                (android.view.WindowManager) getSystemService(WINDOW_SERVICE);
        windowManager.getDefaultDisplay().getRealMetrics(metrics);
        int width = metrics.widthPixels;
        int height = metrics.heightPixels;
        int dpi = metrics.densityDpi;

        reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2);
        reader.setOnImageAvailableListener(source -> {
            long now = SystemClock.elapsedRealtime();
            if (now - lastFrameProcessedAt < MIN_FRAME_INTERVAL_MS) {
                Image skipped = source.acquireLatestImage();
                if (skipped != null) skipped.close();
                return;
            }
            lastFrameProcessedAt = now;

            Image image = null;
            Bitmap padded = null;
            Bitmap frame = null;
            try {
                image = source.acquireLatestImage();
                if (image == null) return;
                Image.Plane plane = image.getPlanes()[0];
                ByteBuffer buffer = plane.getBuffer();
                int rowStride = plane.getRowStride();
                int pixelStride = plane.getPixelStride();
                int paddedWidth = width + (rowStride - pixelStride * width) / pixelStride;
                padded = Bitmap.createBitmap(paddedWidth, height, Bitmap.Config.ARGB_8888);
                buffer.rewind();
                padded.copyPixelsFromBuffer(buffer);
                frame = Bitmap.createBitmap(padded, 0, 0, width, height);
                BoardVision.onFrame(getApplicationContext(), frame);
            } catch (Exception ignored) {
                // A transient capture failure must not be interpreted as a chess position.
            } finally {
                if (frame != null && frame != padded && !frame.isRecycled()) frame.recycle();
                if (padded != null && !padded.isRecycled()) padded.recycle();
                if (image != null) image.close();
            }
        }, visionHandler);

        display = projection.createVirtualDisplay("ChessMindCapture", width, height, dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.getSurface(), null, visionHandler);
        projection.registerCallback(new MediaProjection.Callback() {
            @Override public void onStop() { stopSelf(); }
        }, visionHandler);
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        synchronized (lifecycleLock) {
            destroyed = true;
            BoardVision.setPieceClassifier(null);
        }
        if (display != null) display.release();
        if (reader != null) reader.close();
        if (projection != null) projection.stop();
        BoardVision.clearVisualSnapshot();
        if (visionThread != null) {
            visionThread.quitSafely();
            visionThread = null;
            visionHandler = null;
        }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
