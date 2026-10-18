package org.flowengine.formtabledocument.web.formtabledocument;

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

/**
 * 20260329-陈伟华-表格文档控制器
 * <p>
 * 遵循 DDD 架构约束束
 * - Controller 只负责接收 HTTP 请求、调用 AppService、返回结果
 * - 不直接注入 Domain Repository 或直接操作 PO
 * - 所有请求响应使用 DTO/VO 对象
 * </p>
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/formtable")
public class FormTableController {

    private final FormTableDocAppService formTableAppService;

    // ==================== 文档管理 ====================

    /**
     * 20260329-陈伟华-查询所有文档列表
     */
    @GetMapping("/document/list")
    public R<List<Map<String, Object>>> getDocumentList() {
        try {
            var list = formTableAppService.findAllDocuments();
            return R.ok(list);
        } catch (Exception e) {
            log.error("查询文档列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260329-陈伟华-获取文档详情
     */
    @GetMapping("/document/detail/{docId}")
    public R<FormTableDocDetailVO> getDocumentDetail(@PathVariable Long docId) {
        try {
            var detail = formTableAppService.getDocumentDetail(docId);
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
     * 20260329-陈伟华-保存文档(创建或更新)
     */
    @PostMapping("/document/save")
    public R<Long> saveDocument(@RequestBody Map<String, Object> params) {
        try {
            String userId = LoginHelper.getUserId().toString();

            FormTableDocSaveDTO dto = new FormTableDocSaveDTO();
            dto.setDocName((String) params.get("docName"));
            dto.setDocType((String) params.get("docType"));
            if (params.get("docId") != null) {
                dto.setDocId(Long.parseLong(params.get("docId").toString()));
            }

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

            var id = formTableAppService.saveDocument(dto, userId);
            return R.ok(id);
        } catch (Exception e) {
            log.error("保存文档失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 20260329-陈伟华-删除文档
     */
    @PostMapping("/document/delete/{docId}")
    public R<Void> deleteDocument(@PathVariable Long docId) {
        try {
            // R2-F-19：删除需编辑权限/owner/管理员（服务层判定）
            String userId = LoginHelper.getUserId().toString();
            boolean result = formTableAppService.deleteDocument(docId, userId);
            return result ? R.ok() : R.fail("删除失败");
        } catch (Exception e) {
            log.error("删除文档失败 docId={}", docId, e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 20260329-陈伟华-更新文档名称
     */
    @PostMapping("/document/updateName")
    public R<Void> updateDocumentName(@RequestBody Map<String, Object> params) {
        try {
            String userId = LoginHelper.getUserId().toString();
            Long docId = Long.parseLong(params.get("docId").toString());
            String docName = (String) params.get("docName");
            boolean result = formTableAppService.updateDocumentName(docId, docName, userId);
            return result ? R.ok() : R.fail("更新失败");
        } catch (Exception e) {
            log.error("更新文档名称失败", e);
            return R.fail("更新失败: " + e.getMessage());
        }
    }

    // ==================== 文档内容管理 ====================

    /**
     * 20260329-陈伟华-获取文档内容
     */
    @GetMapping("/content/{docId}")
    public R<Map<String, Object>> getDocumentContent(@PathVariable Long docId) {
        try {
            String userId = LoginHelper.getUserId().toString();
            var content = formTableAppService.getDocumentContent(docId, userId);
            return R.ok(Map.of(
                    "docId", content.getDocId(),
                    "content", content.getContent(),
                    "createTime", content.getCreateTime(),
                    "updateTime", content.getUpdateTime()
            ));
        } catch (Exception e) {
            log.error("获取文档内容失败 docId={}", docId, e);
            return R.fail("获取失败: " + e.getMessage());
        }
    }

    /**
     * 20260329-陈伟华-保存文档内容
     */
    @PostMapping("/content/save/{docId}")
    public R<Void> saveDocumentContent(
            @PathVariable Long docId,
            @RequestBody Map<String, Object> params) {
        try {
            String userId = LoginHelper.getUserId().toString();
            String content = (String) params.get("content");
            boolean result = formTableAppService.saveDocumentContent(docId, content, userId);
            return result ? R.ok() : R.fail("保存失败");
        } catch (Exception e) {
            log.error("保存文档内容失败 docId={}", docId, e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    // ==================== 权限管理 ====================

    /**
     * 20260329-陈伟华-获取我的文档权限列表
     */
    @GetMapping("/permission/my")
    public R<List<Map<String, Object>>> getMyPermissions() {
        try {
            String userId = LoginHelper.getUserId().toString();
            var list = formTableAppService.findUserDocumentPermissions(userId);
            return R.ok(list);
        } catch (Exception e) {
            log.error("获取权限列表失败", e);
            return R.fail("获取失败: " + e.getMessage());
        }
    }

    /**
     * 20260329-陈伟华-校验编辑权限
     */
    @GetMapping("/permission/checkEdit/{docId}")
    public R<Boolean> checkEditPermission(@PathVariable Long docId) {
        try {
            String userId = LoginHelper.getUserId().toString();
            boolean hasPermission = formTableAppService.hasEditPermission(docId, userId);
            return R.ok(hasPermission);
        } catch (Exception e) {
            log.error("校验编辑权限失败 docId={}", docId, e);
            return R.fail("校验失败: " + e.getMessage());
        }
    }

    /**
     * 20260329-陈伟华-校验只读权限
     */
    @GetMapping("/permission/checkRead/{docId}")
    public R<Boolean> checkReadPermission(@PathVariable Long docId) {
        try {
            String userId = LoginHelper.getUserId().toString();
            boolean hasPermission = formTableAppService.hasReadPermission(docId, userId);
            return R.ok(hasPermission);
        } catch (Exception e) {
            log.error("校验只读权限失败 docId={}", docId, e);
            return R.fail("校验失败: " + e.getMessage());
        }
    }
}
