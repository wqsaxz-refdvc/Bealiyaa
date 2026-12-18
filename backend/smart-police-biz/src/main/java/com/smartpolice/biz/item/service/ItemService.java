package com.smartpolice.biz.item.service;

import com.smartpolice.biz.item.dto.ItemCreateRequest;
import com.smartpolice.biz.item.dto.ItemQuery;
import com.smartpolice.biz.item.dto.ItemUpdateRequest;
import com.smartpolice.biz.item.vo.ItemVO;
import com.smartpolice.common.result.PageResult;

public interface ItemService {

    PageResult<ItemVO> page(ItemQuery query);

    ItemVO get(Long id);

    Long create(ItemCreateRequest request);

    void update(Long id, ItemUpdateRequest request);

    void delete(Long id);
}
