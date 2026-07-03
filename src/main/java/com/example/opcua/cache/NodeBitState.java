package com.example.opcua.cache;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * 单个节点的位解析状态缓存。
 * 存储原始值 + 每个位的状态 + 更新时间。
 */
public class NodeBitState {

    /** 该节点的原始整数值 */
    private volatile int rawValue;

    /** 位索引 -> 位状态（true/false） */
    private final ConcurrentMap<Integer, Boolean> bits = new ConcurrentHashMap<>();

    /** 位索引 -> 位名称 */
    private final ConcurrentMap<Integer, String> bitNames = new ConcurrentHashMap<>();

    /** 最后更新时间 */
    private volatile Instant lastUpdate = Instant.EPOCH;

    /**
     * 根据原始 UInt16 值和位定义更新所有位状态。
     */
    public void update(int rawValue, BitDefinition[] bitDefs) {
        this.rawValue = rawValue;
        for (BitDefinition def : bitDefs) {
            boolean state = (rawValue & (1 << def.getBit())) != 0;
            bits.put(def.getBit(), state);
            bitNames.put(def.getBit(), def.getName());
        }
        this.lastUpdate = Instant.now();
    }

    /**
     * 获取某一位的状态
     */
    public Boolean getBitState(int bit) {
        return bits.get(bit);
    }

    /**
     * 获取某一位的名称
     */
    public String getBitName(int bit) {
        return bitNames.get(bit);
    }

    /**
     * 获取所有位状态
     */
    public ConcurrentMap<Integer, Boolean> getAllBits() {
        return bits;
    }

    /**
     * 获取所有位名称
     */
    public ConcurrentMap<Integer, String> getAllBitNames() {
        return bitNames;
    }

    public int getRawValue() {
        return rawValue;
    }

    public Instant getLastUpdate() {
        return lastUpdate;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("Raw=").append(rawValue).append(", Bits={");
        bits.forEach((idx, state) ->
                sb.append(String.format("[%d]%s=%s, ", idx, bitNames.getOrDefault(idx, "?"), state)));
        if (sb.charAt(sb.length() - 2) == ',') {
            sb.setLength(sb.length() - 2);
        }
        sb.append("}");
        return sb.toString();
    }
}
