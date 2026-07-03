package com.example.opcua.client;

import com.example.opcua.config.AppConfig;
import com.example.opcua.config.ConfigLoader;
import com.example.opcua.config.EndpointConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 多端点管理器，负责管理所有端点客户端，并支持配置热更新。
 * 当配置文件变更时，自动对比新旧配置，增/删/改端点连接。
 */
public class EndpointManager implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(EndpointManager.class);

    private final ConfigLoader configLoader;
    private final Map<String, EndpointClientHandler> handlers = new ConcurrentHashMap<>();

    public EndpointManager(ConfigLoader configLoader) {
        this.configLoader = configLoader;
    }

    /**
     * 启动所有端点
     */
    public void start() {
        AppConfig config = configLoader.getConfig();
        applyEndpoints(config);

        // 注册配置变更监听，实现热更新
        configLoader.addChangeListener(this::onConfigChanged);
    }

    /**
     * 应用端点配置（对比旧配置，只处理变更）
     */
    private synchronized void applyEndpoints(AppConfig config) {
        List<EndpointConfig> endpoints = config.getEndpoints();
        if (endpoints == null || endpoints.isEmpty()) {
            log.warn("配置中没有端点定义");
            return;
        }

        Map<String, EndpointConfig> newEndpointMap = new ConcurrentHashMap<>();
        for (EndpointConfig ep : endpoints) {
            if (ep.getName() == null || ep.getName().isBlank()) {
                log.warn("跳过未命名的端点配置");
                continue;
            }
            newEndpointMap.put(ep.getName(), ep);
        }

        // 1. 关闭已移除的端点
        for (String name : handlers.keySet()) {
            if (!newEndpointMap.containsKey(name)) {
                log.info("端点 '{}' 已从配置中移除，正在关闭...", name);
                EndpointClientHandler removed = handlers.remove(name);
                if (removed != null) {
                    removed.close();
                }
            }
        }

        // 2. 启动新增端点 或 重启变更的端点
        for (var entry : newEndpointMap.entrySet()) {
            String name = entry.getKey();
            EndpointConfig newEp = entry.getValue();
            EndpointClientHandler existing = handlers.get(name);

            if (existing == null) {
                // 新端点
                EndpointClientHandler handler = new EndpointClientHandler(
                        newEp, config.getReconnectInterval());
                handlers.put(name, handler);
                handler.start();
                log.info("新增端点 '{}' 已启动 (模式: {})", name, newEp.getMode());
            } else if (configChanged(newEp, existing)) {
                // 端点配置已变更，重启
                log.info("端点 '{}' 配置已变更，正在重启...", name);
                existing.close();
                EndpointClientHandler handler = new EndpointClientHandler(
                        newEp, config.getReconnectInterval());
                handlers.put(name, handler);
                handler.start();
            }
        }
    }

    /**
     * 判断端点配置是否变更
     */
    private boolean configChanged(EndpointConfig newEp, EndpointClientHandler existing) {
        // 简化处理：热更新时总是重启端点以确保配置生效
        // 实际可对比更多字段
        return true;
    }

    /**
     * 配置变更回调
     */
    private void onConfigChanged(AppConfig newConfig) {
        log.info("收到配置变更通知，重新应用端点配置...");
        applyEndpoints(newConfig);
    }

    /**
     * 关闭所有端点
     */
    @Override
    public void close() {
        log.info("正在关闭所有端点...");
        for (var entry : handlers.entrySet()) {
            entry.getValue().close();
        }
        handlers.clear();
        log.info("所有端点已关闭");
    }
}
