package com.androidinspain.babymode;

import android.accessibilityservice.AccessibilityService;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.media.AudioAttributes;
import android.media.effect.Effect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.service.quicksettings.TileService;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.app.NotificationCompat;

public class TouchBlockerService extends AccessibilityService {

    private String TAG = getClass().getName();
    private WindowManager wm;
    private Vibrator vibrator;
    private int vibrateTime = 50; // ms
    private FrameLayout blockerLayout;
    private boolean isVolUpPressed = false;
    private boolean isVolDownPressed = false;
    private boolean helpShown = false;
    public static boolean isBlockActive = false;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        vibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        helpShown = false;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {}

    @Override
    public void onInterrupt() {}

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        int keyCode = event.getKeyCode();
        int action = event.getAction();

        // 1. Si el bloqueo no está activo, dejar pasar todo
        if (!isBlockActive) {
            return super.onKeyEvent(event);
        }

        // 2. Filtrar solo las teclas de volumen
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {

            if (action == KeyEvent.ACTION_DOWN) {
                if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) isVolUpPressed = true;
                if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) isVolDownPressed = true;

                // ¿Están las dos presionadas a la vez?
                if (isVolUpPressed && isVolDownPressed) {
                    quitarBloqueo();
                    // Resetear estados para evitar bucles
                    isVolUpPressed = false;
                    isVolDownPressed = false;
                    return true; // Bloqueamos el volumen para que no aparezca el slider en pantalla
                }

                if (!(isVolUpPressed && isVolDownPressed) && !helpShown) {
                    showInfallibleMessage("Pantalla bloqueada. Pulsa Vol+ y Vol- a la vez para desbloquear");
                    helpShown = true;
                }
            }
            else if (action == KeyEvent.ACTION_UP) {
                if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) isVolUpPressed = false;
                if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) isVolDownPressed = false;
            }

        }

        return super.onKeyEvent(event);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.d(TAG, "onStartCommand");
        crearCanalNotificacion();

        Notification notification = new NotificationCompat.Builder(this, "BLOCK_CHANNEL_ID")
                .setContentTitle("Baby Mode activo")
                .setContentText("Pulsa a la vez la tecla de subir y bajar volumen para desactivarlo")
                .setSmallIcon(R.drawable.ic_launcher_foreground) // Asegúrate de tener este icono
                .build();

        // ID de notificación único (no puede ser 0)
        startForeground(1, notification);

        if (intent != null && intent.hasExtra("ACCION")) {
            String accion = intent.getStringExtra("ACCION");
            Log.d(TAG, "ACCION: " + accion);
            if ("BLOQUEAR".equals(accion)) {
                activarBloqueo(); // El método que creamos antes
            } else if ("DESBLOQUEAR".equals(accion)) {
                quitarBloqueo();
                stopForeground(true);
            }
        }
        return START_STICKY;
    }

    // Método para activar el bloqueo (puedes llamarlo desde una notificación)
    private void activarBloqueo() {
        blockerLayout = new FrameLayout(this);

        blockerLayout.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LOW_PROFILE |
                        View.SYSTEM_UI_FLAG_FULLSCREEN |
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
                        View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY |
                        View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        );

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | // Mantenlo para no parar el vídeo
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN |
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS |
                        WindowManager.LayoutParams.FLAG_FULLSCREEN, // Fuerza el modo pantalla completa
                PixelFormat.TRANSLUCENT
        );

        // Al retornar 'true' en el OnTouchListener, el evento "muere" aquí
        // y no llega a las apps que hay debajo.
        blockerLayout.setOnTouchListener((v, event) -> true);

        wm.addView(blockerLayout, params);

        isBlockActive = true;
        TileService.requestListeningState(this, new ComponentName(this, TouchTileService.class));

        performGlobalAction(AccessibilityService.GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE);

        doVibrate();
        showInfallibleMessage("👶 Modo bebé activado");
    }

    private void quitarBloqueo() {
        if (blockerLayout != null && wm != null && blockerLayout.isAttachedToWindow()) {
            wm.removeView(blockerLayout);
            blockerLayout = null;
        }

        isBlockActive = false;
        TileService.requestListeningState(this, new ComponentName(this, TouchTileService.class));
        stopForeground(STOP_FOREGROUND_REMOVE);

        helpShown = false;
        doVibrate();
        showInfallibleMessage("👶 Modo bebé desactivado");
    }

    private void doVibrate() {
        Log.d(TAG, "doVibrate method");
        if (vibrator != null && vibrator.hasVibrator()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Log.d(TAG, "Vibrate EFFECT_CLICK");
                // Configuramos la vibración como una "Alerta" o "Media"
                AudioAttributes audioAttributes = new AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .build();

                VibrationEffect effect = VibrationEffect.createOneShot(vibrateTime, VibrationEffect.DEFAULT_AMPLITUDE);
                vibrator.vibrate(effect, audioAttributes);
            } else {
                Log.d(TAG, "Vibrate during " + vibrateTime + " ms");
                vibrator.vibrate(vibrateTime);
            }
        }
    }
    private void crearCanalNotificacion() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel canal = new NotificationChannel(
                    "BLOCK_CHANNEL_ID",
                    "Servicio de Bloqueo Infantil",
                    NotificationManager.IMPORTANCE_LOW
            );
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(canal);
            }
        }
    }

    private void showToast(final String message) {
        Log.d(TAG, "showToast");
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(getApplicationContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showInfallibleMessage(String texto) {
        WindowManager wm = (WindowManager) getSystemService(WINDOW_SERVICE);

        // Crear un TextView con estilo de Toast
        final TextView toastView = new TextView(this);
        toastView.setText(texto);
        toastView.setTextColor(Color.BLACK);
        toastView.setBackgroundResource(android.R.drawable.toast_frame); // Fondo nativo de Toast
        toastView.setPadding(100, 40, 100, 40);
        toastView.setGravity(Gravity.CENTER);

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, // Importante
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT);

        params.gravity = Gravity.BOTTOM;
        params.y = 200; // Distancia desde abajo

        wm.addView(toastView, params);

        // Quitarlo después de 2 segundos
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            try { wm.removeView(toastView); } catch (Exception ignored) {}
        }, 2000);
    }
}
