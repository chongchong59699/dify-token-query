package com.company.difytokenquery.config;

import com.company.difytokenquery.db.DatasourceConfig;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.ArrayList;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class AppConfig {
    private String defaultDatasourceId;
    private String theme = "light";
    private List<DatasourceConfig> datasources = new ArrayList<DatasourceConfig>();

    public String getDefaultDatasourceId() {
        return defaultDatasourceId;
    }

    public void setDefaultDatasourceId(String defaultDatasourceId) {
        this.defaultDatasourceId = defaultDatasourceId;
    }

    public String getTheme() {
        return theme;
    }

    public void setTheme(String theme) {
        this.theme = theme;
    }

    public List<DatasourceConfig> getDatasources() {
        return datasources;
    }

    public void setDatasources(List<DatasourceConfig> datasources) {
        this.datasources = datasources;
    }
}
