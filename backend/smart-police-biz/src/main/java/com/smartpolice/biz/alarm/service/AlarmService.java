package com.smartpolice.biz.alarm.service;

import com.smartpolice.biz.alarm.dto.AlarmCreateRequest;
import com.smartpolice.biz.alarm.dto.AlarmCursorQuery;
import com.smartpolice.biz.alarm.dto.AlarmHandleRequest;
import com.smartpolice.biz.alarm.dto.AlarmQuery;
import com.smartpolice.biz.alarm.dto.AlarmUpdateRequest;
import com.smartpolice.biz.alarm.vo.AlarmOptionVO;
import com.smartpolice.biz.alarm.vo.AlarmVO;
import com.smartpolice.common.result.CursorPage;
import com.smartpolice.common.result.PageResult;

import java.io.OutputStream;
import java.util.List;

public interface AlarmService {

    PageResult<AlarmVO> page(AlarmQuery query);

    CursorPage<AlarmVO> cursor(AlarmCursorQuery query);

    AlarmVO get(Long id);

    Long create(AlarmCreateRequest request);

    void update(Long id, AlarmUpdateRequest request);

    void delete(Long id);

    /** 处警/结案：PENDING → PROCESSING → CLOSED，允许 PENDING → CLOSED，禁止 CLOSED 之后继续流转 */
    void handle(Long id, AlarmHandleRequest request);

    /** 按游标分批查询并流式写出 Excel（每批不超过 5000 条） */
    void export(AlarmQuery query, OutputStream outputStream);

    List<AlarmOptionVO> options();
}
