package org.flowengine.formtabledocument.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.formtabledocument.application.formtabledocument.dto.FormTableDocDetailVO;
import org.flowengine.formtabledocument.application.formtabledocument.dto.FormTableDocSaveDTO;
import org.flowengine.formtabledocument.application.formtabledocument.dto.FormTableUserPermissionDTO;
import org.flowengine.formtabledocument.application.formtabledocument.service.FormTableDocAppService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 表格文档控制器
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/form-table-document")
@SaCheckLogin
public class FormTableDocumentController {

    private final FormTableDocAppService formTableDocAppService;

    /**
     * 查询文档列表
     */
    @GetMapping("/list")
    public R<List<Map<String, Object>>> getDocumentList() {
        try {
            var list = formTableDocAppService.findAllDocuments();
            return R.ok(list);
        } catch (Exception e) {
            log.error("查询文档列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 获取文档详情
     */
    @GetMapping("/{docId}")
    public R<FormTableDocDetailVO> getDocumentDetail(@PathVariable Long docId) {
        try {
            var detail = formTableDocAppService.getDocumentDetail(docId);
            if (detail == null) {
                return R.fail("文档不存在");
            }
            return R.ok(detail);
        } catch (Exception e) {
            log.error("获取文档详情失败 docId={}", docId, e);
            return R.fail("获取失败: " + e.getMessage());
        }
    }

    /**
     * 创建文档
     */
    @PostMapping
    public R<Long> createDocument(@RequestBody Map<String, Object> params) {
        try {
            String userId = LoginHelper.getUserId().toString();

            FormTableDocSaveDTO dto = new FormTableDocSaveDTO();
            dto.setDocName((String) params.get("docName"));
            dto.setDocType((String) params.get("docType"));

            var id = formTableDocAppService.saveDocument(dto, userId);
            return R.ok(id);
        } catch (Exception e) {
            log.error("创建文档失败", e);
            return R.fail("创建失败: " + e.getMessage());
        }
    }

    /**
     * 更新文档
     */
    @PutMapping("/{docId}")
    public R<Long> updateDocument(@PathVariable Long docId, @RequestBody Map<String, Object> params) {
        try {
            String userId = LoginHelper.getUserId().toString();

            FormTableDocSaveDTO dto = new FormTableDocSaveDTO();
            dto.setDocId(docId);
            dto.setDocName((String) params.get("docName"));
            dto.setDocType((String) params.get("docType"));

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> permissionsData = (List<Map<String, Object>>) params.get("permissions");
            if (permissionsData != null && !permissionsData.isEmpty()) {
                List<FormTableUserPermissionDTO> permissions = permissionsData.stream().map(p -> {
                    FormTableUserPermissionDTO perm = new FormTableUserPermissionDTO();
                    perm.setUserId((String) p.get("userId"));
                    perm.setEditPermission((String) p.get("editPermission"));
                    perm.setReadPermission((String) p.get("readPermission"));
                    return perm;
                }).toList();
                dto.setPermissions(permissions);
            }

            var id = formTableDocAppService.saveDocument(dto, userId);
            return R.ok(id);
        } catch (Exception e) {
            log.error("更新文档失败 docId={}", docId, e);
            return R.fail("更新失败: " + e.getMessage());
        }
    }

    /**
     * 删除文档
     */
    @DeleteMapping("/{docId}")
    public R<Void> deleteDocument(@PathVariable Long docId) {
        try {
            // R2-F-19：删除需编辑权限/owner/管理员（服务层判定）
            String userId = LoginHelper.getUserId().toString();
            boolean result = formTableDocAppService.deleteDocument(docId, userId);
            return result ? R.ok() : R.fail("删除失败");
        } catch (Exception e) {
            log.error("删除文档失败 docId={}", docId, e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 导出文档
     */
    @GetMapping("/export/{docId}")
    public R<byte[]> exportDocument(@PathVariable Long docId) {
        try {
            // R2-F-19：导出需只读权限/owner/管理员（服务层判定）
            String userId = LoginHelper.getUserId().toString();
            var exportData = formTableDocAppService.exportDocument(docId, userId);
            return R.ok(exportData);
        } catch (Exception e) {
            log.error("导出文档失败 docId={}", docId, e);
            return R.fail("导出失败: " + e.getMessage());
        }
    }

    /**
     * 分享文档
     */
    @PostMapping("/{docId}/share")
    public R<Map<String, Object>> shareDocument(@PathVariable Long docId) {
        try {
            // R2-F-19：分享需编辑权限/owner/管理员（服务层判定）
            String userId = LoginHelper.getUserId().toString();
            var shareResult = formTableDocAppService.shareDocument(docId, userId);
            return R.ok(shareResult);
        } catch (Exception e) {
            log.error("分享文档失败 docId={}", docId, e);
            return R.fail("分享失败: " + e.getMessage());
        }
    }
}
