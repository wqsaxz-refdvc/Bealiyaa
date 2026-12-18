package com.smartpolice.biz.alarm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartpolice.biz.alarm.dto.AlarmQuery;
import com.smartpolice.biz.alarm.entity.Alarm;
import com.smartpolice.biz.alarm.vo.AlarmOptionVO;
import com.smartpolice.common.annotation.DataScope;
import lombok.Data;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface AlarmMapper extends BaseMapper<Alarm> {

    /**
     * 分页查询警情。数据权限由拦截器按登录人的数据范围追加 dept_id / handle_user_id 过滤条件。
     */
    @DataScope(deptAlias = "a", userAlias = "a", userColumn = "handle_user_id", userIdColumn = true)
    Page<Alarm> selectAlarmPage(Page<Alarm> page, @Param("q") AlarmQuery query);

    /**
     * 游标分页查询警情：按 alarm_time DESC, id DESC，条件
     * (alarm_time &lt; lastTime) OR (alarm_time = lastTime AND id &lt; lastId)。
     * 导出也复用该方法分批拉取。同样受数据权限约束。
     */
    @DataScope(deptAlias = "a", userAlias = "a", userColumn = "handle_user_id", userIdColumn = true)
    List<Alarm> selectAlarmCursor(@Param("q") AlarmQuery query,
                                  @Param("lastTime") LocalDateTime lastTime,
                                  @Param("lastId") Long lastId,
                                  @Param("size") int size);

    /**
     * 警情下拉选项（受数据权限约束）。
     */
    @DataScope(deptAlias = "a", userAlias = "a", userColumn = "handle_user_id", userIdColumn = true)
    List<AlarmOptionVO> selectAlarmOptions();

    /**
     * 警情详情（JOIN 补齐场所名称、部门名称、处警人姓名）。按 ID 访问，可见性由服务层后置校验。
     */
    Alarm selectAlarmDetail(@Param("id") Long id);

    /**
     * 按 ID 查场所的部门与创建人，用于警情关联场所前的数据范围校验。
     * 放在本模块 Mapper 中避免直接依赖场所模块的内部查询。
     */
    @Select("SELECT id, dept_id, create_by FROM biz_place WHERE id = #{id} AND del_flag = 0")
    OwnershipRef selectPlaceOwnership(@Param("id") Long id);

    /** 被引用记录的归属信息（仅用于数据范围校验，不对外返回） */
    @Data
    class OwnershipRef {
        private Long id;
        private Long deptId;
        private String createBy;
    }
}
