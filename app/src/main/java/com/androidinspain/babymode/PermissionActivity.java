package com.androidinspain.babymode;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;

import androidx.appcompat.app.AlertDialog;

import android.Manifest;
import android.content.pm.PackageManager;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

public class PermissionActivity extends Activity {

    private static final int REQ_CODE_NOTIF = 101;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // 1. Primero comprobamos si falta el permiso de notificaciones (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {

                // Pedimos el permiso de notificaciones
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_CODE_NOTIF);
                return; // Esperamos a que el usuario responda
            }
        }

        // 2. Si las notificaciones están OK, mostramos el diálogo de Accesibilidad
        mostrarDialogoAccesibilidad();
    }

    private void mostrarDialogoAccesibilidad() {
        new AlertDialog.Builder(this)
                .setTitle("Permiso de accesibilidad")
                .setMessage("Para poder bloquear el táctil, concede por favor los permisos de accesibilidad")
                .setPositiveButton("Ir a ajustes", (dialog, which) -> {
                    Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("Cancelar", (dialog, which) -> finish())
                .setCancelable(false)
                .show();
    }

    // Se ejecuta cuando el usuario acepta o deniega el permiso de notificación
    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == REQ_CODE_NOTIF) {
            // No importa si acepta o no, intentamos seguir con la accesibilidad
            // pero si acepta, la notificación será visible.
            mostrarDialogoAccesibilidad();
        }
    }
}