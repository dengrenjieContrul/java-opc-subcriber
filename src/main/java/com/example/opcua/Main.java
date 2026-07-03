package com.example.opcua;

import com.example.opcua.client.EndpointManager;
import com.example.opcua.config.ConfigLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * OPC UA 客户端主入口。
 * 支持多端点同时连接，订阅 + 轮询 + 自动三种模式，
 * 配置文件外部化，修改无需重新打包。
 *
 * 用法：
 *   1. 将 application.yml 放在 JAR 同级目录下
 *   2. java -jar opcua-1.0-SNAPSHOT.jar
 *   3. 或指定配置文件路径: java -Dopcua.config.file=/path/to/config.yml -jar opcua-1.0-SNAPSHOT.jar
 */
public class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {
        log.info("========================================");
        log.info("  OPC UA 多端点客户端启动中...");
        log.info("  Java 版本: {}", System.getProperty("java.version"));
        log.info("========================================");

        // 初始化配置加载器
        ConfigLoader configLoader = new ConfigLoader();

        // 初始化端点管理器
        EndpointManager endpointManager = new EndpointManager(configLoader);
        endpointManager.start();

        log.info("客户端启动完成，按 Ctrl+C 退出");

        // 注册 JVM 关闭钩子
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("正在优雅关闭...");
            endpointManager.close();
            configLoader.close();
            log.info("客户端已关闭");
        }, "shutdown-hook"));

        // 主线程保持运行
        try {
            Thread.currentThread().join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
