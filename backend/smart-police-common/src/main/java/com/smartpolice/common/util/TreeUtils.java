package com.smartpolice.common.util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * 树形结构构建工具：把扁平列表按父子关系组装成森林。
 */
public final class TreeUtils {

    private TreeUtils() {
    }

    /**
     * @param nodes          扁平节点列表
     * @param idGetter       取节点 ID
     * @param parentGetter   取父节点 ID
     * @param childrenGetter 取子节点集合（可为 null）
     * @param childrenSetter 设置子节点集合
     * @return 根节点列表；父节点不在列表中的节点也会作为根返回
     */
    public static <T, I> List<T> build(List<T> nodes,
                                       Function<T, I> idGetter,
                                       Function<T, I> parentGetter,
                                       Function<T, List<T>> childrenGetter,
                                       BiConsumer<T, List<T>> childrenSetter) {
        Map<I, T> byId = new LinkedHashMap<>();
        for (T node : nodes) {
            byId.put(idGetter.apply(node), node);
        }
        List<T> roots = new ArrayList<>();
        for (T node : nodes) {
            I parentId = parentGetter.apply(node);
            T parent = parentId == null ? null : byId.get(parentId);
            if (parent == null) {
                roots.add(node);
                continue;
            }
            List<T> children = childrenGetter.apply(parent);
            if (children == null) {
                children = new ArrayList<>();
                childrenSetter.accept(parent, children);
            }
            children.add(node);
        }
        return roots;
    }
}
