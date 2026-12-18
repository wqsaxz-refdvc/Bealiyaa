package com.smartpolice.system.service;

import com.smartpolice.common.domain.PageQuery;
import com.smartpolice.common.result.PageResult;
import com.smartpolice.system.domain.dto.DictItemSaveRequest;
import com.smartpolice.system.domain.dto.DictTypeSaveRequest;
import com.smartpolice.system.domain.entity.SysDictItem;
import com.smartpolice.system.domain.entity.SysDictType;
import com.smartpolice.system.domain.vo.DictItemVO;

import java.util.List;

public interface SysDictService {

    PageResult<SysDictType> pageTypes(PageQuery pageQuery, String keyword, String status);

    List<SysDictType> listTypes();

    List<SysDictItem> listItems(Long dictTypeId);

    /** 按字典编码取字典项（走 Redis 缓存） */
    List<DictItemVO> itemsByTypeCode(String typeCode);

    Long createType(DictTypeSaveRequest request);

    void updateType(Long id, DictTypeSaveRequest request);

    void deleteType(Long id);

    Long createItem(DictItemSaveRequest request);

    void updateItem(Long id, DictItemSaveRequest request);

    void deleteItem(Long id);
}
