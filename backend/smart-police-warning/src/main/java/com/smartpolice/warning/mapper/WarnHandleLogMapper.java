package com.smartpolice.warning.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.smartpolice.warning.entity.WarnHandleLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 预警处置流水 Mapper。
 */
@Mapper
public interface WarnHandleLogMapper extends BaseMapper<WarnHandleLog> {

    /**
     * 查询某条预警的全部处置流水，按时间升序；同一秒内的多条流水用主键兜底保证顺序稳定。
     */
    @Select("SELECT id, record_id, action, from_status, to_status, user_id, user_name, note, create_time "
            + "FROM warn_handle_log WHERE record_id = #{recordId} ORDER BY create_time ASC, id ASC")
    List<WarnHandleLog> selectByRecordId(@Param("recordId") Long recordId);
}
