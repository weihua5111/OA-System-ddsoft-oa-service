package org.flowengine.workflow.application.workflow.util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/**
 * 批量查询的分批执行器。
 * <p>
 * 背景：把循环里的单条查询改成 IN 批量查询后，IN 列表长度会随业务数据增长（流程实例、权限成员都可能是几千条）。
 * 一次性把整个列表拼进 SQL，绑定变量数与执行计划都会劣化，因此统一在这里切成固定批次执行。
 * <p>
 * 为什么单独成一个类：批量改写的落地点分散在多个 Service，各自写一遍分批循环会出现多份相同实现，
 * 后续调批次大小时要逐处改。收在这里，调用方只需要提供「单批怎么查」。
 *
 * 开发时间：2026-10-05
 * 作者：chenweihua
 */
public final class BatchQueryUtil {

    /**
     * 单批默认上限。
     * 取值是绑定变量开销与 SQL 往返次数之间的折中：再大收益递减，再小会让大列表退化成多次往返。
     */
    public static final int DEFAULT_BATCH_SIZE = 500;

    private BatchQueryUtil() {
    }

    /**
     * 按批执行查询并合并结果。
     * <p>
     * 空列表直接返回空结果：既省掉一次数据库往返，也避免 MyBatis 生成空 IN 子句造成 SQL 语法错误。
     * 单批查询返回 null（个别 Mapper 会这么写）统一按空结果处理，避免调用方 NPE。
     *
     * @param ids       待查主键列表，允许为 null
     * @param batchSize 单批大小，非正数时回退到 {@link #DEFAULT_BATCH_SIZE}
     * @param query     单批查询实现，入参是原列表的视图，只读使用
     * @param <T>       主键类型
     * @param <R>       单条结果类型
     * @return 各批结果合并后的列表，不会为 null
     */
    public static <T, R> List<R> queryInBatches(List<T> ids, int batchSize, Function<List<T>, List<R>> query) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        int size = batchSize > 0 ? batchSize : DEFAULT_BATCH_SIZE;
        if (ids.size() <= size) {
            return nullToEmpty(query.apply(ids));
        }
        List<R> rows = new ArrayList<>(ids.size());
        for (int from = 0; from < ids.size(); from += size) {
            rows.addAll(nullToEmpty(query.apply(ids.subList(from, Math.min(from + size, ids.size())))));
        }
        return rows;
    }

    private static <R> List<R> nullToEmpty(List<R> rows) {
        return rows == null ? Collections.emptyList() : rows;
    }
}
