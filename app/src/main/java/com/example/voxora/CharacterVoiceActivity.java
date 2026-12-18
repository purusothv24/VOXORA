package com.example.voxora;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Switch;

import androidx.appcompat.app.AppCompatActivity;

public class CharacterVoiceActivity extends AppCompatActivity {
    private static final String PREFS = "voxora_settings";
    private static final String CHARACTER_KEY = "voice_character";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_character_voice);

        SharedPreferences preferences = getSharedPreferences(PREFS, MODE_PRIVATE);
        String character = preferences.getString(CHARACTER_KEY, "male");
        boolean maleSelected = !"female".equals(character);

        Switch maleSwitch = findViewById(R.id.switchMaleVoice);
        Switch femaleSwitch = findViewById(R.id.switchFemaleVoice);
        maleSwitch.setChecked(maleSelected);
        femaleSwitch.setChecked(!maleSelected);

        maleSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                femaleSwitch.setChecked(false);
                preferences.edit().putString(CHARACTER_KEY, "male").apply();
            } else if (!femaleSwitch.isChecked()) {
                maleSwitch.setChecked(true);
            }
        });
        femaleSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                maleSwitch.setChecked(false);
                preferences.edit().putString(CHARACTER_KEY, "female").apply();
            } else if (!maleSwitch.isChecked()) {
                femaleSwitch.setChecked(true);
            }
        });

        findViewById(R.id.btnMaleVoice).setOnClickListener(this::selectMale);
        findViewById(R.id.btnFemaleVoice).setOnClickListener(this::selectFemale);
    }

    private void selectMale(View view) {
        Switch maleSwitch = findViewById(R.id.switchMaleVoice);
        maleSwitch.setChecked(true);
    }

    private void selectFemale(View view) {
        Switch femaleSwitch = findViewById(R.id.switchFemaleVoice);
        femaleSwitch.setChecked(true);
    }
}