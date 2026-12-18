package com.smartpolice.system.domain.vo;

import com.smartpolice.system.domain.entity.SysDictItem;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 字典项展示对象，供前端下拉框使用。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DictItemVO {

    private String code;
    private String name;
    private String value;

    public static DictItemVO from(SysDictItem item) {
        return new DictItemVO(item.getCode(), item.getName(), item.getValue());
    }
}
