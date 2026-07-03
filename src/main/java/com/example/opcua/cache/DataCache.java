package com.example.opcua.cache;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * 全局数据缓存单例。
 * 按 "端点名:节点名" 作为 key 存储每个节点的位解析状态。
 * 线程安全。
 */
public class DataCache {

    private static final Logger log = LoggerFactory.getLogger(DataCache.class);

    private static final DataCache INSTANCE = new DataCache();

    /**
     * key = "端点名称@节点名称", value = NodeBitState
     */
    private final ConcurrentMap<String, NodeBitState> states = new ConcurrentHashMap<>();

    private DataCache() {}

    public static DataCache getInstance() {
        return INSTANCE;
    }

    /**
     * 根据端点名和节点名构建缓存 key
     */
    public static String cacheKey(String endpointName, String nodeName) {
        return endpointName + "@" + nodeName;
    }

    /**
     * 存储或更新节点的位解析状态
     */
    public void putState(String endpointName, String nodeName, NodeBitState state) {
        states.put(cacheKey(endpointName, nodeName), state);
    }

    /**
     * 获取节点的位解析状态
     */
    public NodeBitState getState(String endpointName, String nodeName) {
        return states.get(cacheKey(endpointName, nodeName));
    }

    /**
     * 获取所有缓存状态（只读快照）
     */
    public Map<String, NodeBitState> getAllStates() {
        return Map.copyOf(states);
    }

    /**
     * 移除指定节点的缓存
     */
    public void removeState(String endpointName, String nodeName) {
        states.remove(cacheKey(endpointName, nodeName));
    }

    /**
     * 清空所有缓存
     */
    public void clear() {
        states.clear();
        log.info("数据缓存已清空");
    }
}
