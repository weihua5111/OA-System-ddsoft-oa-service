package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.OfficeEditRecord;

/**
 * 编辑记录仓储接口（domain 端口）。
 *
 * <p>application 层只通过该端口写入编辑记录，不直接依赖 infrastructure 的 Mapper / PO。</p>
 */
public interface OfficeEditRecordRepository {

    /** 写入一条编辑记录（创建、成功、失败各阶段共用） */
    void insert(OfficeEditRecord record);
}
