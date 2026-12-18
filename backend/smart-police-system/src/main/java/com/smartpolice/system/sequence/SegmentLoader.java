package com.smartpolice.system.sequence;

import com.smartpolice.system.domain.entity.SysSequence;
import com.smartpolice.system.mapper.SysSequenceMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 从数据库申请号段。
 *
 * <p>「SELECT ... FOR UPDATE + UPDATE」放在一个独立事务里：行锁在事务提交时释放，
 * 因此并发实例申请到的号段不会重叠；事务一结束，锁立即释放，不影响其他业务读写该表。</p>
 */
@Service
@RequiredArgsConstructor
public class SegmentLoader {

    private static final int DEFAULT_STEP = 500;

    private final SysSequenceMapper sequenceMapper;

    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public Segment load(String bizType) {
        SysSequence sequence = sequenceMapper.selectForUpdate(bizType);
        if (sequence == null) {
            sequenceMapper.insertSequence(bizType, bizType, DEFAULT_STEP);
            sequence = sequenceMapper.selectForUpdate(bizType);
        }
        long start = sequence.getNextVal();
        long end = start + sequence.getStep() - 1;
        sequenceMapper.updateNextVal(bizType, end + 1);
        return new Segment(sequence.getPrefix(), start, end);
    }
}
