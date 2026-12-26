package org.flowengine.system.controller.system;

import java.util.List;
import java.util.Map;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.AiTeamSpaceActionPort;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 团队空间与模板分享协作入口。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/ai/team-space")
public class AiTeamSpaceController {

    private final AiTeamSpaceActionPort port;

    @SaCheckPermission("system:config:list")
    @GetMapping("/spaces")
    public R<List<Map<String, Object>>> spaces() {
        return R.ok(port.spaces());
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/spaces")
    public R<Map<String, Object>> createSpace(@RequestBody Map<String, Object> body) {
        return R.ok(port.createSpace(body));
    }

    @SaCheckPermission("system:config:edit")
    @PutMapping("/spaces/{id}")
    public R<Map<String, Object>> updateSpace(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return R.ok(port.updateSpace(id, body));
    }

    @SaCheckPermission("system:config:edit")
    @DeleteMapping("/spaces/{id}")
    public R<Void> deleteSpace(@PathVariable Long id) {
        port.deleteSpace(id);
        return R.ok();
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/spaces/{id}/members")
    public R<List<Map<String, Object>>> members(@PathVariable Long id) {
        return R.ok(port.members(id));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/spaces/{id}/members")
    public R<Map<String, Object>> addMember(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return R.ok(port.addMember(id, body));
    }

    @SaCheckPermission("system:config:edit")
    @DeleteMapping("/spaces/{id}/members/{userId}")
    public R<Void> removeMember(@PathVariable Long id, @PathVariable Long userId) {
        port.removeMember(id, userId);
        return R.ok();
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/spaces/{id}/templates")
    public R<List<Map<String, Object>>> templates(@PathVariable Long id,
                                                  @RequestParam(required = false) String category) {
        return R.ok(port.templates(id, category));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/spaces/{id}/templates")
    public R<Map<String, Object>> createTemplate(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return R.ok(port.createTemplate(id, body));
    }

    @SaCheckPermission("system:config:edit")
    @PutMapping("/templates/{id}")
    public R<Map<String, Object>> updateTemplate(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return R.ok(port.updateTemplate(id, body));
    }

    @SaCheckPermission("system:config:edit")
    @DeleteMapping("/templates/{id}")
    public R<Void> deleteTemplate(@PathVariable Long id) {
        port.deleteTemplate(id);
        return R.ok();
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/templates/{id}/publish")
    public R<Map<String, Object>> publishTemplate(@PathVariable Long id) {
        return R.ok(port.publishTemplate(id));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/templates/{id}/archive")
    public R<Map<String, Object>> archiveTemplate(@PathVariable Long id) {
        return R.ok(port.archiveTemplate(id));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/templates/{id}/share")
    public R<Map<String, Object>> shareTemplate(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return R.ok(port.shareTemplate(id, body));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/templates/{id}/revoke")
    public R<Map<String, Object>> revokeShare(@PathVariable Long id) {
        return R.ok(port.revokeShare(id));
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/shared/{token}")
    public R<Map<String, Object>> resolveShared(@PathVariable String token) {
        return R.ok(port.resolveShared(token));
    }

    @SaCheckPermission("system:config:edit")
    @PostMapping("/shared/{token}/copy")
    public R<Map<String, Object>> copyToSpace(@PathVariable String token, @RequestBody Map<String, Object> body) {
        Long targetSpaceId = body.get("targetSpaceId") == null ? null
                : Long.valueOf(String.valueOf(body.get("targetSpaceId")));
        return R.ok(port.copyToSpace(token, targetSpaceId));
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/market")
    public R<List<Map<String, Object>>> market(@RequestParam(required = false) String category,
                                               @RequestParam(required = false) String keyword) {
        return R.ok(port.market(category, keyword));
    }
}
