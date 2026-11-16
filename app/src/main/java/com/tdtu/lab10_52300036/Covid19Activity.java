package com.tdtu.lab10_52300036;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.tdtu.lab10_52300036.api.CovidApiClient;
import com.tdtu.lab10_52300036.model.CovidStats;

public class Covid19Activity extends AppCompatActivity {

    private TextView tvCountryTitle;
    private TextView tvConfirmedCount;
    private TextView tvRecoveredCount;
    private TextView tvCriticalCount;
    private TextView tvDeathsCount;
    private TextView tvLastUpdate;
    private ProgressBar progressBarCovid;

    private CovidApiClient apiClient;
    private String selectedCountry = null; // null = All Countries

    private final ActivityResultLauncher<Intent> countryPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    boolean isAll = result.getData().getBooleanExtra(CountryListActivity.EXTRA_IS_ALL, false);
                    String countryName = result.getData().getStringExtra(CountryListActivity.EXTRA_COUNTRY_NAME);
                    if (isAll || countryName == null || countryName.trim().isEmpty()) {
                        selectedCountry = null;
                        loadGlobalTotals();
                    } else {
                        selectedCountry = countryName;
                        loadCountryStats(countryName);
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_covid19);

        MaterialToolbar toolbar = findViewById(R.id.toolbarCovid);
        setSupportActionBar(toolbar);

        tvCountryTitle = findViewById(R.id.tvCountryTitle);
        tvConfirmedCount = findViewById(R.id.tvConfirmedCount);
        tvRecoveredCount = findViewById(R.id.tvRecoveredCount);
        tvCriticalCount = findViewById(R.id.tvCriticalCount);
        tvDeathsCount = findViewById(R.id.tvDeathsCount);
        tvLastUpdate = findViewById(R.id.tvLastUpdate);
        progressBarCovid = findViewById(R.id.progressBarCovid);

        apiClient = new CovidApiClient(this);

        // Mặc định hiển thị thống kê toàn thế giới (All Countries)
        loadGlobalTotals();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_covid19, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_select_country) {
            Intent intent = new Intent(this, CountryListActivity.class);
            countryPickerLauncher.launch(intent);
            return true;
        } else if (id == R.id.action_refresh) {
            if (selectedCountry == null) {
                loadGlobalTotals();
            } else {
                loadCountryStats(selectedCountry);
            }
            return true;
        } else if (id == R.id.action_api_key) {
            showApiKeyDialog();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void loadGlobalTotals() {
        setLoading(true);
        tvCountryTitle.setText(R.string.all_countries);
        apiClient.fetchGlobalTotals(new CovidApiClient.StatsCallback() {
            @Override
            public void onSuccess(CovidStats stats) {
                setLoading(false);
                bindStats(stats);
            }

            @Override
            public void onError(String message) {
                setLoading(false);
                Toast.makeText(Covid19Activity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void loadCountryStats(String countryName) {
        setLoading(true);
        tvCountryTitle.setText(countryName);
        apiClient.fetchCountryStats(countryName, new CovidApiClient.StatsCallback() {
            @Override
            public void onSuccess(CovidStats stats) {
                setLoading(false);
                bindStats(stats);
            }

            @Override
            public void onError(String message) {
                setLoading(false);
                Toast.makeText(Covid19Activity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void bindStats(CovidStats stats) {
        tvCountryTitle.setText(stats.countryName);
        tvConfirmedCount.setText(String.valueOf(stats.confirmed));
        tvRecoveredCount.setText(String.valueOf(stats.recovered));
        tvCriticalCount.setText(String.valueOf(stats.critical));
        tvDeathsCount.setText(String.valueOf(stats.deaths));
        tvLastUpdate.setText(stats.lastUpdate);
    }

    private void setLoading(boolean loading) {
        progressBarCovid.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void showApiKeyDialog() {
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setHint("Nhập X-RapidAPI-Key (để trống nếu dùng API dự phòng)");
        input.setText(apiClient.getRapidApiKey());
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad, pad, pad);

        new AlertDialog.Builder(this)
                .setTitle("Cấu hình RapidAPI Key")
                .setMessage("RapidAPI host: covid-19-data.p.rapidapi.com")
                .setView(input)
                .setPositiveButton("Lưu & Tải lại", (dialog, which) -> {
                    apiClient.saveRapidApiKey(input.getText().toString());
                    if (selectedCountry == null) {
                        loadGlobalTotals();
                    } else {
                        loadCountryStats(selectedCountry);
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }
}
