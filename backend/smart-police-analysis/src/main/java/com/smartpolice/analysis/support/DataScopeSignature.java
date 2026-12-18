package com.smartpolice.analysis.support;

import com.smartpolice.common.security.LoginUser;
import com.smartpolice.common.security.SecurityUtils;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * 当前登录人数据范围签名。
 *
 * <p>统计结果与数据权限强相关：同一个「驾驶舱总览」接口，市局管理员看到全局数据，
 * 派出所用户只看到本部门数据。如果缓存 key 不带数据范围，先访问者的结果会被后访问者复用，
 * 造成跨部门数据泄露。因此缓存 key 统一拼上本签名，签名规则与 {@code DataScopeHandler} 的过滤逻辑一一对应：</p>
 * <ul>
 *   <li>全部数据（管理员 / data_scope = 1）：ALL</li>
 *   <li>本部门（data_scope = 2）：D{deptId}</li>
 *   <li>本部门及以下 / 自定义部门（data_scope = 3/5）：M{升序部门 ID，'-' 连接}</li>
 *   <li>仅本人（data_scope = 4）：U{userId}</li>
 *   <li>其它未知取值：NONE（与拦截器的 1 = 0 保持一致，不返回任何数据）</li>
 * </ul>
 */
public final class DataScopeSignature {

    private DataScopeSignature() {
    }

    public static String current() {
        LoginUser user = SecurityUtils.getLoginUser();
        // 未登录或管理员时 DataScopeHandler 不追加过滤条件，与 ALL 语义一致
        if (user == null || user.isAdmin()) {
            return "ALL";
        }
        String scope = user.getDataScope();
        if (scope == null) {
            return "NONE";
        }
        return switch (scope) {
            case "1" -> "ALL";
            case "2" -> "D" + user.getDeptId();
            case "3", "5" -> {
                Set<Long> deptIds = user.getDataScopeDeptIds();
                if (deptIds == null || deptIds.isEmpty()) {
                    yield "NONE";
                }
                // 排序后再拼接，保证同一组部门无论集合顺序如何都落到同一个缓存 key
                yield "M" + deptIds.stream().sorted().map(String::valueOf).collect(Collectors.joining("-"));
            }
            case "4" -> "U" + user.getUserId();
            default -> "NONE";
        };
    }
}
