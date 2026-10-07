package org.flowengine.reservation.domain.valueobject;

import lombok.Builder;
import lombok.Getter;
import org.flowengine.reservation.domain.enums.DataScopeEnum;

import java.util.List;

/**
 * 数据权限过滤条件。
 * 20261007-chenweihua：P3-20 要求的三模式（ALL 全公司 / DEPT 本部门及下级 / SERVICE 仅本服务相关）
 * 必须收敛成一个可传递的过滤对象，由查询层统一注入。
 *
 * <p><b>为什么不做成 MyBatis 拦截器</b>：拦截器是全局生效的，一旦织入就会作用于
 * 定时任务、统计聚合、导出等<b>本就该看全量</b>的场景，届时要靠各种开关把它关掉，
 * 反而比显式传参更容易漏。显式传递的代价是每个查询方法多一个参数，
 * 收益是「谁能看到什么」在调用处一眼可见。
 *
 * <p>空对象表示不过滤（ALL），构造入口统一在 {@code DataScopeResolver}，查询层不做模式判断。
 */
@Getter
@Builder
public final class DataScopeFilter {

    private final DataScopeEnum scope;

    /** DEPT 模式下可见的部门（本部门 + 全部下级） */
    private final List<Long> deptIds;

    /** SERVICE 模式下的用户，命中申请人/受约人/派单人之一即可见 */
    private final Long userId;

    /** SERVICE 模式下用户有权限的服务 */
    private final List<Long> serviceIds;

    /** 不过滤（ALL 模式） */
    public static DataScopeFilter all() {
        return DataScopeFilter.builder()
            .scope(DataScopeEnum.ALL)
            .deptIds(List.of())
            .serviceIds(List.of())
            .build();
    }

    public boolean isAll() {
        return scope == DataScopeEnum.ALL;
    }
}
