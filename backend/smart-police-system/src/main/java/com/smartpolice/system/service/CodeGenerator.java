package com.smartpolice.system.service;

/**
 * 业务编号生成器。
 */
public interface CodeGenerator {

    /**
     * 生成下一个业务编号，如 JQ20261219000123。
     *
     * @param bizType 业务类型，见 sys_sequence.biz_type
     * @return 编号
     */
    String nextCode(String bizType);
}
