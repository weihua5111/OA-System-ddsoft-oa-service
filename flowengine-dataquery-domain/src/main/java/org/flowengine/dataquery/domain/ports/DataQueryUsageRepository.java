package org.flowengine.dataquery.domain.ports;

/**
 * 次数计数仓储端口。
 */
public interface DataQueryUsageRepository {

    /** 确保计数行存在（并发下幂等，靠唯一索引兜底） */
    void ensureRow(Long queryId, String subjectType, String subjectKey);

    /**
     * 原子占用一次：仅当已用次数小于上限时 +1。
     *
     * @return true=占用成功；false=已达上限（此时不做任何写入）
     */
    boolean tryIncrease(Long queryId, String subjectType, String subjectKey, int limit);

    /** 已用次数（无记录返回 0） */
    int getUsedCount(Long queryId, String subjectType, String subjectKey);

    /** 删除某查询系统的全部计数行（系统被删除时清理，避免遗留孤儿数据） */
    int deleteByQueryId(Long queryId);
}
