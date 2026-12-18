package com.smartpolice.common.util;

import lombok.Data;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 树形结构构建测试（菜单、部门都用它）。
 */
class TreeUtilsTest {

    @Data
    static class Node {
        private final Long id;
        private final Long parentId;
        private List<Node> children;

        Node(Long id, Long parentId) {
            this.id = id;
            this.parentId = parentId;
        }
    }

    @Test
    @DisplayName("扁平列表按父子关系组装成森林")
    void shouldBuildForest() {
        List<Node> nodes = List.of(
                new Node(1L, 0L),
                new Node(2L, 1L),
                new Node(3L, 1L),
                new Node(4L, 2L),
                new Node(5L, 0L)
        );

        List<Node> roots = TreeUtils.build(nodes, Node::getId, Node::getParentId,
                Node::getChildren, Node::setChildren);

        assertThat(roots).extracting(Node::getId).containsExactly(1L, 5L);
        Node first = roots.get(0);
        assertThat(first.getChildren()).extracting(Node::getId).containsExactly(2L, 3L);
        assertThat(first.getChildren().get(0).getChildren()).extracting(Node::getId).containsExactly(4L);
        assertThat(roots.get(1).getChildren()).isNull();
    }

    @Test
    @DisplayName("父节点不在列表中的节点作为根返回，不丢数据")
    void shouldTreatOrphanAsRoot() {
        List<Node> nodes = List.of(new Node(9L, 100L), new Node(10L, 9L));

        List<Node> roots = TreeUtils.build(nodes, Node::getId, Node::getParentId,
                Node::getChildren, Node::setChildren);

        assertThat(roots).extracting(Node::getId).containsExactly(9L);
        assertThat(roots.get(0).getChildren()).extracting(Node::getId).containsExactly(10L);
    }

    @Test
    @DisplayName("已有子节点集合时在其基础上追加，不覆盖")
    void shouldAppendToExistingChildren() {
        Node root = new Node(1L, 0L);
        root.setChildren(new ArrayList<>(List.of(new Node(99L, 1L))));
        List<Node> nodes = List.of(root, new Node(2L, 1L));

        List<Node> roots = TreeUtils.build(nodes, Node::getId, Node::getParentId,
                Node::getChildren, Node::setChildren);

        assertThat(roots.get(0).getChildren()).extracting(Node::getId).containsExactly(99L, 2L);
    }

    @Test
    @DisplayName("空列表返回空结果")
    void shouldReturnEmptyForEmptyInput() {
        assertThat(TreeUtils.build(List.<Node>of(), Node::getId, Node::getParentId,
                Node::getChildren, Node::setChildren)).isEmpty();
    }
}
