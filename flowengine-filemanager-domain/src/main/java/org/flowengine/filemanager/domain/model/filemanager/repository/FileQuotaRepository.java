package org.flowengine.filemanager.domain.model.filemanager.repository;

/**
 * 20261115-chenweihua：P1-03 文件存储配额仓储接口。
 * 已用容量不在此仓储职责内（由 FileManagerRepository 实时 SUM）。
 */
public interface FileQuotaRepository {

    /**
     * 查询主体配额上限。
     * @param subjectType user/dept
     * @param subjectId 主体ID
     * @return 配额字节数；-1=不限制；null=无记录（走配置默认）
     */
    Long findQuotaBytes(String subjectType, String subjectId);

    /**
     * 新增或更新主体配额。
     * @return 影响行数
     */
    int upsert(String subjectType, String subjectId, Long quotaBytes, String operator);
}