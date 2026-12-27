package com.salsastage.pro;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.webkit.JavascriptInterface;

import android.speech.RecognitionListener;
import android.speech.SpeechRecognizer;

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

  private SpeechRecognizer reconocedorSilencioso;
  private boolean escuchandoSilencio = false;

  @Override
  public void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);

    activarPantallaCompleta();
    pedirPermisoMicrofonoSiFalta();
    registrarPuenteVoz();
  }

  @Override
  public void onWindowFocusChanged(boolean hasFocus) {
    super.onWindowFocusChanged(hasFocus);
    if (hasFocus) {
      activarPantallaCompleta();
    }
  }

  private void registrarPuenteVoz() {
    // AQUÍ SE REGISTRA EL PUENTE: dentro de onCreate, usando runOnUiThread
    prepararReconocedorSilencioso();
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

private void prepararReconocedorSilencioso() {
    runOnUiThread(() -> {
      if (!SpeechRecognizer.isRecognitionAvailable(this)) {
        enviarEstadoVoz(false);
        enviarMensajeErrorVoz("SpeechRecognizer no disponible");
        return;
      }
      if (reconocedorSilencioso != null) {
        reconocedorSilencioso.destroy();
      }
      android.content.ComponentName componenteVoz = buscarServicioReconocimiento();
      if (componenteVoz != null) {
        enviarMensajeErrorVoz("Motor voz: " + componenteVoz.getPackageName());
        reconocedorSilencioso = SpeechRecognizer.createSpeechRecognizer(this, componenteVoz);
      } else {
        enviarMensajeErrorVoz("Motor voz: por defecto");
        reconocedorSilencioso = SpeechRecognizer.createSpeechRecognizer(this);
      }
      reconocedorSilencioso.setRecognitionListener(new RecognitionListener() {
        @Override public void onReadyForSpeech(Bundle params) {
          escuchandoSilencio = true;
          enviarEstadoVoz(true);
          enviarMensajeErrorVoz("5. Listo para hablar...");
        }
        @Override public void onBeginningOfSpeech() {
          escuchandoSilencio = true;
          enviarEstadoVoz(true);
          enviarMensajeErrorVoz("6. Detecté tu voz...");
        }
        @Override public void onEndOfSpeech() {
          enviarMensajeErrorVoz("7. Fin de voz, procesando...");
        }
        @Override public void onError(int error) {
          escuchandoSilencio = false;
          enviarEstadoVoz(false);
          enviarMensajeErrorVoz("Error " + error + ": " + describirErrorVoz(error));
        }
        @Override public void onResults(Bundle results) {
          escuchandoSilencio = false;
          enviarEstadoVoz(false);
          String texto = "";
          if (results != null) {
            ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if (matches != null && !matches.isEmpty()) {
              texto = matches.get(0);
            }
          }
          enviarMensajeErrorVoz("8. Resultado: " + texto);
          enviarTextoAWeb(texto);
        }
        @Override public void onRmsChanged(float rmsdB) {}
        @Override public void onBufferReceived(byte[] buffer) {}
        @Override public void onPartialResults(Bundle partialResults) {
          if (partialResults != null) {
            ArrayList<String> p = partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if (p != null && !p.isEmpty()) {
              enviarMensajeErrorVoz("Parcial: " + p.get(0));
            }
          }
        }
        @Override public void onEvent(int eventType, Bundle params) {}
      });
    });
  }

  private android.content.ComponentName buscarServicioReconocimiento() {
    android.content.pm.PackageManager pm = getPackageManager();
    Intent serviceIntent = new Intent(android.speech.RecognitionService.SERVICE_INTERFACE);
    java.util.List<android.content.pm.ResolveInfo> servicios = pm.queryIntentServices(serviceIntent, 0);
    if (servicios == null || servicios.isEmpty()) {
      return null;
    }
    for (android.content.pm.ResolveInfo info : servicios) {
      if (info.serviceInfo != null && "com.google.android.googlequicksearchbox".equals(info.serviceInfo.packageName)) {
        return new android.content.ComponentName(info.serviceInfo.packageName, info.serviceInfo.name);
      }
    }
    android.content.pm.ResolveInfo primero = servicios.get(0);
    if (primero.serviceInfo != null) {
      return new android.content.ComponentName(primero.serviceInfo.packageName, primero.serviceInfo.name);
    }
    return null;
  }

  private void enviarEstadoVoz(boolean escuchando) {
    String js = "window.onNativeVoiceState && window.onNativeVoiceState(" + escuchando + ");";
    runOnUiThread(() -> {
      if (getBridge() != null && getBridge().getWebView() != null) {
        getBridge().getWebView().evaluateJavascript(js, null);
      }
    });
  }
  
  private void enviarErrorVoz(int codigo) {
    String js = "window.onNativeVoiceError && window.onNativeVoiceError(" + codigo + ");";
    runOnUiThread(() -> {
      if (getBridge() != null && getBridge().getWebView() != null) {
        getBridge().getWebView().evaluateJavascript(js, null);
      }
    });
  }

  private String describirErrorVoz(int codigo) {
    if (codigo == SpeechRecognizer.ERROR_NETWORK || codigo == SpeechRecognizer.ERROR_NETWORK_TIMEOUT) {
      return "Sin internet o red lenta para voz";
    }
    if (codigo == SpeechRecognizer.ERROR_NO_MATCH || codigo == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
      return "No se escucho palabra clara (reintenta)";
    }
    if (codigo == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) {
      return "El microfono de voz estaba ocupado";
    }
    if (codigo == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
      return "Falta permiso de microfono";
    }
    return "Fallo de voz codigo " + codigo;
  }
  
  private void enviarMensajeErrorVoz(String mensaje) {
    String seguro = mensaje.replace("\\", "\\\\").replace("\"", "\\\"");
    String js = "var s=document.getElementById('voice-status');"
              + "if(s){s.textContent=\"" + seguro + "\";}";
    runOnUiThread(() -> {
      if (getBridge() != null && getBridge().getWebView() != null) {
        getBridge().getWebView().evaluateJavascript(js, null);
      }
    });
  }

  public class PuenteVoz {
@JavascriptInterface
    public void iniciarEscucha() {
      enviarMensajeErrorVoz("1. Toqué el botón (llegó a Java)");
      runOnUiThread(() -> {
        if (ContextCompat.checkSelfPermission(MainActivity.this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
          enviarMensajeErrorVoz("2. Falta permiso de micrófono");
          pedirPermisoMicrofonoSiFalta();
          return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(MainActivity.this)) {
          enviarMensajeErrorVoz("2. Este móvil no tiene servicio de voz disponible");
          return;
        }
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag());
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Di tu orden (ej: pausa, siguiente, sube tono)");
        try {
          if (reconocedorSilencioso == null) {
            prepararReconocedorSilencioso();
          }
          if (reconocedorSilencioso != null) {
            if (escuchandoSilencio) {
              reconocedorSilencioso.cancel();
              escuchandoSilencio = false;
              enviarEstadoVoz(false);
              enviarMensajeErrorVoz("3. Escucha cancelada por usuario");
              return;
            }
            escuchandoSilencio = true;
            enviarEstadoVoz(true);
            enviarMensajeErrorVoz("4. Iniciando escucha nativa...");
            reconocedorSilencioso.startListening(intent);
          } else {
            escuchandoSilencio = false;
            enviarEstadoVoz(false);
            enviarMensajeErrorVoz("3. reconocedorSilencioso es NULL");
          }
        } catch (Exception e) {
          escuchandoSilencio = false;
          enviarEstadoVoz(false);
          enviarMensajeErrorVoz("Error Java: " + e.getMessage());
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
