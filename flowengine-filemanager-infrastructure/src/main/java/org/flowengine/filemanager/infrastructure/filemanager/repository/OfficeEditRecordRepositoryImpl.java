package org.flowengine.filemanager.infrastructure.filemanager.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.OfficeEditRecord;
import org.flowengine.filemanager.domain.model.filemanager.repository.OfficeEditRecordRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.office.FeOfficeEditRecordMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.office.FeOfficeEditRecordPO;
import org.springframework.stereotype.Repository;

/**
 * 编辑记录仓储实现。
 *
 * <p>从 application 层迁入的 Mapper/PO 访问逻辑；领域模型到 PO 的字段复制逐项对应，
 * 其余字段保持 PO 默认值，与原实现完全一致。</p>
 */
@Repository
@RequiredArgsConstructor
public class OfficeEditRecordRepositoryImpl implements OfficeEditRecordRepository {

    private final FeOfficeEditRecordMapper editRecordMapper;

    @Override
    public void insert(OfficeEditRecord record) {
        FeOfficeEditRecordPO po = new FeOfficeEditRecordPO();
        po.setFileId(record.getFileId());
        po.setFileName(record.getFileName());
        po.setFileExtension(record.getFileExtension());
        po.setDocumentKey(record.getDocumentKey());
        po.setEditMode(record.getEditMode());
        po.setEditorType(record.getEditorType());
        po.setEditStartTime(record.getEditStartTime());
        po.setEditEndTime(record.getEditEndTime());
        po.setUserId(record.getUserId());
        po.setUserName(record.getUserName());
        po.setEditStatus(record.getEditStatus());
        po.setSaveStatus(record.getSaveStatus());
        po.setCallbackStatus(record.getCallbackStatus());
        po.setErrorMsg(record.getErrorMsg());
        editRecordMapper.insert(po);
    }
}
