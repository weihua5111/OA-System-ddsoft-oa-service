package org.flowengine.form.domain.repository.formdata;

import org.flowengine.form.domain.model.formdata.TableSyncStatus;

import java.util.List;

/**
 * 物理表同步状态仓储端口。
 */
public interface TableSyncStatusStorePort {

    TableSyncStatus create();

    int upsert(TableSyncStatus entity);

    int updateStatus(String formKey, Integer formVersion, String status,
                     String tableName, String errorMessage);

    int markSuccess(String formKey, Integer formVersion, String tableName,
                    Integer totalFields, Integer addedFields, Integer retiredFields,
                    Integer totalColumns, Long recordCount);

    TableSyncStatus selectByKeyAndVersion(String formKey, Integer formVersion);

    List<TableSyncStatus> selectBatch(List<String> formKeys, Integer formVersion);
}
