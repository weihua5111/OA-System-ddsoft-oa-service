package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.OfficePdfConversion;

/**
 * Office 转 PDF 记录仓储端口（domain）。
 *
 * <p>application 层的转换器只依赖本端口，持久化实现位于 infrastructure。</p>
 */
public interface OfficePdfConversionRepository {

    /**
     * 新建转换记录。
     *
     * @param record 初始记录（含任务号、源文件、状态与时间）
     * @return 含数据库主键的记录，供后续状态回写使用
     */
    OfficePdfConversion create(OfficePdfConversion record);

    /**
     * 回写转换状态（等价于原 updateById(record)）。
     *
     * @param record 带主键的转换记录
     */
    void update(OfficePdfConversion record);
}
