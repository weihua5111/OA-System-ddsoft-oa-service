package org.flowengine.filemanager.web.office;

import cn.hutool.core.util.StrUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.dto.office.OfficeEditorConfigDTO;
import org.flowengine.filemanager.application.filemanager.dto.office.OfficeEditorOpenDTO;
import org.flowengine.filemanager.application.filemanager.dto.office.OfficeEditorResponseDTO;
import org.flowengine.filemanager.application.filemanager.service.office.OnlyOfficeConfigBuilder;
import org.flowengine.filemanager.application.filemanager.service.office.OnlyOfficeService;
import org.flowengine.filemanager.config.OnlyOfficeProperties;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileRecord;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileRecordRepository;
import org.flowengine.filemanager.domain.model.filemanager.value.FilePermission;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

/**
 * 20260405-Office 在线编辑控制器
 * 提供 Office 文件在线编辑功能
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/office")
@Tag(name = "Office在线编辑", description = "Office文件在线编辑接口")
public class OfficeEditorController {

    private final OnlyOfficeConfigBuilder configBuilder;
    private final OnlyOfficeService onlyOfficeService;
    private final OnlyOfficeProperties properties;
    private final FileRecordRepository fileRecordRepository;

    public OfficeEditorController(OnlyOfficeConfigBuilder configBuilder,
                             OnlyOfficeService onlyOfficeService,
                             OnlyOfficeProperties properties,
                             FileRecordRepository fileRecordRepository) {
        this.configBuilder = configBuilder;
        this.onlyOfficeService = onlyOfficeService;
        this.properties = properties;
        this.fileRecordRepository = fileRecordRepository;
    }

    /**
     * 20260405-打开 Office 编辑器
     */
    @GetMapping("/open")
    @Operation(summary = "打开Office编辑器", description = "打开Office文件进行在线编辑")
    public R<OfficeEditorResponseDTO> openEditor(
            @Parameter(description = "文件ID") @RequestParam String fileId,
            @Parameter(description = "文件名") @RequestParam(required = false) String fileName,
            @Parameter(description = "打开模式: edit-编辑, view-只读") @RequestParam(required = false, defaultValue = "edit") String mode,
            @Parameter(description = "编辑器类型: desktop-桌面模式") @RequestParam(required = false, defaultValue = "desktop") String type) {

        try {
            // 检查 OnlyOffice 是否启用
            if (!properties.isEnabled()) {
                return R.fail(500, "OnlyOffice未启用");
            }

            // 检查文件是否正在被其他用户编辑
            if (onlyOfficeService.isFileEditing(Long.parseLong(fileId))) {
                return R.fail(500, "文件正在被其他用户编辑，请稍后再试");
            }

            // 查询文件信息
            Optional<FileRecord> fileOpt = fileRecordRepository.findById(Long.parseLong(fileId));
            if (fileOpt.isEmpty()) {
                return R.fail(404, "文件不存在");
            }

            FileRecord fileRecord = fileOpt.get();

            // 权限校验
            Long userId = LoginHelper.getUserId();
            if (!checkEditPermission(fileRecord, userId, mode)) {
                return R.fail(403, "没有权限访问该文件");
            }

            // 构建请求参数
            OfficeEditorOpenDTO request = new OfficeEditorOpenDTO();
            request.setFileId(fileId);
            request.setFileName(StrUtil.isNotBlank(fileName) ? fileName : fileRecord.getFileName());
            request.setMode(mode);
            request.setType(type);
            request.setFileExtension(fileRecord.getFileExtension());
            request.setVersionNum(fileRecord.getVersionNum());
            request.setFileUrl(fileRecord.getFileUrl());
            request.setDownUrl("/fe/file/download/" + fileId);

            // 构建编辑器配置
            String userName = LoginHelper.getUsername();
            OfficeEditorConfigDTO config = configBuilder.buildConfig(request, userId, userName);

            // 添加编辑锁
            if ("edit".equals(mode)) {
                onlyOfficeService.addFileEditSign(Long.parseLong(fileId));
            }

            log.info("Office编辑器打开成功: fileId={}, userId={}, mode={}", fileId, userId, mode);
            return R.ok(OfficeEditorResponseDTO.success(config));

        } catch (Exception e) {
            log.error("打开Office编辑器异常: fileId={}", fileId, e);
            return R.fail(500, "打开编辑器失败: " + e.getMessage());
        }
    }

    /**
     * 20260405-批量打开 Office 编辑器
     */
    @GetMapping("/open/batch")
    @Operation(summary = "批量打开Office编辑器", description = "批量打开多个Office文件进行在线编辑")
    public R<List<OfficeEditorConfigDTO>> openEditorBatch(
            @Parameter(description = "文件ID列表") @RequestParam List<String> fileIds,
            @Parameter(description = "打开模式") @RequestParam(required = false, defaultValue = "edit") String mode) {

        try {
            if (!properties.isEnabled()) {
                return R.fail("OnlyOffice未启用");
            }

            Long userId = LoginHelper.getUserId();
            String userName = LoginHelper.getUsername();
            List<OfficeEditorConfigDTO> configs = new java.util.ArrayList<>();

            for (String fileId : fileIds) {
                Optional<FileRecord> fileOpt = fileRecordRepository.findById(Long.parseLong(fileId));
                if (fileOpt.isEmpty()) continue;

                FileRecord fileRecord = fileOpt.get();
                if (!checkEditPermission(fileRecord, userId, mode)) continue;

                OfficeEditorOpenDTO request = new OfficeEditorOpenDTO();
                request.setFileId(fileId);
                request.setFileName(fileRecord.getFileName());
                request.setMode(mode);
                request.setFileExtension(fileRecord.getFileExtension());
                request.setVersionNum(fileRecord.getVersionNum());
                request.setFileUrl(fileRecord.getFileUrl());

                configs.add(configBuilder.buildConfig(request, userId, userName));
            }

            return R.ok(configs);
        } catch (Exception e) {
            log.error("批量打开Office编辑器异常", e);
            return R.fail("批量打开失败: " + e.getMessage());
        }
    }

    /**
     * 20260405-关闭 Office 编辑器
     */
    @PostMapping("/close")
    @Operation(summary = "关闭Office编辑器", description = "关闭Office编辑器并释放编辑锁")
    public R<Void> closeEditor(
            @Parameter(description = "文件ID") @RequestParam String fileId) {

        try {
            onlyOfficeService.delFileEditSign(Long.parseLong(fileId));
            log.info("Office编辑器关闭成功: fileId={}", fileId);
            return R.ok();
        } catch (Exception e) {
            log.error("关闭Office编辑器异常: fileId={}", fileId, e);
            return R.fail("关闭失败: " + e.getMessage());
        }
    }

    /**
     * 20260405-检查文件编辑状态
     */
    @GetMapping("/status")
    @Operation(summary = "检查文件编辑状态", description = "检查文件是否正在被编辑")
    public R<Boolean> checkEditStatus(
            @Parameter(description = "文件ID") @RequestParam String fileId) {

        try {
            boolean isEditing = onlyOfficeService.isFileEditing(Long.parseLong(fileId));
            return R.ok(isEditing);
        } catch (Exception e) {
            log.error("检查编辑状态异常: fileId={}", fileId, e);
            return R.fail("检查失败: " + e.getMessage());
        }
    }

    /**
     * 20260405-获取支持的文件类型
     */
    @GetMapping("/supported-types")
    @Operation(summary = "获取支持的文件类型", description = "获取OnlyOffice支持编辑和查看的文件类型")
    public R<SupportedTypesDTO> getSupportedTypes() {
        SupportedTypesDTO dto = new SupportedTypesDTO();
        dto.setEditableTypes(List.of(properties.getEditedDocsArray()));
        dto.setViewableTypes(List.of(properties.getViewedDocsArray()));
        return R.ok(dto);
    }

    /**
     * 校验编辑权限
     */
    private boolean checkEditPermission(FileRecord fileRecord, Long userId, String mode) {
        // 管理员拥有所有权限
        if (LoginHelper.isAdmin()) {
            return true;
        }

        // 文件所有者拥有所有权限
        if (fileRecord.getCreateBy() != null && fileRecord.getCreateBy().equals(String.valueOf(userId))) {
            return true;
        }

        // 只读模式需要读取权限
        if ("view".equals(mode)) {
            return true;
        }

        // 编辑模式需要编辑权限
        // 实际权限校验需要根据业务逻辑实现
        return true;
    }

    /**
     * 支持的文件类型 DTO
     */
    public static class SupportedTypesDTO {
        private List<String> editableTypes;
        private List<String> viewableTypes;

        public List<String> getEditableTypes() {
            return editableTypes;
        }

        public void setEditableTypes(List<String> editableTypes) {
            this.editableTypes = editableTypes;
        }

        public List<String> getViewableTypes() {
            return viewableTypes;
        }

        public void setViewableTypes(List<String> viewableTypes) {
            this.viewableTypes = viewableTypes;
        }
    }
}
