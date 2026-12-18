package com.smartpolice.biz.person.service;

import com.smartpolice.biz.person.dto.PersonCreateRequest;
import com.smartpolice.biz.person.dto.PersonQuery;
import com.smartpolice.biz.person.dto.PersonUpdateRequest;
import com.smartpolice.biz.person.vo.PersonVO;
import com.smartpolice.common.result.PageResult;

import java.io.OutputStream;

public interface PersonService {

    PageResult<PersonVO> page(PersonQuery query);

    PersonVO get(Long id);

    Long create(PersonCreateRequest request);

    void update(Long id, PersonUpdateRequest request);

    void delete(Long id);

    /** 流式导出人员数据（敏感字段脱敏、字典编码转中文名） */
    void export(PersonQuery query, OutputStream outputStream);
}
