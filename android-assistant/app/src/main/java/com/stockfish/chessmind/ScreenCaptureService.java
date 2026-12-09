package com.stockfish.chessmind;
import android.app.*;
import android.content.Intent;
import android.graphics.*;
import android.hardware.display.*;
import android.media.*;
import android.media.projection.*;
import android.os.*;
import java.nio.ByteBuffer;

public class ScreenCaptureService extends Service {
    public static final String EXTRA_RESULT_CODE="result_code", EXTRA_RESULT_DATA="result_data";
    private static final String CHANNEL="chess_capture";
    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;

    @Override public void onCreate() {
        super.onCreate();
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL,"التقاط شاشة الشطرنج",NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(channel);
        }
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this,CHANNEL) : new Notification.Builder(this);
        startForeground(42,builder.setContentTitle("مساعد الشطرنج")
                .setContentText("التقاط الشاشة نشط بإذنك")
                .setSmallIcon(android.R.drawable.ic_menu_camera).build());
    }

    @Override public int onStartCommand(Intent intent,int flags,int startId) {
        if (intent==null) { stopSelf(); return START_NOT_STICKY; }
        int code=intent.getIntExtra(EXTRA_RESULT_CODE,0);
        Intent data=intent.getParcelableExtra(EXTRA_RESULT_DATA);
        MediaProjectionManager manager=(MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);
        projection=manager.getMediaProjection(code,data);
        if (projection==null) { stopSelf(); return START_NOT_STICKY; }

        android.util.DisplayMetrics m=new android.util.DisplayMetrics();
        android.view.WindowManager wm=(android.view.WindowManager)getSystemService(WINDOW_SERVICE);
        wm.getDefaultDisplay().getRealMetrics(m);
        int w=m.widthPixels,h=m.heightPixels,dpi=m.densityDpi;
        reader=ImageReader.newInstance(w,h,PixelFormat.RGBA_8888,2);
        reader.setOnImageAvailableListener(src -> {
            Image image=null;
            try {
                image=src.acquireLatestImage();
                if(image==null)return;
                Image.Plane p=image.getPlanes()[0];
                ByteBuffer buffer=p.getBuffer();
                int stride=p.getRowStride(), pixel=p.getPixelStride();
                Bitmap padded=Bitmap.createBitmap(w+(stride-pixel*w)/pixel,h,Bitmap.Config.ARGB_8888);
                buffer.rewind(); padded.copyPixelsFromBuffer(buffer);
                Bitmap frame=Bitmap.createBitmap(padded,0,0,w,h);
                padded.recycle(); BoardVision.onFrame(frame); frame.recycle();
            } catch(Exception ignored) {
            } finally { if(image!=null)image.close(); }
        },new Handler(Looper.getMainLooper()));
        display=projection.createVirtualDisplay("ChessMindCapture",w,h,dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,null);
        projection.registerCallback(new MediaProjection.Callback(){@Override public void onStop(){stopSelf();}},
                new Handler(Looper.getMainLooper()));
        return START_NOT_STICKY;
    }
    @Override public void onDestroy() {
        if(display!=null)display.release();
        if(reader!=null)reader.close();
        if(projection!=null)projection.stop();
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent){return null;}
}
