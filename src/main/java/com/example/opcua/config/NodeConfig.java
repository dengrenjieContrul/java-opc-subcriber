package com.example.opcua.config;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 单个 OPC UA 节点配置
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class NodeConfig {

    /** 节点ID，如 ns=2;s=Temperature */
    @JsonProperty("nodeId")
    private String nodeId;

    /** 节点别名/描述名称（用于日志输出） */
    @JsonProperty("name")
    private String name;

    /** 命名空间索引 */
    @JsonProperty("namespaceIndex")
    private int namespaceIndex;

    /** 标识符 */
    @JsonProperty("identifier")
    private String identifier;

    public NodeConfig() {}

    public NodeConfig(String nodeId, String name, int namespaceIndex, String identifier) {
        this.nodeId = nodeId;
        this.name = name;
        this.namespaceIndex = namespaceIndex;
        this.identifier = identifier;
    }

    public String getNodeId() {
        return nodeId;
    }

    public void setNodeId(String nodeId) {
        this.nodeId = nodeId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getNamespaceIndex() {
        return namespaceIndex;
    }

    public void setNamespaceIndex(int namespaceIndex) {
        this.namespaceIndex = namespaceIndex;
    }

    public String getIdentifier() {
        return identifier;
    }

    public void setIdentifier(String identifier) {
        this.identifier = identifier;
    }

    @Override
    public String toString() {
        return "NodeConfig{nodeId='" + nodeId + "', name='" + name + "'}";
    }
}
