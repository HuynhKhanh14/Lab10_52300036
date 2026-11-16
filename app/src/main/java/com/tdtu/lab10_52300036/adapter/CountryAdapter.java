package com.tdtu.lab10_52300036.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.tdtu.lab10_52300036.R;
import com.tdtu.lab10_52300036.model.CountryItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CountryAdapter extends RecyclerView.Adapter<CountryAdapter.CountryViewHolder> {

    public interface OnCountryClickListener {
        void onCountryClick(CountryItem country);
    }

    private final List<CountryItem> allItems = new ArrayList<>();
    private final List<CountryItem> filteredItems = new ArrayList<>();
    private final OnCountryClickListener listener;

    public CountryAdapter(OnCountryClickListener listener) {
        this.listener = listener;
    }

    public void setItems(List<CountryItem> items) {
        allItems.clear();
        allItems.addAll(items);
        filteredItems.clear();
        filteredItems.addAll(items);
        notifyDataSetChanged();
    }

    public void filter(String query) {
        filteredItems.clear();
        if (query == null || query.trim().isEmpty()) {
            filteredItems.addAll(allItems);
        } else {
            String lower = query.trim().toLowerCase(Locale.ROOT);
            for (CountryItem item : allItems) {
                if (item.isAllCountries || item.name.toLowerCase(Locale.ROOT).contains(lower)
                        || (item.alpha2code != null && item.alpha2code.toLowerCase(Locale.ROOT).contains(lower))) {
                    filteredItems.add(item);
                }
            }
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public CountryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_country, parent, false);
        return new CountryViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CountryViewHolder holder, int position) {
        CountryItem item = filteredItems.get(position);
        holder.tvName.setText(item.name);
        if (item.isAllCountries) {
            holder.tvCode.setText("Global Totals");
        } else if (item.alpha2code != null && !item.alpha2code.isEmpty()) {
            holder.tvCode.setText("Country Code: " + item.alpha2code);
        } else {
            holder.tvCode.setText("Country");
        }
        holder.itemView.setOnClickListener(v -> listener.onCountryClick(item));
    }

    @Override
    public int getItemCount() {
        return filteredItems.size();
    }

    static class CountryViewHolder extends RecyclerView.ViewHolder {
        final TextView tvName;
        final TextView tvCode;

        CountryViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvCountryRowName);
            tvCode = itemView.findViewById(R.id.tvCountryRowCode);
        }
    }
}
