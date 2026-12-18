package com.smartpolice.system.domain.vo;

import lombok.Data;

import java.util.List;

/**
 * 前端动态路由节点。
 */
@Data
public class RouterVO {

    private String name;
    private String path;
    private String component;
    private boolean hidden;
    private Meta meta;
    private List<RouterVO> children;

    @Data
    public static class Meta {
        private String title;
        private String icon;

        public Meta(String title, String icon) {
            this.title = title;
            this.icon = icon;
        }
    }
}
