package org.flowengine.form.infrastructure.repository.formdata;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.form.domain.model.formdata.TableSyncStatus;
import org.flowengine.form.domain.repository.formdata.TableSyncStatusStorePort;
import org.flowengine.form.infrastructure.persistence.po.FrmTableSyncStatusPO;
import org.flowengine.form.infrastructure.mapper.FrmTableSyncStatusMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * TableSyncStatus 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class TableSyncStatusStorePortImpl implements TableSyncStatusStorePort {

    private final FrmTableSyncStatusMapper mapper;

    @Override
    public TableSyncStatus create() { return new FrmTableSyncStatusPO(); }

    @Override
    public int upsert(TableSyncStatus entity) {
        return mapper.upsert((FrmTableSyncStatusPO) entity);
    }

    @Override
    public int updateStatus(String formKey, Integer formVersion, String status,
                            String tableName, String errorMessage) {
        return mapper.updateStatus(formKey, formVersion, status, tableName, errorMessage);
    }

    @Override
    public int markSuccess(String formKey, Integer formVersion, String tableName,
                           Integer totalFields, Integer addedFields, Integer retiredFields,
                           Integer totalColumns, Long recordCount) {
        return mapper.markSuccess(formKey, formVersion, tableName, totalFields,
                addedFields, retiredFields, totalColumns, recordCount);
    }

    @Override
    public TableSyncStatus selectByKeyAndVersion(String formKey, Integer formVersion) {
        return mapper.selectByKeyAndVersion(formKey, formVersion);
    }

    @Override
    public List<TableSyncStatus> selectBatch(List<String> formKeys, Integer formVersion) {
        return (List<TableSyncStatus>) (List<?>) mapper.selectBatch(formKeys, formVersion);
    }
}
