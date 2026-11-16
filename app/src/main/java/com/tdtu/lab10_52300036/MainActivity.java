package com.tdtu.lab10_52300036;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        findViewById(R.id.btnOpenBai01).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, MapsActivity.class)));

        findViewById(R.id.cardBai01).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, MapsActivity.class)));

        findViewById(R.id.btnOpenBai02).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, Covid19Activity.class)));

        findViewById(R.id.cardBai02).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, Covid19Activity.class)));
    }
}
