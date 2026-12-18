package com.example.voxora;

import android.animation.ValueAnimator;
import android.os.Bundle;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class WelcomeActivity extends AppCompatActivity {

    private static final long WELCOME_DURATION_MS = 100L;
    private static final String[] LOADING_DOTS = {".", "..", "...", ".", "..", "..."};
    private static final long DOT_INTERVAL_MS = 300L;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private VoxoraLoadingLineView loadingLine;
    private TextView loadingText;
    private int loadingDotIndex;
    private final Runnable animateLoadingDots = new Runnable() {
        @Override
        public void run() {
            if (isFinishing() || isDestroyed() || loadingText == null) {
                return;
            }
            loadingDotIndex = (loadingDotIndex + 1) % LOADING_DOTS.length;
            loadingText.setText("Loading" + LOADING_DOTS[loadingDotIndex]);
            handler.postDelayed(this, DOT_INTERVAL_MS);
        }
    };
    private final Runnable openMain = () -> {
        if (!isFinishing() && !isDestroyed()) {
            handler.removeCallbacks(animateLoadingDots);
            startActivity(new Intent(this, MainActivity.class));
            finish();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!isTaskRoot()) {
            finish();
            return;
        }
        setContentView(R.layout.activity_welcome);

        loadingLine = findViewById(R.id.splashLoadingLine);
        loadingText = findViewById(R.id.splashLoadingText);
        loadingLine.start();
        loadingDotIndex = 0;
        loadingText.setText("Loading" + LOADING_DOTS[loadingDotIndex]);
        handler.postDelayed(animateLoadingDots, DOT_INTERVAL_MS);
        handler.postDelayed(openMain, WELCOME_DURATION_MS);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(openMain);
        handler.removeCallbacks(animateLoadingDots);
        if (loadingLine != null) {
            loadingLine.cancel();
        }
        super.onDestroy();
    }
}
