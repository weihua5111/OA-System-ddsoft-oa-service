package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.result.R;
import org.flowengine.application.im.dto.GroupQuickAppCommand;
import org.flowengine.application.im.dto.GroupQuickAppDTO;
import org.flowengine.application.im.service.ImGroupQuickAppService;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 群应用管理Controller
 *
 * <p>20261016-chenweihua：补上类级 {@code @SaCheckLogin}。IM 其余 Controller 均已加，
 * 本类此前只依赖全局拦截器，属于遗漏；同时把 {@code String.valueOf(getCurrentUserId())}
 * 换成带校验的取法——原写法在取不到登录用户时会得到字符串 {@code "null"} 并写进
 * {@code create_by}/{@code update_by}，留下一条归属为 "null" 的脏数据。</p>
 *
 * @author 陈伟华
 */
@SaCheckLogin
@RestController
@RequestMapping("/fe/im/group/app")
@RequiredArgsConstructor
public class ImGroupQuickAppController {

    private final ImGroupQuickAppService quickAppService;
    private final ImSecurityUtil securityUtil;

    /**
     * 取当前登录用户 ID；取不到直接抛 {@link NotLoginException}（映射 401），
     * 避免把字符串 "null" 当成用户 ID 落库。
     */
    private String currentUserId() {
        Long userId = securityUtil.getCurrentUserId();
        if (userId == null) {
            throw new NotLoginException("未登录", StpUtil.getLoginType(), NotLoginException.NOT_TOKEN);
        }
        return String.valueOf(userId);
    }

    @GetMapping("/list")
    public R<List<GroupQuickAppDTO>> list(@RequestParam String groupId) {
        return R.ok(quickAppService.getGroupQuickApps(groupId));
    }

    @PostMapping("/create")
    public R<GroupQuickAppDTO> create(@RequestBody GroupQuickAppCommand command) {
        return R.ok(quickAppService.createQuickApp(command, currentUserId()));
    }

    @PutMapping("/update/{quickAppId}")
    public R<GroupQuickAppDTO> update(@PathVariable String quickAppId, @RequestBody GroupQuickAppCommand command) {
        return R.ok(quickAppService.updateQuickApp(quickAppId, command, currentUserId()));
    }

    @DeleteMapping("/delete/{quickAppId}")
    public R<String> delete(@PathVariable String quickAppId) {
        quickAppService.deleteQuickApp(quickAppId, currentUserId());
        return R.ok("删除成功");
    }

    @PostMapping("/toggle/{quickAppId}")
    public R<GroupQuickAppDTO> toggle(@PathVariable String quickAppId, @RequestParam boolean enabled) {
        return R.ok(quickAppService.toggleQuickApp(quickAppId, enabled, currentUserId()));
    }

    @PostMapping("/reorder")
    public R<String> reorder(@RequestParam String groupId, @RequestBody List<String> quickAppIds) {
        quickAppService.updateDisplayOrder(groupId, quickAppIds, currentUserId());
        return R.ok("success");
    }
}
