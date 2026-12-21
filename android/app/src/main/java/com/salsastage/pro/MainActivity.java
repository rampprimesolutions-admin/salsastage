package com.salsastage.pro;

import android.os.Bundle;
import androidx.activity.EdgeToEdge;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
    }
}
private void activarPantallaCompleta() {
  if (getWindow() == null) return;
  androidx.core.view.WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
  androidx.core.view.WindowInsetsControllerCompat controller =
      androidx.core.view.WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
  if (controller != null) {
    controller.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars());
    controller.setSystemBarsBehavior(
        androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
  }
}
