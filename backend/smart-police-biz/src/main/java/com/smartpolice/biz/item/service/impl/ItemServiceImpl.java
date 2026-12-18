package com.smartpolice.biz.item.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartpolice.biz.item.dto.ItemCreateRequest;
import com.smartpolice.biz.item.dto.ItemQuery;
import com.smartpolice.biz.item.dto.ItemUpdateRequest;
import com.smartpolice.biz.item.entity.Item;
import com.smartpolice.biz.item.mapper.ItemMapper;
import com.smartpolice.biz.item.service.ItemService;
import com.smartpolice.biz.item.vo.ItemVO;
import com.smartpolice.common.exception.ServiceException;
import com.smartpolice.common.result.PageResult;
import com.smartpolice.common.security.SecurityUtils;
import com.smartpolice.system.mapper.SysDeptMapper;
import com.smartpolice.system.service.CodeGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ItemServiceImpl implements ItemService {

    private static final String DEFAULT_STATUS = "IN_STOCK";

    private final ItemMapper itemMapper;
    private final SysDeptMapper deptMapper;
    private final CodeGenerator codeGenerator;

    @Override
    public PageResult<ItemVO> page(ItemQuery query) {
        Page<Item> page = itemMapper.selectItemPage(query.toPage(), query);
        List<ItemVO> records = page.getRecords().stream().map(ItemVO::from).toList();
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public ItemVO get(Long id) {
        Item item = itemMapper.selectItemDetail(id);
        if (item == null) {
            throw ServiceException.notFound("物品不存在");
        }
        SecurityUtils.assertCreatorVisible(item.getDeptId(), item.getCreateBy());
        return ItemVO.from(item);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(ItemCreateRequest request) {
        Long deptId = resolveDeptForCreate(request.getDeptId());
        requireVisibleCase(request.getCaseId());
        Item item = new Item();
        BeanUtils.copyProperties(request, item);
        item.setCode(codeGenerator.nextCode("ITEM"));
        item.setDeptId(deptId);
        item.setStatus(StringUtils.hasText(request.getStatus()) ? request.getStatus() : DEFAULT_STATUS);
        if (item.getRegisterTime() == null) {
            item.setRegisterTime(LocalDateTime.now());
        }
        itemMapper.insert(item);
        return item.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, ItemUpdateRequest request) {
        Item existing = itemMapper.selectById(id);
        if (existing == null) {
            throw ServiceException.notFound("物品不存在");
        }
        SecurityUtils.assertCreatorVisible(existing.getDeptId(), existing.getCreateBy());

        Item update = new Item();
        update.setId(id);
        update.setName(request.getName());
        update.setItemType(request.getItemType());
        update.setQuantity(request.getQuantity());
        update.setValue(request.getValue());
        update.setRemark(request.getRemark());
        if (StringUtils.hasText(request.getStatus())) {
            update.setStatus(request.getStatus());
        }
        if (request.getCaseId() != null) {
            requireVisibleCase(request.getCaseId());
            update.setCaseId(request.getCaseId());
        }
        if (request.getKeeper() != null) {
            update.setKeeper(request.getKeeper());
        }
        if (request.getRegisterTime() != null) {
            update.setRegisterTime(request.getRegisterTime());
        }
        if (request.getDeptId() != null) {
            requireDept(request.getDeptId());
            SecurityUtils.assertDeptVisible(request.getDeptId());
            update.setDeptId(request.getDeptId());
        }
        itemMapper.updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Item existing = itemMapper.selectById(id);
        if (existing == null) {
            return;
        }
        SecurityUtils.assertCreatorVisible(existing.getDeptId(), existing.getCreateBy());
        itemMapper.deleteById(id);
    }

    private Long resolveDeptForCreate(Long deptId) {
        Long target = deptId == null ? SecurityUtils.getDeptId() : deptId;
        if (target == null) {
            throw ServiceException.badRequest("所属部门不能为空");
        }
        requireDept(target);
        SecurityUtils.assertDeptVisible(target);
        return target;
    }

    private void requireDept(Long deptId) {
        if (deptMapper.selectById(deptId) == null) {
            throw ServiceException.badRequest("所属部门不存在");
        }
    }

    /**
     * 引用案件前校验其不仅存在且在可见范围内：案件按承办人口径（officer_id），
     * 防止只判存在时把物品挂到无权查看的案件上或借报错差异探测案件是否存在。
     */
    private void requireVisibleCase(Long caseId) {
        if (caseId == null) {
            return;
        }
        ItemMapper.OwnershipRef owner = itemMapper.selectCaseOwnership(caseId);
        if (owner == null) {
            throw ServiceException.badRequest("关联案件不存在");
        }
        SecurityUtils.assertHandlerVisible(owner.getDeptId(), owner.getOfficerId());
    }
}
