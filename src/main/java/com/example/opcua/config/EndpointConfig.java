package com.example.opcua.config;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * 单个 OPC UA 端点配置
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class EndpointConfig {

    /** 端点名称（用于日志区分） */
    @JsonProperty("name")
    private String name;

    /** OPC UA 端点地址，如 opc.tcp://localhost:4840 */
    @JsonProperty("url")
    private String url;

    /** 工作模式：subscription / polling / auto */
    @JsonProperty("mode")
    private String mode = "subscription";

    /** 轮询间隔（毫秒），仅在 polling/auto 回退模式下生效 */
    @JsonProperty("pollingInterval")
    private long pollingInterval = 1000;

    /** 该端点下的节点列表 */
    @JsonProperty("nodes")
    private List<NodeConfig> nodes;

    /** 订阅采样间隔（毫秒），仅在 subscription 模式下生效 */
    @JsonProperty("samplingInterval")
    private double samplingInterval = 1000.0;

    /** 发布间隔（毫秒），仅在 subscription 模式下生效 */
    @JsonProperty("publishingInterval")
    private double publishingInterval = 1000.0;

    /** 队列大小 */
    @JsonProperty("queueSize")
    private int queueSize = 10;

    public EndpointConfig() {}

    // --- Getters & Setters ---

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = mode;
    }

    public long getPollingInterval() {
        return pollingInterval;
    }

    public void setPollingInterval(long pollingInterval) {
        this.pollingInterval = pollingInterval;
    }

    public List<NodeConfig> getNodes() {
        return nodes;
    }

    public void setNodes(List<NodeConfig> nodes) {
        this.nodes = nodes;
    }

    public double getSamplingInterval() {
        return samplingInterval;
    }

    public void setSamplingInterval(double samplingInterval) {
        this.samplingInterval = samplingInterval;
    }

    public double getPublishingInterval() {
        return publishingInterval;
    }

    public void setPublishingInterval(double publishingInterval) {
        this.publishingInterval = publishingInterval;
    }

    public int getQueueSize() {
        return queueSize;
    }

    public void setQueueSize(int queueSize) {
        this.queueSize = queueSize;
    }

    @Override
    public String toString() {
        return "EndpointConfig{name='" + name + "', url='" + url + "', mode='" + mode + "'}";
    }
}
