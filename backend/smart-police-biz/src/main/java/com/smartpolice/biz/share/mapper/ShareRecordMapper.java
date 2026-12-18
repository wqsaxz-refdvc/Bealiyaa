package com.smartpolice.biz.share.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartpolice.biz.share.dto.ShareQuery;
import com.smartpolice.biz.share.entity.ShareRecord;
import com.smartpolice.biz.share.vo.ShareDataVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ShareRecordMapper extends BaseMapper<ShareRecord> {

    /**
     * 分页查询共享记录。
     * <p>biz_share_record 没有 dept_id 列，无法直接套用按 dept_id 追加条件的 @DataScope；
     * 这里按 direction 强制限定 from_dept_id / to_dept_id = 当前登录人部门，
     * 与接口契约「APPLY 查我发起的 / APPROVE 查发给我的」一致。</p>
     */
    Page<ShareRecord> selectSharePage(Page<ShareRecord> page,
                                      @Param("q") ShareQuery query,
                                      @Param("deptId") Long deptId);

    /** 共享记录详情（关联部门名称与申请人/审批人姓名） */
    ShareRecord selectShareDetail(@Param("id") Long id);

    List<ShareDataVO> selectAlarmData(@Param("ids") List<Long> ids);

    List<ShareDataVO> selectCaseData(@Param("ids") List<Long> ids);

    List<ShareDataVO> selectPersonData(@Param("ids") List<Long> ids);

    List<ShareDataVO> selectPlaceData(@Param("ids") List<Long> ids);

    List<ShareDataVO> selectItemData(@Param("ids") List<Long> ids);
}
