package com.autointel.model;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import com.autointel.config.JsonMapConverter;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "dataset_meta")
public class DatasetMetaEntity {

    @Id
    @Column(name = "dataset_key", length = 60)
    private String datasetKey;

    @Column(length = 255)
    private String filename;

    @Column(name = "modified_at", length = 64)
    private String modifiedAt;

    @Column(name = "loaded_at")
    private Instant loadedAt;

    @Convert(converter = JsonMapConverter.class)
    @Column(name = "report_json", columnDefinition = "JSON")
    private Map<String, Object> report = new LinkedHashMap<>();

    public String getDatasetKey() { return datasetKey; }
    public void setDatasetKey(String datasetKey) { this.datasetKey = datasetKey; }

    public String getFilename() { return filename; }
    public void setFilename(String filename) { this.filename = filename; }

    public String getModifiedAt() { return modifiedAt; }
    public void setModifiedAt(String modifiedAt) { this.modifiedAt = modifiedAt; }

    public Instant getLoadedAt() { return loadedAt; }
    public void setLoadedAt(Instant loadedAt) { this.loadedAt = loadedAt; }

    public Map<String, Object> getReport() { return report; }
    public void setReport(Map<String, Object> report) { this.report = report; }
}
