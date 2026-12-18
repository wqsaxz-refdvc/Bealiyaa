package com.smartpolice.common.handler;

import com.baomidou.mybatisplus.extension.plugins.handler.DataPermissionHandler;
import com.smartpolice.common.annotation.DataScope;
import com.smartpolice.common.security.LoginUser;
import com.smartpolice.common.security.SecurityUtils;
import lombok.extern.slf4j.Slf4j;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.Parenthesis;
import net.sf.jsqlparser.expression.operators.conditional.AndExpression;
import net.sf.jsqlparser.expression.operators.conditional.OrExpression;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 数据权限处理器。
 *
 * <p>在 MyBatis-Plus 的 SQL 解析阶段工作：Mapper 方法上标注了 {@link DataScope} 时，
 * 根据登录人的数据范围往 WHERE 子句里追加过滤条件，业务代码不需要关心数据可见性。</p>
 *
 * <p>数据范围取值：1 全部、2 本部门、3 本部门及下级、4 仅本人、5 自定义部门。
 * 多角色时取最宽松的范围；未知取值按「最小权限」处理（查不到数据）。</p>
 *
 * <p>约定：被标注的查询方法，其 SQL 必须使用注解里声明的表别名
 * （例如 {@code @DataScope(deptAlias = "a")} 对应 {@code FROM biz_alarm a}），
 * 否则追加的条件会因找不到别名而报错。带 JOIN 的查询应把主表作为数据权限表。</p>
 *
 * <p>追加的条件只来自登录会话中的部门 ID（Long）和账号，并经 JSqlParser 解析为表达式后
 * 与原 WHERE 做 AND，不做任何业务参数的字符串拼接。</p>
 */
@Slf4j
public class DataScopeHandler implements DataPermissionHandler {

    private static final Map<String, Optional<DataScope>> ANNOTATION_CACHE = new ConcurrentHashMap<>();

    @Override
    public Expression getSqlSegment(Expression where, String mappedStatementId) {
        DataScope dataScope = ANNOTATION_CACHE
                .computeIfAbsent(mappedStatementId, DataScopeHandler::resolveAnnotation)
                .orElse(null);
        if (dataScope == null) {
            return null;
        }
        LoginUser user = SecurityUtils.getLoginUser();
        if (user == null || user.isAdmin()) {
            return null;
        }
        Expression condition = buildCondition(
                qualify(dataScope.deptAlias(), "dept_id"),
                qualify(dataScope.userAlias(), dataScope.userColumn()),
                user, dataScope);
        if (condition == null) {
            return null;
        }
        if (where == null) {
            return condition;
        }
        // 原 WHERE 含 OR 时必须加括号，否则 AND 的优先级会改变原有语义
        Expression left = where instanceof OrExpression ? new Parenthesis().withExpression(where) : where;
        return new AndExpression(left, condition);
    }

    private Expression buildCondition(String deptColumn, String userColumn, LoginUser user, DataScope dataScope) {
        String scope = user.getDataScope();
        if (scope == null) {
            return parse("1 = 0");
        }
        return switch (scope) {
            case "1" -> null;
            case "2" -> parse(deptColumn + " = " + user.getDeptId());
            case "3", "5" -> {
                Set<Long> deptIds = user.getDataScopeDeptIds();
                if (deptIds == null || deptIds.isEmpty()) {
                    yield parse("1 = 0");
                }
                yield parse(deptColumn + " IN ("
                        + deptIds.stream().map(String::valueOf).collect(Collectors.joining(",")) + ")");
            }
            case "4" -> dataScope.userIdColumn()
                    ? parse(userColumn + " = " + user.getUserId())
                    : parse(userColumn + " = '" + escape(user.getUsername()) + "'");
            default -> parse("1 = 0");
        };
    }

    private String qualify(String alias, String column) {
        return alias == null || alias.isBlank() ? column : alias + "." + column;
    }

    private String escape(String value) {
        return value == null ? "" : value.replace("'", "''");
    }

    private Expression parse(String condition) {
        try {
            return CCJSqlParserUtil.parseCondExpression(condition);
        } catch (JSQLParserException e) {
            throw new IllegalStateException("数据权限条件解析失败: " + condition, e);
        }
    }

    private static Optional<DataScope> resolveAnnotation(String mappedStatementId) {
        int index = mappedStatementId.lastIndexOf('.');
        if (index < 0) {
            return Optional.empty();
        }
        String className = mappedStatementId.substring(0, index);
        String methodName = mappedStatementId.substring(index + 1);
        try {
            Class<?> mapper = Class.forName(className);
            for (Method method : mapper.getDeclaredMethods()) {
                if (method.getName().equals(methodName)) {
                    DataScope annotation = method.getAnnotation(DataScope.class);
                    if (annotation != null) {
                        return Optional.of(annotation);
                    }
                }
            }
        } catch (ClassNotFoundException e) {
            log.debug("未找到 Mapper 类: {}", className);
        }
        return Optional.empty();
    }
}
