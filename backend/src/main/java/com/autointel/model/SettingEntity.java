package com.autointel.model;

import java.util.LinkedHashMap;
import java.util.Map;

import com.autointel.config.JsonMapConverter;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "settings")
public class SettingEntity {

    @Id
    @Column(name = "setting_key", length = 60)
    private String key;

    @Convert(converter = JsonMapConverter.class)
    @Column(name = "setting_value", nullable = false, columnDefinition = "JSON")
    private Map<String, Object> value = new LinkedHashMap<>();

    public String getKey() { return key; }
    public void setKey(String key) { this.key = key; }

    public Map<String, Object> getValue() { return value; }
    public void setValue(Map<String, Object> value) { this.value = value; }
}
