package com.example.opcua.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * 配置加载器，负责从外部 YAML 文件加载配置并支持热加载。
 * 配置文件路径优先级：
 * 1. 系统属性 opcua.config.file 指定的路径
 * 2. 当前目录下的 application.yml
 * 3. classpath 中的 application.yml（打包在 JAR 中作为默认配置）
 */
public class ConfigLoader implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(ConfigLoader.class);

    private final ObjectMapper mapper = new ObjectMapper(new YAMLFactory());
    private final File configFile;
    private volatile AppConfig config;
    private final List<Consumer<AppConfig>> listeners = new CopyOnWriteArrayList<>();
    private WatchService watchService;
    private Thread watchThread;
    private volatile boolean running = true;

    public ConfigLoader() {
        this.configFile = resolveConfigFile();
        this.config = loadConfig();
        startFileWatcher();
    }

    /**
     * 解析配置文件路径
     */
    private File resolveConfigFile() {
        String sysProp = System.getProperty("opcua.config.file");
        if (sysProp != null && !sysProp.isBlank()) {
            File f = new File(sysProp);
            if (f.exists()) {
                log.info("使用系统属性指定的配置文件: {}", f.getAbsolutePath());
                return f;
            }
            log.warn("系统属性指定的配置文件不存在: {}", sysProp);
        }

        File externalFile = new File("application.yml");
        if (externalFile.exists()) {
            log.info("使用当前目录下的配置文件: {}", externalFile.getAbsolutePath());
            return externalFile;
        }

        log.info("未找到外部配置文件，使用 classpath 默认配置");
        return null;
    }

    /**
     * 加载配置
     */
    private AppConfig loadConfig() {
        try {
            if (configFile != null && configFile.exists()) {
                return mapper.readValue(configFile, AppConfig.class);
            }
            // 从 classpath 加载默认配置
            try (InputStream is = getClass().getClassLoader().getResourceAsStream("application.yml")) {
                if (is != null) {
                    return mapper.readValue(is, AppConfig.class);
                }
            }
            log.warn("classpath 中未找到 application.yml，使用空配置");
            return new AppConfig();
        } catch (IOException e) {
            log.error("加载配置文件失败", e);
            return new AppConfig();
        }
    }

    /**
     * 获取当前配置（线程安全）
     */
    public AppConfig getConfig() {
        return config;
    }

    /**
     * 注册配置变更监听器
     */
    public void addChangeListener(Consumer<AppConfig> listener) {
        listeners.add(listener);
    }

    /**
     * 启动文件监控线程
     */
    private void startFileWatcher() {
        if (configFile == null || !configFile.exists()) {
            return;
        }
        try {
            watchService = FileSystems.getDefault().newWatchService();
            Path dir = configFile.getParentFile().toPath();
            dir.register(watchService, StandardWatchEventKinds.ENTRY_MODIFY, StandardWatchEventKinds.ENTRY_CREATE);

            watchThread = Thread.ofVirtual()
                    .name("config-watcher")
                    .start(this::watchLoop);
            log.info("配置文件监控已启动，监控: {}", configFile.getAbsolutePath());
        } catch (IOException e) {
            log.error("无法启动文件监控", e);
        }
    }

    private void watchLoop() {
        while (running) {
            try {
                WatchKey key = watchService.poll(5, java.util.concurrent.TimeUnit.SECONDS);
                if (key == null) continue;

                for (WatchEvent<?> event : key.pollEvents()) {
                    Path changed = (Path) event.context();
                    if (changed.toString().equals(configFile.getName())) {
                        log.info("检测到配置文件变更，重新加载...");
                        reloadConfig();
                    }
                }
                key.reset();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (ClosedWatchServiceException e) {
                break;
            }
        }
    }

    /**
     * 重新加载配置并通知监听器
     */
    public synchronized void reloadConfig() {
        AppConfig newConfig = loadConfig();
        this.config = newConfig;
        log.info("配置已重新加载，端点数量: {}",
                newConfig.getEndpoints() != null ? newConfig.getEndpoints().size() : 0);
        for (Consumer<AppConfig> listener : listeners) {
            try {
                listener.accept(newConfig);
            } catch (Exception e) {
                log.error("配置变更通知失败", e);
            }
        }
    }

    @Override
    public void close() {
        running = false;
        if (watchThread != null) {
            watchThread.interrupt();
        }
        if (watchService != null) {
            try {
                watchService.close();
            } catch (IOException ignored) {}
        }
    }
}
