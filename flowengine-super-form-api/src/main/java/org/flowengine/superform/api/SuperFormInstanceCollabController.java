package org.flowengine.superform.api;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.superform.application.SuperFormCollaborationService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 超级表单实例协作 REST 接口（分享 / 负责人与协作人 / 操作日志 / 评论）
 * <p>
 * 新增协作接口。
 * 与实例本身的增删改查（SuperFormInstanceController）分开，
 * 便于按业务语义划权限，也避免把那个控制器撑得过长。
 * <p>
 * ID 安全：路径参数统一用 String 接收再转 Long——雪花 ID 用 Number 必然丢失精度。
 * 权限：暂未挂 @SaCheckPermission，协作权限由 SuperFormCollaborationService 按
 * 「创建人 / 负责人 / 协作人 / 被分享人」判定。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/superform/instance")
@SaCheckLogin
public class SuperFormInstanceCollabController {

    private final SuperFormCollaborationService collaborationService;

    /* ===================== 分享 ===================== */

    /** 分享记录列表 */
    @GetMapping("/{id}/shares")
    public R<List<Map<String, Object>>> shares(@PathVariable String id) {
        Long instanceId = parseId(id);
        if (instanceId == null) {
            return R.fail("实例ID格式错误");
        }
        return R.ok(collaborationService.shares(instanceId));
    }

    /** 分享实例给指定人员 */
    @PostMapping("/{id}/shares")
    public R<Void> share(@PathVariable String id, @RequestBody Map<String, Object> body) {
        Long instanceId = parseId(id);
        if (instanceId == null) {
            return R.fail("实例ID格式错误");
        }
        @SuppressWarnings("unchecked")
        List<String> userIds = (List<String>) body.get("userIds");
        collaborationService.share(instanceId, userIds);
        return R.ok();
    }

    /** 取消分享 */
    @DeleteMapping("/{id}/shares/{userId}")
    public R<Void> unshare(@PathVariable String id, @PathVariable String userId) {
        Long instanceId = parseId(id);
        if (instanceId == null) {
            return R.fail("实例ID格式错误");
        }
        collaborationService.unshare(instanceId, userId);
        return R.ok();
    }

    /* ===================== 负责人 / 协作人 ===================== */

    /** 更新负责人与协作人 */
    @PutMapping("/{id}/members")
    public R<Void> updateMembers(@PathVariable String id, @RequestBody Map<String, Object> body) {
        Long instanceId = parseId(id);
        if (instanceId == null) {
            return R.fail("实例ID格式错误");
        }
        String ownerId = body.get("ownerId") == null ? null : String.valueOf(body.get("ownerId"));
        @SuppressWarnings("unchecked")
        List<String> collaboratorIds = (List<String>) body.get("collaboratorIds");
        collaborationService.updateMembers(instanceId, ownerId, collaboratorIds);
        return R.ok();
    }

    /* ===================== 操作日志 ===================== */

    /** 操作日志分页 */
    @GetMapping("/{id}/logs")
    public R<Map<String, Object>> logs(@PathVariable String id,
                                       @RequestParam(defaultValue = "1") Integer pageNum,
                                       @RequestParam(defaultValue = "20") Integer pageSize) {
        Long instanceId = parseId(id);
        if (instanceId == null) {
            return R.fail("实例ID格式错误");
        }
        return R.ok(collaborationService.logs(instanceId, pageNum, pageSize));
    }

    /**
     * 记一条操作日志
     * <p>
     * 业务页签的数据写在各业务域的表里，超级表单域拿不到变更事件，
     * 所以由前端在操作成功后回调这个接口补记一条日志。
     */
    @PostMapping("/{id}/logs")
    public R<Void> createLog(@PathVariable String id, @RequestBody Map<String, Object> body) {
        Long instanceId = parseId(id);
        if (instanceId == null) {
            return R.fail("实例ID格式错误");
        }
        collaborationService.writeLog(instanceId,
                str(body.get("action")),
                str(body.get("targetType")),
                str(body.get("targetId")),
                str(body.get("targetName")),
                str(body.get("detail")));
        return R.ok();
    }

    /* ===================== 评论 ===================== */

    /** 评论列表 */
    @GetMapping("/{id}/comments")
    public R<List<Map<String, Object>>> comments(@PathVariable String id) {
        Long instanceId = parseId(id);
        if (instanceId == null) {
            return R.fail("实例ID格式错误");
        }
        return R.ok(collaborationService.comments(instanceId));
    }

    /** 发表评论 */
    @PostMapping("/{id}/comments")
    public R<Map<String, Object>> createComment(@PathVariable String id, @RequestBody Map<String, Object> body) {
        Long instanceId = parseId(id);
        if (instanceId == null) {
            return R.fail("实例ID格式错误");
        }
        @SuppressWarnings("unchecked")
        List<String> mentionIds = (List<String>) body.get("mentionIds");
        @SuppressWarnings("unchecked")
        List<String> mentionNames = (List<String>) body.get("mentionNames");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> attachments = (List<Map<String, Object>>) body.get("attachments");
        return R.ok(collaborationService.createComment(instanceId, str(body.get("content")),
                mentionIds, mentionNames, attachments, str(body.get("tag"))));
    }

    /** 删除评论（只能删自己的） */
    @DeleteMapping("/{id}/comments/{commentId}")
    public R<Void> deleteComment(@PathVariable String id, @PathVariable String commentId) {
        Long instanceId = parseId(id);
        if (instanceId == null) {
            return R.fail("实例ID格式错误");
        }
        Long id2 = parseId(commentId);
        if (id2 == null) {
            return R.fail("评论ID格式错误");
        }
        collaborationService.deleteComment(instanceId, id2);
        return R.ok();
    }

    /* ===================== 工具方法 ===================== */

    /** 安全解析单个 String ID 为 Long */
    private Long parseId(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(id.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 取字符串值（null 安全） */
    private String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
