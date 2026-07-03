package com.example.opcua.cache;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 位解析工具类。
 * 根据 Python 脚本中的 TO_BITS / FROM_BITS 定义，
 * 将 UInt16 数值按位拆解为各个状态变量。
 */
public class BitParser {

    private static final Logger log = LoggerFactory.getLogger(BitParser.class);

    // ============ 位定义：PLC → AGV（TO 方向）16 位 ============
    public static final BitDefinition[] TO_BITS = {
            new BitDefinition(0, "PLC 心跳信号"),
            new BitDefinition(1, "使能安全条件"),
            new BitDefinition(2, "机台状态"),
            new BitDefinition(3, "工作完成"),
            new BitDefinition(4, "光栅是否屏蔽"),
            new BitDefinition(5, "AGV 有无对射"),
            new BitDefinition(6, "包体类型 1"),
            new BitDefinition(7, "包体类型 2"),
            new BitDefinition(8, "包体状态 1"),
            new BitDefinition(9, "包体状态 2"),
            new BitDefinition(10, "包体有无检测"),
            new BitDefinition(11, "载具有无检测"),
            new BitDefinition(12, "升降机下降位检测"),
            new BitDefinition(13, "升降机上升位检测"),
            new BitDefinition(14, "备用 1"),
            new BitDefinition(15, "备用 2")
    };

    // ============ 位定义：AGV → PLC（FROM 方向）10 位有效 ============
    public static final BitDefinition[] FROM_BITS = {
            new BitDefinition(0, "AGV 心跳信号"),
            new BitDefinition(1, "AGV 安全信号"),
            new BitDefinition(2, "AGV 进入中"),
            new BitDefinition(3, "AGV 取料中"),
            new BitDefinition(4, "AGV 放料中"),
            new BitDefinition(5, "AGV 出料中"),
            new BitDefinition(6, "AGV 返回包体类型 1"),
            new BitDefinition(7, "AGV 返回包体类型 2"),
            new BitDefinition(8, "AGV 返回包体状态 1"),
            new BitDefinition(9, "AGV 返回包体状态 2")
    };

    /**
     * 根据节点标识符自动判断方向。
     * 包含 "To" 或 "to" → TO 方向，否则默认 FROM。
     */
    public static BitDefinition[] resolveDirection(String identifier) {
        if (identifier.contains("To") || identifier.contains("to") || identifier.contains("TO")) {
            return TO_BITS;
        }
        return FROM_BITS;
    }

    /**
     * 将 UInt16 值解析为位状态 Map。
     * Key 为位名称，Value 为位状态。
     */
    public static Map<String, Boolean> parseToMap(int value, BitDefinition[] bitDefs) {
        Map<String, Boolean> result = new LinkedHashMap<>();
        for (BitDefinition def : bitDefs) {
            boolean state = (value & (1 << def.getBit())) != 0;
            result.put(def.getName(), state);
        }
        return result;
    }

    /**
     * 解析 UInt16 值并创建 NodeBitState。
     */
    public static NodeBitState parse(int value, BitDefinition[] bitDefs) {
        NodeBitState state = new NodeBitState();
        state.update(value, bitDefs);
        return state;
    }

    /**
     * 解析值并打印日志（带端点前缀和节点名）
     */
    public static void logParsedBits(String prefix, String nodeName, int value, BitDefinition[] bitDefs) {
        Map<String, Boolean> bits = parseToMap(value, bitDefs);
        StringBuilder sb = new StringBuilder();
        sb.append(prefix).append("[位解析] ").append(nodeName)
                .append(" (值=").append(value).append(") → ");
        bits.forEach((name, state) -> sb.append(name).append("=").append(state ? "1" : "0").append(", "));
        if (sb.charAt(sb.length() - 2) == ',') {
            sb.setLength(sb.length() - 2);
        }
        log.info(sb.toString());
    }
}
