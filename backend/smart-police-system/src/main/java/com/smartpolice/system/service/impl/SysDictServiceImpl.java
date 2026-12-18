package com.smartpolice.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartpolice.common.constant.CommonConstants;
import com.smartpolice.common.constant.RedisKeyConstants;
import com.smartpolice.common.domain.PageQuery;
import com.smartpolice.common.exception.ServiceException;
import com.smartpolice.common.result.PageResult;
import com.smartpolice.system.domain.dto.DictItemSaveRequest;
import com.smartpolice.system.domain.dto.DictTypeSaveRequest;
import com.smartpolice.system.domain.entity.SysDictItem;
import com.smartpolice.system.domain.entity.SysDictType;
import com.smartpolice.system.domain.vo.DictItemVO;
import com.smartpolice.system.mapper.SysDictItemMapper;
import com.smartpolice.system.mapper.SysDictTypeMapper;
import com.smartpolice.system.service.SysDictService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Slf4j
@Service
@RequiredArgsConstructor
public class SysDictServiceImpl implements SysDictService {

    /** 字典缓存基础过期时间（秒） */
    private static final long CACHE_TTL_SECONDS = 3600;

    private final SysDictTypeMapper dictTypeMapper;
    private final SysDictItemMapper dictItemMapper;
    private final RedisTemplate<String, Object> redisTemplate;

    @Override
    public PageResult<SysDictType> pageTypes(PageQuery pageQuery, String keyword, String status) {
        LambdaQueryWrapper<SysDictType> wrapper = new LambdaQueryWrapper<SysDictType>()
                .and(StringUtils.hasText(keyword), w -> w.like(SysDictType::getName, keyword).or().like(SysDictType::getCode, keyword))
                .eq(StringUtils.hasText(status), SysDictType::getStatus, status)
                .orderByAsc(SysDictType::getSortOrder);
        return PageResult.of(dictTypeMapper.selectPage(pageQuery.toPage(), wrapper));
    }

    @Override
    public List<SysDictType> listTypes() {
        return dictTypeMapper.selectList(new LambdaQueryWrapper<SysDictType>()
                .eq(SysDictType::getStatus, CommonConstants.STATUS_NORMAL)
                .orderByAsc(SysDictType::getSortOrder));
    }

    @Override
    public List<SysDictItem> listItems(Long dictTypeId) {
        return dictItemMapper.selectList(new LambdaQueryWrapper<SysDictItem>()
                .eq(SysDictItem::getDictTypeId, dictTypeId)
                .orderByAsc(SysDictItem::getSortOrder));
    }

    /**
     * 字典属于「读多写少」的热点数据，缓存到 Redis；
     * 过期时间附加随机抖动，避免大量 key 在同一时刻集中失效（缓存雪崩）。
     */
    @Override
    @SuppressWarnings("unchecked")
    public List<DictItemVO> itemsByTypeCode(String typeCode) {
        String key = RedisKeyConstants.DICT + typeCode;
        Object cached = null;
        try {
            cached = redisTemplate.opsForValue().get(key);
        } catch (DataAccessException e) {
            // 与 StatsCacheTemplate 的降级策略一致：Redis 不可用时直接回源数据库，缓存只是加速手段
            log.warn("读取字典缓存失败，降级查询数据库: typeCode={}, reason={}", typeCode, e.getMessage());
        }
        if (cached instanceof List<?> list) {
            return (List<DictItemVO>) list;
        }
        // 存入缓存的集合必须是可反序列化的实现（ArrayList），不能用 toList() 的不可变集合
        List<DictItemVO> items = new ArrayList<>(
                dictItemMapper.selectByTypeCode(typeCode).stream().map(DictItemVO::from).toList());
        long ttl = CACHE_TTL_SECONDS + ThreadLocalRandom.current().nextLong(0, 600);
        try {
            redisTemplate.opsForValue().set(key, items, Duration.ofSeconds(ttl));
        } catch (DataAccessException e) {
            log.warn("写入字典缓存失败，本次直接返回数据库结果: typeCode={}, reason={}", typeCode, e.getMessage());
        }
        return items;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createType(DictTypeSaveRequest request) {
        checkTypeCodeUnique(request.getCode(), null);
        SysDictType type = new SysDictType();
        BeanUtils.copyProperties(request, type);
        if (type.getStatus() == null) {
            type.setStatus(CommonConstants.STATUS_NORMAL);
        }
        if (type.getSortOrder() == null) {
            type.setSortOrder(0);
        }
        try {
            dictTypeMapper.insert(type);
        } catch (DuplicateKeyException e) {
            // 预检查与插入之间存在并发窗口，唯一索引兜底时转成明确的业务提示
            throw ServiceException.conflict("字典编码已存在: " + request.getCode());
        }
        return type.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateType(Long id, DictTypeSaveRequest request) {
        SysDictType existing = dictTypeMapper.selectById(id);
        if (existing == null) {
            throw ServiceException.notFound("字典类型不存在");
        }
        checkTypeCodeUnique(request.getCode(), id);
        SysDictType type = new SysDictType();
        BeanUtils.copyProperties(request, type);
        type.setId(id);
        dictTypeMapper.updateById(type);
        evictAfterCommit(existing.getCode());
        evictAfterCommit(request.getCode());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteType(Long id) {
        SysDictType existing = dictTypeMapper.selectById(id);
        if (existing == null) {
            return;
        }
        long items = dictItemMapper.selectCount(new LambdaQueryWrapper<SysDictItem>().eq(SysDictItem::getDictTypeId, id));
        if (items > 0) {
            throw ServiceException.badRequest("字典类型下存在字典项，无法删除");
        }
        dictTypeMapper.deleteById(id);
        evictAfterCommit(existing.getCode());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createItem(DictItemSaveRequest request) {
        SysDictType type = requireType(request.getDictTypeId());
        checkItemCodeUnique(request.getDictTypeId(), request.getCode(), null);
        SysDictItem item = new SysDictItem();
        BeanUtils.copyProperties(request, item);
        if (item.getStatus() == null) {
            item.setStatus(CommonConstants.STATUS_NORMAL);
        }
        if (item.getSortOrder() == null) {
            item.setSortOrder(0);
        }
        try {
            dictItemMapper.insert(item);
        } catch (DuplicateKeyException e) {
            throw ServiceException.conflict("字典项编码已存在: " + request.getCode());
        }
        evictAfterCommit(type.getCode());
        return item.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateItem(Long id, DictItemSaveRequest request) {
        SysDictItem existing = dictItemMapper.selectById(id);
        if (existing == null) {
            throw ServiceException.notFound("字典项不存在");
        }
        checkItemCodeUnique(request.getDictTypeId(), request.getCode(), id);
        SysDictItem item = new SysDictItem();
        BeanUtils.copyProperties(request, item);
        item.setId(id);
        dictItemMapper.updateById(item);
        evictAfterCommit(requireType(existing.getDictTypeId()).getCode());
        evictAfterCommit(requireType(request.getDictTypeId()).getCode());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteItem(Long id) {
        SysDictItem existing = dictItemMapper.selectById(id);
        if (existing == null) {
            return;
        }
        dictItemMapper.deleteById(id);
        evictAfterCommit(requireType(existing.getDictTypeId()).getCode());
    }

    private SysDictType requireType(Long id) {
        SysDictType type = dictTypeMapper.selectById(id);
        if (type == null) {
            throw ServiceException.badRequest("字典类型不存在");
        }
        return type;
    }

    private void checkTypeCodeUnique(String code, Long excludeId) {
        long count = dictTypeMapper.selectCount(new LambdaQueryWrapper<SysDictType>()
                .eq(SysDictType::getCode, code)
                .ne(excludeId != null, SysDictType::getId, excludeId));
        if (count > 0) {
            throw ServiceException.conflict("字典编码已存在: " + code);
        }
    }

    private void checkItemCodeUnique(Long dictTypeId, String code, Long excludeId) {
        long count = dictItemMapper.selectCount(new LambdaQueryWrapper<SysDictItem>()
                .eq(SysDictItem::getDictTypeId, dictTypeId)
                .eq(SysDictItem::getCode, code)
                .ne(excludeId != null, SysDictItem::getId, excludeId));
        if (count > 0) {
            throw ServiceException.conflict("字典项编码已存在: " + code);
        }
    }

    /**
     * 事务提交后再清缓存：若在事务内清理，提交前并发读可能把旧值重新写回缓存，
     * 导致数据库已是新值而缓存长期停留在旧值（缓存与库不一致）。
     */
    private void evictAfterCommit(String typeCode) {
        if (!StringUtils.hasText(typeCode)) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    evict(typeCode);
                }
            });
        } else {
            evict(typeCode);
        }
    }

    private void evict(String typeCode) {
        try {
            redisTemplate.delete(RedisKeyConstants.DICT + typeCode);
        } catch (DataAccessException e) {
            // 清理失败只记日志：缓存 TTL 到期后会自愈，不影响本次写库结果
            log.warn("清理字典缓存失败，将在 TTL 到期后自动恢复: typeCode={}, reason={}", typeCode, e.getMessage());
        }
    }
}
