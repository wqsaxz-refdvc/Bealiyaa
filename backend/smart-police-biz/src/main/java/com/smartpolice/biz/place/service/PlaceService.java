package com.smartpolice.biz.place.service;

import com.smartpolice.biz.place.dto.PlaceCreateRequest;
import com.smartpolice.biz.place.dto.PlaceQuery;
import com.smartpolice.biz.place.dto.PlaceUpdateRequest;
import com.smartpolice.biz.place.vo.PlaceImportResultVO;
import com.smartpolice.biz.place.vo.PlaceVO;
import com.smartpolice.common.result.PageResult;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface PlaceService {

    PageResult<PlaceVO> page(PlaceQuery query);

    /** 下拉列表，受数据权限约束 */
    List<PlaceVO> all();

    PlaceVO get(Long id);

    Long create(PlaceCreateRequest request);

    void update(Long id, PlaceUpdateRequest request);

    /** 被警情或案件引用时拒绝删除 */
    void delete(Long id);

    /** Excel 导入：模板列校验 + 逐行校验，错误行汇总返回，合法行落库 */
    PlaceImportResultVO importExcel(MultipartFile file);
}
