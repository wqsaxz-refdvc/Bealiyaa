package com.smartpolice.biz.cases.service;

import com.smartpolice.biz.cases.dto.CaseCreateRequest;
import com.smartpolice.biz.cases.dto.CasePersonRequest;
import com.smartpolice.biz.cases.dto.CaseQuery;
import com.smartpolice.biz.cases.dto.CaseUpdateRequest;
import com.smartpolice.biz.cases.vo.CaseVO;
import com.smartpolice.common.result.PageResult;

import java.io.OutputStream;
import java.util.List;

public interface CaseService {

    PageResult<CaseVO> page(CaseQuery query);

    /** 案件详情，含关联人员 */
    CaseVO get(Long id);

    Long create(CaseCreateRequest request);

    void update(Long id, CaseUpdateRequest request);

    /** 删除案件：同一事务删除关联人员并把关联物品的 case_id 置空 */
    void delete(Long id);

    /** 覆盖式保存关联人员（同一事务先删后插） */
    void savePersons(Long id, List<CasePersonRequest> persons);

    /** 结案：记录 close_time */
    void close(Long id);

    /** 按 id 游标分批流式导出 Excel */
    void export(CaseQuery query, OutputStream outputStream);
}
