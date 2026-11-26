package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.pm.application.PmMemberApplicationService;
import org.flowengine.pm.domain.model.config.PmConfigModel;
import org.flowengine.pm.domain.model.entity.PmMember;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 项目成员接口（20261127-chenweihua，契约 05 §4）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/member")
public class PmMemberController {

    private final PmMemberApplicationService memberService;

    @SaCheckPermission("pm:member:query")
    @GetMapping("/list")
    public R<List<PmMember>> list(@RequestParam String projectId) {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            return R.fail("项目ID格式错误");
        }
        return R.ok(memberService.list(pid));
    }

    @SaCheckPermission("pm:member:query")
    @GetMapping("/roles")
    public R<List<PmConfigModel.Role>> roles(@RequestParam String projectId) {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            return R.fail("项目ID格式错误");
        }
        return R.ok(memberService.roles(pid));
    }

    /** MemberAddCmd：批量加入结果（含跳过明细）经 msg 回报，data 保持 Void */
    @SaCheckPermission("pm:member:add")
    @PostMapping
    public R<Void> add(@RequestBody Map<String, Object> cmd) {
        Long pid = PmIds.parse(cmd.get("projectId") == null ? null : String.valueOf(cmd.get("projectId")));
        if (pid == null) {
            return R.fail("项目ID不能为空");
        }
        List<Long> userIds = new ArrayList<>();
        if (cmd.get("userIds") instanceof List<?> raw) {
            for (Object o : raw) {
                Long uid = PmIds.parse(o == null ? null : String.valueOf(o));
                if (uid != null) {
                    userIds.add(uid);
                }
            }
        }
        Integer allocation = cmd.get("allocation") == null ? null : Integer.valueOf(String.valueOf(cmd.get("allocation")));
        String roleCode = cmd.get("roleCode") == null ? null : String.valueOf(cmd.get("roleCode"));
        return R.okMsg(memberService.add(pid, userIds, roleCode, allocation));
    }

    /** MemberRoleCmd：id + roleCode?/allocation? */
    @SaCheckPermission("pm:member:edit")
    @PutMapping("/role")
    public R<Void> role(@RequestBody Map<String, Object> cmd) {
        Long id = PmIds.parse(cmd.get("id") == null ? null : String.valueOf(cmd.get("id")));
        if (id == null) {
            return R.fail("ID不能为空");
        }
        Integer allocation = cmd.get("allocation") == null ? null : Integer.valueOf(String.valueOf(cmd.get("allocation")));
        String roleCode = cmd.get("roleCode") == null ? null : String.valueOf(cmd.get("roleCode"));
        memberService.updateRole(id, roleCode, allocation);
        return R.ok();
    }

    @SaCheckPermission("pm:member:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要移除的成员");
        }
        memberService.remove(idList);
        return R.ok();
    }
}