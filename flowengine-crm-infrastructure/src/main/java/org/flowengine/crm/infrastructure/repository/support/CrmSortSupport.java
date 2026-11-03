package org.flowengine.crm.infrastructure.repository.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;

/**
 * CRM 列表排序白名单（BP-02）。
 *
 * <p>20261030-chenweihua：前端排序面板能选哪些字段，由服务端白名单说了算，
 * 白名单用「列引用」而不是「列名字符串」：
 * <ul>
 *   <li>列名写错 → 编译期就报「找不到符号」，不会拖到运行期才报 column does not exist；</li>
 *   <li>拼不出注入 —— 传进来的 orderBy 只当 Map 的 key 用，永远不进 SQL 文本。</li>
 * </ul>
 *
 * <p>白名单外的字段一律忽略并回落到默认排序，而不是抛错：
 * 前端排序面板与后端白名单是两份清单，万一不同步，
 * 直接报错会让整个列表页打不开；忽略并回落至少页面还能用（记一条 warn 便于排查）。
 *
 * <p>NULL 的顺序沿用 PostgreSQL 默认（升序 NULL 在后、降序 NULL 在前）。
 * 「最后跟进时间」倒序时从未跟进的记录排在最前 ——
 * 这恰恰是销售最想先看到的那批，不是 bug，故不改写 NULL 顺序。
 */
@Slf4j
public final class CrmSortSupport {

    private CrmSortSupport() {
    }

    /**
     * 套用排序。
     *
     * @param wrapper        条件构造器
     * @param orderBy        排序字段（前端传的 key）
     * @param orderDirection 排序方向：asc / desc，其它值按 asc 处理
     * @param whitelist      可排序字段白名单
     * @param stableColumn   稳定的次排序列（主键），保证翻页不重不漏
     * @param defaultColumn  默认排序列（未指定或非法排序字段时用）
     */
    public static <T> void apply(LambdaQueryWrapper<T> wrapper,
                                 String orderBy,
                                 String orderDirection,
                                 Map<String, SFunction<T, ?>> whitelist,
                                 SFunction<T, ?> stableColumn,
                                 SFunction<T, ?> defaultColumn) {
        SFunction<T, ?> column = resolve(orderBy, whitelist);
        if (column == null) {
            wrapper.orderByDesc(defaultColumn).orderByAsc(stableColumn);
            return;
        }
        boolean asc = !"desc".equalsIgnoreCase(orderDirection);
        wrapper.orderBy(true, asc, column);
        wrapper.orderBy(true, true, stableColumn);
    }

    /** 取白名单里的列；不在白名单内返回 null（调用方据此回落默认排序） */
    private static <T> SFunction<T, ?> resolve(String orderBy, Map<String, SFunction<T, ?>> whitelist) {
        if (orderBy == null || orderBy.isBlank()) {
            return null;
        }
        SFunction<T, ?> column = whitelist.get(orderBy);
        if (column == null) {
            log.warn("[CRM 排序] 字段不在白名单内，已按默认排序处理：{}", orderBy);
        }
        return column;
    }
}
