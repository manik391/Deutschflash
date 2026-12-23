package com.manik.deutschflash;

import android.graphics.Color;
import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(NativeBridge.class);
        super.onCreate(savedInstanceState);
        // splash blue behind the WebView, so no black gap is visible while loading
        getWindow().getDecorView().setBackgroundColor(Color.parseColor("#3a3af4"));
        if (getBridge() != null) getBridge().getWebView().setBackgroundColor(Color.parseColor("#3a3af4"));
    }
}
