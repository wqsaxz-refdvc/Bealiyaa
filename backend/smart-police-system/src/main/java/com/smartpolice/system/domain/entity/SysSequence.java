package com.smartpolice.system.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 号段发号表。
 */
@Data
@TableName("sys_sequence")
public class SysSequence implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String bizType;
    private String prefix;

    /** 下一个可用号段的起点 */
    private Long nextVal;

    /** 号段步长 */
    private Integer step;

    private LocalDateTime updateTime;
}
