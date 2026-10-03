package org.flowengine.application.im.web;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.application.im.dto.GroupQuickAppCommand;
import org.flowengine.application.im.dto.GroupQuickAppDTO;
import org.flowengine.application.im.service.ImGroupQuickAppService;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import org.springframework.validation.annotation.Validated;

/**
 * 群应用管理Controller
 * @author 陈伟华
 */
@RestController
@RequestMapping("/fe/im/group/app")
@RequiredArgsConstructor
public class ImGroupQuickAppController {

    private final ImGroupQuickAppService quickAppService;
    private final ImSecurityUtil securityUtil;

    @GetMapping("/list")
    public R<List<GroupQuickAppDTO>> list(@RequestParam String groupId) {
        return R.ok(quickAppService.getGroupQuickApps(groupId));
    }

    @PostMapping("/create")
    public R<GroupQuickAppDTO> create(@Validated @RequestBody GroupQuickAppCommand command) {
        String userId = String.valueOf(securityUtil.getCurrentUserId());
        return R.ok(quickAppService.createQuickApp(command, userId));
    }

    @PutMapping("/update/{quickAppId}")
    public R<GroupQuickAppDTO> update(@PathVariable String quickAppId, @Validated @RequestBody GroupQuickAppCommand command) {
        String userId = String.valueOf(securityUtil.getCurrentUserId());
        return R.ok(quickAppService.updateQuickApp(quickAppId, command, userId));
    }

    @DeleteMapping("/delete/{quickAppId}")
    public R<String> delete(@PathVariable String quickAppId) {
        String userId = String.valueOf(securityUtil.getCurrentUserId());
        quickAppService.deleteQuickApp(quickAppId, userId);
        return R.ok("删除成功");
    }

    @PostMapping("/toggle/{quickAppId}")
    public R<GroupQuickAppDTO> toggle(@PathVariable String quickAppId, @RequestParam boolean enabled) {
        String userId = String.valueOf(securityUtil.getCurrentUserId());
        return R.ok(quickAppService.toggleQuickApp(quickAppId, enabled, userId));
    }

    @PostMapping("/reorder")
    public R<String> reorder(@RequestParam String groupId, @RequestBody List<String> quickAppIds) {
        String userId = String.valueOf(securityUtil.getCurrentUserId());
        quickAppService.updateDisplayOrder(groupId, quickAppIds, userId);
        return R.ok("success");
    }
}
