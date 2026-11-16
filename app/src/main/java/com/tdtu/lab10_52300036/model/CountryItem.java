package com.tdtu.lab10_52300036.model;

public class CountryItem {
    public String name;
    public String alpha2code;
    public boolean isAllCountries;

    public CountryItem(String name, String alpha2code, boolean isAllCountries) {
        this.name = name;
        this.alpha2code = alpha2code;
        this.isAllCountries = isAllCountries;
    }
}
