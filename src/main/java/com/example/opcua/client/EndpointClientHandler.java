package com.example.opcua.client;

import com.example.opcua.cache.BitDefinition;
import com.example.opcua.cache.BitParser;
import com.example.opcua.cache.DataCache;
import com.example.opcua.cache.NodeBitState;
import com.example.opcua.config.EndpointConfig;
import com.example.opcua.config.NodeConfig;
import org.eclipse.milo.opcua.sdk.client.OpcUaClient;
import org.eclipse.milo.opcua.sdk.client.identity.AnonymousProvider;
import org.eclipse.milo.opcua.sdk.client.subscriptions.OpcUaMonitoredItem;
import org.eclipse.milo.opcua.sdk.client.subscriptions.OpcUaSubscription;
import org.eclipse.milo.opcua.stack.core.UaException;
import org.eclipse.milo.opcua.stack.core.security.SecurityPolicy;
import org.eclipse.milo.opcua.stack.core.types.builtin.DataValue;
import org.eclipse.milo.opcua.stack.core.types.builtin.LocalizedText;
import org.eclipse.milo.opcua.stack.core.types.builtin.NodeId;
import org.eclipse.milo.opcua.stack.core.types.builtin.StatusCode;
import org.eclipse.milo.opcua.stack.core.types.enumerated.TimestampsToReturn;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 单个 OPC UA 端点的客户端处理器（Milo 1.0.5 API）。
 * 支持 subscription（订阅）、polling（轮询）、auto（自动回退）三种模式。
 */
public class EndpointClientHandler implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(EndpointClientHandler.class);

    /** 端点前缀，用于日志区分 */
    private final String prefix;
    private final EndpointConfig config;
    private final int reconnectInterval;

    private volatile OpcUaClient client;
    private volatile OpcUaSubscription subscription;
    private ScheduledExecutorService pollingExecutor;

    /** 实际生效的模式（auto 模式下可能为 subscription 或 polling） */
    private volatile String effectiveMode;

    private final AtomicBoolean running = new AtomicBoolean(false);
    private volatile boolean subscriptionFailed = false;

    public EndpointClientHandler(EndpointConfig config, int reconnectInterval) {
        this.config = config;
        this.reconnectInterval = reconnectInterval;
        this.prefix = "[" + config.getName() + "] ";
    }

    // ==================== 启动与连接 ====================

    public void start() {
        running.set(true);
        effectiveMode = resolveMode();
        log.info("{}启动端点客户端, 地址: {}, 模式: {} (原始: {})",
                prefix, config.getUrl(), effectiveMode, config.getMode());
        startConnectionLoop();
    }

    /**
     * 解析实际工作模式。
     * auto 模式默认优先尝试订阅。
     */
    private String resolveMode() {
        String mode = config.getMode();
        if (mode == null) mode = "subscription";
        mode = mode.toLowerCase().trim();

        return switch (mode) {
            case "subscription" -> "subscription";
            case "polling" -> "polling";
            case "auto" -> subscriptionFailed ? "polling" : "subscription";
            default -> {
                log.warn("{}未知模式 '{}'，使用默认订阅模式", prefix, mode);
                yield "subscription";
            }
        };
    }

    // ==================== 连接循环 ====================

    private void startConnectionLoop() {
        Thread.ofVirtual().name("conn-" + config.getName()).start(() -> {
            while (running.get()) {
                try {
                    doConnect();
                    // 连接成功后保持
                    keepAlive();
                } catch (Exception e) {
                    log.error("{}连接异常: {}", prefix, e.getMessage());
                    subscriptionFailed = true;

                    if ("auto".equalsIgnoreCase(config.getMode()) && subscriptionFailed) {
                        log.info("{}自动模式：订阅失败，回退到轮询", prefix);
                        effectiveMode = "polling";
                    }
                }

                if (running.get()) {
                    log.info("{}将在 {} 秒后重连", prefix, reconnectInterval);
                    try {
                        Thread.sleep(reconnectInterval * 1000L);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        });
    }

    private void doConnect() throws Exception {
        log.info("{}正在连接 OPC UA 服务器: {}", prefix, config.getUrl());

        // Milo 1.0.5 客户端创建
        client = OpcUaClient.create(
                config.getUrl(),
                endpoints -> endpoints.stream()
                        .filter(e -> e.getSecurityPolicyUri().equals(SecurityPolicy.None.getUri()))
                        .findFirst(),
                transportConfig -> {},
                clientConfig -> clientConfig
                        .setApplicationName(LocalizedText.english("opc-ua-client"))
                        .setApplicationUri("urn:example:opcua:client")
                        .setIdentityProvider(new AnonymousProvider())
        );

        client.connect();
        log.info("{}连接成功", prefix);

        if ("subscription".equals(effectiveMode)) {
            setupSubscription();
        } else {
            startPollingLoop();
        }
    }

    // ==================== 订阅模式（Milo 1.0.5 新 API） ====================

    private void setupSubscription() throws Exception {
        List<NodeConfig> nodes = config.getNodes();
        if (nodes == null || nodes.isEmpty()) {
            log.warn("{}没有配置任何节点", prefix);
            return;
        }

        // 1. 创建订阅对象
        subscription = new OpcUaSubscription(client, config.getPublishingInterval());

        // 2. 为每个节点创建监控项
        List<OpcUaMonitoredItem> items = new ArrayList<>();
        for (NodeConfig node : nodes) {
            NodeId nodeId = parseNodeId(node);

            // 创建数据监控项
            OpcUaMonitoredItem item = OpcUaMonitoredItem.newDataItem(nodeId);
            item.setSamplingInterval(config.getSamplingInterval());
            item.setQueueSize(org.eclipse.milo.opcua.stack.core.types.builtin.unsigned.UInteger.valueOf(config.getQueueSize()));

            // 设置数据变更回调
            item.setDataValueListener((monitoredItem, dataValue) ->
                    onSubscriptionValue(monitoredItem, dataValue, node.getName()));

            items.add(item);

            log.info("{}注册订阅节点: {} ({})", prefix, node.getName(), node.getNodeId());
        }

        // 3. 将监控项添加到订阅
        subscription.addMonitoredItems(items);

        // 4. 将订阅注册到客户端
        client.addSubscription(subscription);

        // 5. 在服务器上创建订阅
        subscription.create();

        // 6. 在服务器上创建监控项
        subscription.createMonitoredItems();

        log.info("{}订阅已创建，共 {} 个监控项", prefix, items.size());
    }

    /**
     * 订阅数据回调 —— 解析位并更新缓存
     */
    private void onSubscriptionValue(OpcUaMonitoredItem item, DataValue value, String nodeName) {
        StatusCode status = value.getStatusCode();

        if (status != null && status.isGood()) {
            Object rawVal = value.getValue().getValue();
            String type = rawVal != null ? rawVal.getClass().getSimpleName() : "?";

            // 尝试解析为整型值进行位解析
            int intVal = toInt(rawVal);

            log.info("{}[订阅] 节点: {} | 值: {} | 类型: {} | 时间: {}",
                    prefix, nodeName, rawVal, type, value.getSourceTime());

            // 位解析 + 更新缓存
            updateCache(nodeName, intVal);
        } else {
            log.warn("{}[订阅] 节点: {} | 状态异常: {}",
                    prefix, nodeName, status);
        }
    }

    // ==================== 轮询模式 ====================

    private void startPollingLoop() {
        pollingExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "poll-loop-" + config.getName());
            t.setDaemon(true);
            return t;
        });

        pollingExecutor.scheduleWithFixedDelay(
                this::doPoll,
                0,
                config.getPollingInterval(),
                TimeUnit.MILLISECONDS
        );

        log.info("{}轮询已启动, 间隔: {}ms", prefix, config.getPollingInterval());
    }

    private void doPoll() {
        if (client == null || !running.get()) return;

        List<NodeConfig> nodes = config.getNodes();
        if (nodes == null || nodes.isEmpty()) return;

        for (NodeConfig node : nodes) {
            try {
                NodeId nodeId = parseNodeId(node);

                // Milo 1.0.5: readValue 是同步方法，可能抛 UaException
                DataValue value = client.readValue(
                        0.0,
                        TimestampsToReturn.Both,
                        nodeId
                );

                StatusCode status = value.getStatusCode();
                if (status != null && status.isGood()) {
                    Object rawVal = value.getValue().getValue();
                    int intVal = toInt(rawVal);

                    log.info("{}[轮询] 节点: {} | 值: {} | 时间: {}",
                            prefix, node.getName(), rawVal, value.getSourceTime());

                    // 位解析 + 更新缓存
                    updateCache(node.getName(), intVal);
                } else {
                    log.warn("{}[轮询] 节点: {} | 状态异常: {}",
                            prefix, node.getName(), status);
                }
            } catch (UaException e) {
                log.error("{}[轮询] 节点: {} | 读取失败 (UA): {}",
                        prefix, node.getName(), e.getMessage());
            } catch (Exception e) {
                log.error("{}[轮询] 节点: {} | 读取失败: {}",
                        prefix, node.getName(), e.getMessage());
            }
        }
    }

    // ==================== 保持连接 ====================

    private void keepAlive() {
        while (running.get() && client != null) {
            try {
                Thread.sleep(5000);
                // Milo 1.0.5 session 会自行管理心跳，这里仅用于检测中断
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    // ==================== 工具方法 ====================

    /**
     * 解析 NodeId。支持 ns=2;s=Temperature 格式。
     */
    private NodeId parseNodeId(NodeConfig node) {
        try {
            return NodeId.parse(node.getNodeId());
        } catch (Exception e) {
            log.warn("{}节点ID解析失败 '{}', 使用 ns={};s={} 构建",
                    prefix, node.getNodeId(), node.getNamespaceIndex(), node.getIdentifier());
            return new NodeId(node.getNamespaceIndex(), node.getIdentifier());
        }
    }

    /**
     * 将 OPC UA 返回的原始值转为 int（用于位解析）。
     */
    private int toInt(Object rawVal) {
        if (rawVal == null) return 0;
        return switch (rawVal) {
            case Number n -> n.intValue();
            case String s -> {
                try {
                    yield Integer.parseInt(s);
                } catch (NumberFormatException e) {
                    yield 0;
                }
            }
            case Boolean b -> b ? 1 : 0;
            default -> 0;
        };
    }

    /**
     * 根据节点标识符推断位方向，解析位并更新缓存。
     */
    private void updateCache(String nodeName, int rawValue) {
        try {
            // 从节点配置中获取 identifier，用于判断 TO/FROM 方向
            NodeConfig nodeConfig = config.getNodes().stream()
                    .filter(n -> n.getName().equals(nodeName))
                    .findFirst()
                    .orElse(null);

            String identifier = nodeConfig != null ? nodeConfig.getIdentifier() : nodeName;
            BitDefinition[] bitDefs = BitParser.resolveDirection(identifier);

            // 位解析并存入缓存
            NodeBitState state = BitParser.parse(rawValue, bitDefs);
            DataCache.getInstance().putState(config.getName(), nodeName, state);

            // 打印位解析日志
            BitParser.logParsedBits(prefix, nodeName, rawValue, bitDefs);
        } catch (Exception e) {
            log.error("{}位解析失败: {}", prefix, e.getMessage());
        }
    }

    public String getEndpointName() {
        return config.getName();
    }

    public String getEffectiveMode() {
        return effectiveMode;
    }

    // ==================== 关闭 ====================

    @Override
    public void close() {
        running.set(false);

        if (pollingExecutor != null) {
            pollingExecutor.shutdownNow();
        }

        if (subscription != null) {
            try {
                subscription.delete();
            } catch (Exception e) {
                log.debug("{}关闭订阅失败", prefix, e);
            }
        }

        if (client != null) {
            try {
                client.disconnect();
            } catch (Exception e) {
                log.debug("{}断开连接失败", prefix, e);
            }
        }

        log.info("{}客户端已关闭", prefix);
    }
}
