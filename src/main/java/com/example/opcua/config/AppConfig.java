package com.example.opcua.config;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * 应用总配置
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class AppConfig {

    /** 端点配置列表 */
    @JsonProperty("endpoints")
    private List<EndpointConfig> endpoints;

    /** 配置文件变更检测间隔（秒），默认10秒 */
    @JsonProperty("configReloadInterval")
    private int configReloadInterval = 10;

    /** 连接重试间隔（秒） */
    @JsonProperty("reconnectInterval")
    private int reconnectInterval = 5;

    public AppConfig() {}

    public List<EndpointConfig> getEndpoints() {
        return endpoints;
    }

    public void setEndpoints(List<EndpointConfig> endpoints) {
        this.endpoints = endpoints;
    }

    public int getConfigReloadInterval() {
        return configReloadInterval;
    }

    public void setConfigReloadInterval(int configReloadInterval) {
        this.configReloadInterval = configReloadInterval;
    }

    public int getReconnectInterval() {
        return reconnectInterval;
    }

    public void setReconnectInterval(int reconnectInterval) {
        this.reconnectInterval = reconnectInterval;
    }
}
