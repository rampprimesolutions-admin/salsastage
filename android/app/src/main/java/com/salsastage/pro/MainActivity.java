package com.salsastage.pro;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.webkit.JavascriptInterface;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import com.getcapacitor.BridgeActivity;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends BridgeActivity {

  private static final int CODIGO_PERMISO_MICROFONO = 1001;
  private ActivityResultLauncher<Intent> lanzadorVoz;

  @Override
  public void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);

    activarPantallaCompleta();
    pedirPermisoMicrofonoSiFalta();
    prepararLanzadorVoz();
    registrarPuenteVoz();
  }

  @Override
  public void onWindowFocusChanged(boolean hasFocus) {
    super.onWindowFocusChanged(hasFocus);
    if (hasFocus) {
      activarPantallaCompleta();
    }
  }

  private void prepararLanzadorVoz() {
    lanzadorVoz = registerForActivityResult(
        new ActivityResultContracts.StartActivityForResult(),
        result -> {
          String texto = "";
          if (result.getResultCode() == RESULT_OK && result.getData() != null) {
            ArrayList<String> matches =
                result.getData().getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (matches != null && !matches.isEmpty()) {
              texto = matches.get(0);
            }
          }
          enviarTextoAWeb(texto);
        }
    );
  }

  private void registrarPuenteVoz() {
    // AQUÍ SE REGISTRA EL PUENTE: dentro de onCreate, usando runOnUiThread
    runOnUiThread(() -> {
      if (getBridge() != null && getBridge().getWebView() != null) {
        getBridge().getWebView().addJavascriptInterface(new PuenteVoz(), "SalsaVoice");
      }
    });
  }

  private void enviarTextoAWeb(String texto) {
    String escapado = texto.replace("\\", "\\\\").replace("'", "\\'");
    String js = "window.onNativeVoiceResult && window.onNativeVoiceResult('" + escapado + "');";
    runOnUiThread(() -> {
      if (getBridge() != null && getBridge().getWebView() != null) {
        getBridge().getWebView().evaluateJavascript(js, null);
      }
    });
  }

  public class PuenteVoz {
    @JavascriptInterface
    public void iniciarEscucha() {
      runOnUiThread(() -> {
        if (ContextCompat.checkSelfPermission(MainActivity.this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
          pedirPermisoMicrofonoSiFalta();
          return;
        }
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toString().startsWith("es") ? "es-ES" : "es-ES");
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Di tu orden (ej: pausa, siguiente, sube tono)");
        try {
          lanzadorVoz.launch(intent);
        } catch (Exception e) {
          enviarTextoAWeb("");
        }
      });
    }
  }

  private void pedirPermisoMicrofonoSiFalta() {
    if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
        != PackageManager.PERMISSION_GRANTED) {
      ActivityCompat.requestPermissions(
          this,
          new String[]{Manifest.permission.RECORD_AUDIO},
          CODIGO_PERMISO_MICROFONO
      );
    }
  }

  private void activarPantallaCompleta() {
    if (getWindow() == null) return;
    WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
    WindowInsetsControllerCompat controller =
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
    if (controller != null) {
      controller.hide(WindowInsetsCompat.Type.systemBars());
      controller.setSystemBarsBehavior(
          WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
    }
  }
}
