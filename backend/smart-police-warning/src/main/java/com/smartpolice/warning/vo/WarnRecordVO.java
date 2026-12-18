package com.smartpolice.warning.vo;

import com.smartpolice.common.util.JsonUtils;
import com.smartpolice.warning.entity.WarnRecord;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 预警记录展示对象。
 *
 * <p>payload 在库里是 JSON 字符串，出参时反序列化为 JSON 对象，前端可直接读取触发值、阈值、
 * 时间窗与样本 ID 列表；反序列化失败时退化为原始字符串，保证详情接口不会因脏数据报错。</p>
 */
@Data
public class WarnRecordVO {

    private Long id;
    private String code;
    private Long ruleId;
    private String ruleCode;
    private String ruleName;
    private String title;
    private String level;
    private String status;
    private String dedupKey;
    private String content;
    private Object payload;
    private Long relatedAlarmId;
    private Long relatedPlaceId;
    private Long relatedPersonId;
    private Long deptId;
    private String deptName;
    private Long assigneeId;
    private String assigneeName;
    private Long handleUserId;
    private String handleUserName;
    private String handleNote;
    private LocalDateTime handleTime;
    private LocalDateTime resolveTime;
    private LocalDateTime createTime;

    public static WarnRecordVO from(WarnRecord record) {
        WarnRecordVO vo = new WarnRecordVO();
        vo.fill(record);
        return vo;
    }

    /** 子类（详情 VO）复用字段填充逻辑 */
    protected void fill(WarnRecord record) {
        this.setId(record.getId());
        this.setCode(record.getCode());
        this.setRuleId(record.getRuleId());
        this.setRuleCode(record.getRuleCode());
        this.setRuleName(record.getRuleName());
        this.setTitle(record.getTitle());
        this.setLevel(record.getLevel());
        this.setStatus(record.getStatus());
        this.setDedupKey(record.getDedupKey());
        this.setContent(record.getContent());
        this.setPayload(parsePayload(record.getPayload()));
        this.setRelatedAlarmId(record.getRelatedAlarmId());
        this.setRelatedPlaceId(record.getRelatedPlaceId());
        this.setRelatedPersonId(record.getRelatedPersonId());
        this.setDeptId(record.getDeptId());
        this.setDeptName(record.getDeptName());
        this.setAssigneeId(record.getAssigneeId());
        this.setAssigneeName(record.getAssigneeName());
        this.setHandleUserId(record.getHandleUserId());
        this.setHandleUserName(record.getHandleUserName());
        this.setHandleNote(record.getHandleNote());
        this.setHandleTime(record.getHandleTime());
        this.setResolveTime(record.getResolveTime());
        this.setCreateTime(record.getCreateTime());
    }

    private static Object parsePayload(String payload) {
        if (payload == null || payload.isBlank()) {
            return null;
        }
        try {
            return JsonUtils.mapper().readValue(payload, Object.class);
        } catch (Exception e) {
            return payload;
        }
    }
}
