package com.example.opcua.cache;

/**
 * 单个位的定义：位索引 + 含义描述
 */
public class BitDefinition {

    /** 位索引（0-15） */
    private int bit;

    /** 位名称/含义 */
    private String name;

    public BitDefinition() {}

    public BitDefinition(int bit, String name) {
        this.bit = bit;
        this.name = name;
    }

    public int getBit() {
        return bit;
    }

    public void setBit(int bit) {
        this.bit = bit;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    @Override
    public String toString() {
        return "Bit[" + bit + "]=" + name;
    }
}
