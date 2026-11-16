package com.tdtu.lab10_52300036.model;

public class CovidStats {
    public String countryName;
    public long confirmed;
    public long recovered;
    public long critical;
    public long deaths;
    public String lastUpdate;
    public String source;

    public CovidStats(String countryName, long confirmed, long recovered, long critical, long deaths, String lastUpdate, String source) {
        this.countryName = countryName;
        this.confirmed = confirmed;
        this.recovered = recovered;
        this.critical = critical;
        this.deaths = deaths;
        this.lastUpdate = lastUpdate;
        this.source = source;
    }
}
