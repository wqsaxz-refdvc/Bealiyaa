package com.smartpolice.biz.share.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.smartpolice.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 跨部门数据共享记录。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_share_record")
public class ShareRecord extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String code;

    /** 发起部门 ID */
    private Long fromDeptId;

    /** 接收部门 ID */
    private Long toDeptId;

    /** 数据类型（字典 SHARE_DATA_TYPE）：ALARM/CASE/PERSON/PLACE/ITEM */
    private String dataType;

    /**
     * 共享的数据 ID 集合，以 JSON 数组文本落库（对应 MySQL JSON 列 data_ids）。
     * <p>JSON 列在 JDBC 层按字符串读写，业务层用 JsonUtils 负责序列化/反序列化。</p>
     */
    private String dataIds;

    private Integer dataCount;
    private String reason;

    /** 状态（字典 SHARE_STATUS）：PENDING/APPROVED/REJECTED/RECEIVED */
    private String status;

    private Long applyUserId;
    private LocalDateTime applyTime;
    private Long approveUserId;
    private LocalDateTime approveTime;
    private String approveNote;
    private LocalDateTime expireTime;

    /** 发起部门名称（关联查询，不落库） */
    @TableField(exist = false)
    private String fromDeptName;

    /** 接收部门名称（关联查询，不落库） */
    @TableField(exist = false)
    private String toDeptName;

    /** 申请人姓名（关联查询，不落库） */
    @TableField(exist = false)
    private String applyUserName;

    /** 审批人姓名（关联查询，不落库） */
    @TableField(exist = false)
    private String approveUserName;
}
