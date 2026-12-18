package com.smartpolice.warning.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 预警处置流水。
 *
 * <p>表结构只有「谁在什么时候把状态从什么改成了什么」，没有审计字段与逻辑删除，
 * 因此不继承 BaseEntity；流水只追加、不修改，是处置闭环可追溯的依据。</p>
 */
@Data
@TableName("warn_handle_log")
public class WarnHandleLog implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long recordId;

    /** 动作：CREATE / ASSIGN / HANDLE / SUBMIT_REVIEW / REVIEW_PASS / REVIEW_REJECT / CLOSE */
    private String action;

    /** 变更前状态，CREATE 时为空 */
    private String fromStatus;

    /** 变更后状态 */
    private String toStatus;

    private Long userId;

    private String userName;

    /** 处理说明 */
    private String note;

    private LocalDateTime createTime;
}
