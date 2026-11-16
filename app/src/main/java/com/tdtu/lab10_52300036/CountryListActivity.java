package com.tdtu.lab10_52300036;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.tdtu.lab10_52300036.adapter.CountryAdapter;
import com.tdtu.lab10_52300036.api.CovidApiClient;
import com.tdtu.lab10_52300036.model.CountryItem;

import java.util.List;

public class CountryListActivity extends AppCompatActivity {

    public static final String EXTRA_COUNTRY_NAME = "extra_country_name";
    public static final String EXTRA_IS_ALL = "extra_is_all";

    private ProgressBar progressBarCountries;
    private CountryAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_country_list);

        MaterialToolbar toolbar = findViewById(R.id.toolbarCountryList);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        progressBarCountries = findViewById(R.id.progressBarCountries);
        RecyclerView rvCountries = findViewById(R.id.rvCountries);
        SearchView searchView = findViewById(R.id.searchViewCountry);

        rvCountries.setLayoutManager(new LinearLayoutManager(this));
        adapter = new CountryAdapter(country -> {
            Intent data = new Intent();
            data.putExtra(EXTRA_IS_ALL, country.isAllCountries);
            data.putExtra(EXTRA_COUNTRY_NAME, country.name);
            setResult(RESULT_OK, data);
            finish();
        });
        rvCountries.setAdapter(adapter);

        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                adapter.filter(query);
                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                adapter.filter(newText);
                return true;
            }
        });

        loadCountries();
    }

    private void loadCountries() {
        progressBarCountries.setVisibility(View.VISIBLE);
        CovidApiClient apiClient = new CovidApiClient(this);
        apiClient.fetchCountries(new CovidApiClient.CountriesCallback() {
            @Override
            public void onSuccess(List<CountryItem> countries) {
                progressBarCountries.setVisibility(View.GONE);
                adapter.setItems(countries);
            }

            @Override
            public void onError(String message) {
                progressBarCountries.setVisibility(View.GONE);
                Toast.makeText(CountryListActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }
}
