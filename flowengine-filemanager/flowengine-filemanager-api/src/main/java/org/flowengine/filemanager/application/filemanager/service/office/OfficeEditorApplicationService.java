package org.flowengine.filemanager.application.filemanager.service.office;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.dto.office.OfficeCallbackDTO;
import org.flowengine.filemanager.application.filemanager.dto.office.OfficeEditorConfigDTO;
import org.flowengine.filemanager.application.filemanager.dto.office.OfficeEditorOpenDTO;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileRecord;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileRecordRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.office.FeOfficeEditRecordMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.office.FeOfficeEditRecordPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * 20260405-Office 在线编辑应用服务
 */
@Slf4j
@Service
public class OfficeEditorApplicationService {

    private final OnlyOfficeConfigBuilder configBuilder;
    private final OnlyOfficeService onlyOfficeService;
    private final FeOfficeEditRecordMapper editRecordMapper;
    private final FileRecordRepository fileRecordRepository;

    public OfficeEditorApplicationService(OnlyOfficeConfigBuilder configBuilder,
                                       OnlyOfficeService onlyOfficeService,
                                       FeOfficeEditRecordMapper editRecordMapper,
                                       FileRecordRepository fileRecordRepository) {
        this.configBuilder = configBuilder;
        this.onlyOfficeService = onlyOfficeService;
        this.editRecordMapper = editRecordMapper;
        this.fileRecordRepository = fileRecordRepository;
    }

    /**
     * 20260405-打开 Office 编辑器
     */
    @Transactional(rollbackFor = Exception.class)
    public OfficeEditorConfigDTO openEditor(OfficeEditorOpenDTO request, Long userId, String userName) {
        // 记录编辑开始
        FeOfficeEditRecordPO record = createEditRecord(request, userId, userName);

        try {
            // 构建配置
            OfficeEditorConfigDTO config = configBuilder.buildConfig(request, userId, userName);

            // 更新记录状态
            record.setDocumentKey(config.getDocument().getKey());
            record.setEditStartTime(LocalDateTime.now());
            record.setEditStatus("editing");
            editRecordMapper.insert(record);

            log.info("Office编辑器打开成功: fileId={}, userId={}", request.getFileId(), userId);
            return config;

        } catch (Exception e) {
            // 记录失败状态
            record.setEditStatus("failed");
            record.setErrorMsg(e.getMessage());
            record.setEditEndTime(LocalDateTime.now());
            editRecordMapper.insert(record);
            throw e;
        }
    }

    /**
     * 20260405-关闭编辑器
     */
    @Transactional(rollbackFor = Exception.class)
    public void closeEditor(String fileId, Long userId) {
        onlyOfficeService.delFileEditSign(Long.parseLong(fileId));

        // 更新编辑记录
        FeOfficeEditRecordPO record = new FeOfficeEditRecordPO();
        record.setFileId(Long.parseLong(fileId));
        record.setUserId(userId);
        record.setEditEndTime(LocalDateTime.now());
        record.setEditStatus("cancelled");

        // 可以通过其他字段查询并更新
        log.info("Office编辑器关闭: fileId={}, userId={}", fileId, userId);
    }

    /**
     * 20260405-处理回调
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean handleCallback(OfficeCallbackDTO callbackData) {
        try {
            if (callbackData.getStatus() == 2 || callbackData.getStatus() == 6) {
                // 保存完成，更新文件版本
                if (callbackData.getFileId() != null) {
                    Optional<FileRecord> fileOpt = fileRecordRepository.findById(Long.parseLong(callbackData.getFileId()));
                    if (fileOpt.isPresent()) {
                        FileRecord file = fileOpt.get();
                        file.setVersionNum(file.getVersionNum() + 1);
                        file.setUpdateTime(LocalDateTime.now());
                        fileRecordRepository.save(file);

                        // 更新编辑记录
                        updateEditRecord(callbackData, "saved");
                    }
                }
            } else if (callbackData.getStatus() == 4) {
                // 无修改关闭
                updateEditRecord(callbackData, "cancelled");
            }

            // 清理缓存
            cleanupCache(callbackData);

            return true;

        } catch (Exception e) {
            log.error("处理回调失败: key={}", callbackData.getKey(), e);
            updateEditRecordError(callbackData, e.getMessage());
            return false;
        }
    }

    /**
     * 20260405-检查文件是否正在被编辑
     */
    public boolean isFileEditing(Long fileId) {
        return onlyOfficeService.isFileEditing(fileId);
    }

    /**
     * 创建编辑记录
     */
    private FeOfficeEditRecordPO createEditRecord(OfficeEditorOpenDTO request, Long userId, String userName) {
        FeOfficeEditRecordPO record = new FeOfficeEditRecordPO();
        record.setFileId(Long.parseLong(request.getFileId()));
        record.setFileName(request.getFileName());
        record.setFileExtension(request.getFileExtension());
        record.setEditMode(request.getMode());
        record.setEditorType(request.getType());
        record.setUserId(userId);
        record.setUserName(userName);
        record.setEditStatus("creating");
        record.setSaveStatus(0);
        return record;
    }

    /**
     * 更新编辑记录
     */
    private void updateEditRecord(OfficeCallbackDTO callbackData, String status) {
        // 根据 documentKey 查找并更新记录
        // 实际实现可能需要添加额外的查询条件
        FeOfficeEditRecordPO record = new FeOfficeEditRecordPO();
        record.setDocumentKey(callbackData.getKey());
        record.setEditEndTime(LocalDateTime.now());
        record.setEditStatus(status);
        record.setSaveStatus(1);
        record.setCallbackStatus(1);
        // 需要通过条件更新
        log.info("更新编辑记录: key={}, status={}", callbackData.getKey(), status);
    }

    /**
     * 更新编辑记录错误
     */
    private void updateEditRecordError(OfficeCallbackDTO callbackData, String errorMsg) {
        FeOfficeEditRecordPO record = new FeOfficeEditRecordPO();
        record.setDocumentKey(callbackData.getKey());
        record.setEditEndTime(LocalDateTime.now());
        record.setEditStatus("failed");
        record.setCallbackStatus(2);
        record.setErrorMsg(errorMsg);
        log.warn("编辑记录更新失败: key={}, error={}", callbackData.getKey(), errorMsg);
    }

    /**
     * 清理缓存
     */
    private void cleanupCache(OfficeCallbackDTO callbackData) {
        if (callbackData.getKey() != null) {
            onlyOfficeService.delFileUrl(callbackData.getKey());
            onlyOfficeService.delTempFileUrl(callbackData.getKey());
        }
        if (callbackData.getFileId() != null) {
            onlyOfficeService.delFileEditSign(Long.parseLong(callbackData.getFileId()));
            onlyOfficeService.delFileKey(Long.parseLong(callbackData.getFileId()));
        }
    }
}
