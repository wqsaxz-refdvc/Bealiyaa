package com.smartpolice.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.smartpolice.system.domain.entity.SysSequence;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 号段发号 Mapper。
 */
@Mapper
public interface SysSequenceMapper extends BaseMapper<SysSequence> {

    /**
     * 加行锁读取号段配置。必须在一个事务中调用，锁会保持到事务结束。
     */
    @Select("SELECT * FROM sys_sequence WHERE biz_type = #{bizType} FOR UPDATE")
    SysSequence selectForUpdate(@Param("bizType") String bizType);

    @Update("UPDATE sys_sequence SET next_val = #{nextVal} WHERE biz_type = #{bizType}")
    int updateNextVal(@Param("bizType") String bizType, @Param("nextVal") long nextVal);

    @Insert("""
            INSERT INTO sys_sequence (biz_type, prefix, next_val, step)
            VALUES (#{bizType}, #{prefix}, 1, #{step})
            """)
    int insertSequence(@Param("bizType") String bizType, @Param("prefix") String prefix, @Param("step") int step);
}
