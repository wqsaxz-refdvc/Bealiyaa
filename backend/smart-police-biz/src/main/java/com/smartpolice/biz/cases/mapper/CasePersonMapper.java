package com.smartpolice.biz.cases.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.smartpolice.biz.cases.entity.CasePerson;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CasePersonMapper extends BaseMapper<CasePerson> {
}
