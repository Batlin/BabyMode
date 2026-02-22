package com.androidinspain.babymode;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.PendingIntent;
import android.content.Context;
import android.os.Build;
import android.provider.Settings;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.content.Intent;
import android.util.Log;
import android.view.accessibility.AccessibilityManager;

import java.util.List;

public class TouchTileService extends TileService {

    private String TAG = getClass().getName();

    @Override
    public void onStartListening() {
        super.onStartListening();
        actualizarIcono();
    }

    private void actualizarIcono() {
        Tile tile = getQsTile();
        if (tile == null) return;

        // Comprobamos si el bloqueo está activo realmente.
        // Para esto, puedes usar una variable estática en el Servicio
        // o comprobar si el servicio de accesibilidad está corriendo.
        if (TouchBlockerService.isBlockActive) {
            tile.setState(Tile.STATE_ACTIVE); // Azul
        } else {
            tile.setState(Tile.STATE_INACTIVE); // Gris
        }
        tile.updateTile();
    }

    @Override
    public void onClick() {
        super.onClick();

        if (!isAccessibilityEnabled()) {
            Log.d(TAG, "Accesibility is disabled. Start PermissionActivity");
            /*
            Intent intent = new Intent(this, PermissionActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivityAndCollapse(intent);
            */
            // 1. Crear el Intent hacia tu actividad de permisos
            Intent intent = new Intent(this, PermissionActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

            // 2. Envolverlo en un PendingIntent (Obligatorio en API 34+)
            // Usamos FLAG_IMMUTABLE por seguridad y FLAG_UPDATE_CURRENT para refrescar el contenido
            PendingIntent pendingIntent = PendingIntent.getActivity(
                    this,
                    0,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
            );

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) { // API 34+
                startActivityAndCollapse(pendingIntent);
            } else {
                startActivityAndCollapse(intent);
            }

        } else {
            Log.d(TAG, "Accesibility is enabled.");

            Tile tile = getQsTile();
            boolean isActive = (tile.getState() == Tile.STATE_ACTIVE);

            if (!isActive) {
                Log.d(TAG, "Mark tile as active");
                // 1. Cambiamos el estado visual a "Activado"
                tile.setState(Tile.STATE_ACTIVE);
                tile.updateTile();

                // 2. Lanzamos el bloqueo (usando el AccessibilityService que creamos antes)
                // Aquí enviarías un comando a tu TouchBlockerService
                enviarComandoAServicio("BLOQUEAR");

            } else {
                Log.d(TAG, "Mark tile as inactive");
                tile.setState(Tile.STATE_INACTIVE);
                tile.updateTile();
                enviarComandoAServicio("DESBLOQUEAR");
            }
        }
    }

    private boolean isAccessibilityEnabled() {
        AccessibilityManager am = (AccessibilityManager) getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (am == null) return false;

        // Obtenemos la lista de servicios que están actualmente habilitados
        List<AccessibilityServiceInfo> enabledServices = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_GENERIC);

        for (AccessibilityServiceInfo service : enabledServices) {
            // Comparamos el ID del servicio (formato: paquete/clase)
            if (service.getId().contains(getPackageName())) {
                return true;
            }
        }
        return false;
    }

    private void enviarComandoAServicio(String accion) {
        Intent intent = new Intent(this, TouchBlockerService.class);
        intent.putExtra("ACCION", accion);
        startService(intent);
    }
}