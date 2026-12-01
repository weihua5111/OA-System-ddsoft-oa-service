package org.flowengine.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.home.application.home.service.UserSelectorDesignService;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Design user selector controller - Compatible with srjeeping frontend.
 *
 * 依赖：UserSelectorDesignService（应用层，常用/收藏以数据库为准）。
 * 被依赖：views/design/components/UserSelector/index.vue、IM 联系人面板。
 * 约束：只做参数接收、转发、组装返回；业务规则与数据访问全部在应用层；
 *       PII 脱敏依登录身份在本层处理，不向领域层扩散。
 */
@Slf4j
@RequiredArgsConstructor
@Tag(description = "SysUserSelectorController", name = "Design User Selector API")
@RestController
@RequestMapping("/admin/userselector")
public class SysUserSelectorController {

    private final UserSelectorDesignService selectorService;

    /** GET /admin/userselector/list：$often / $favorite / 普通搜索，沿用 {total, data} 契约 */
    @Operation(summary = "User list", description = "Compatible with srjeeping, supports $often and $favorite")
    @GetMapping("/list")
    @SaCheckLogin
    public R<Map<String, Object>> list(
            @RequestParam(required = false) String id,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long deptId,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "20") Integer pageSize) {
        Map<String, Object> result = selectorService.getUserList(
            String.valueOf(LoginHelper.getUserId()), id, keyword, deptId, pageNum, pageSize);
        maskSensitive(result.get("data"));
        return R.ok(result);
    }

    /** GET /admin/userselector/tree：按部门递归的选人树 */
    @Operation(summary = "User tree by department", description = "Compatible with srjeeping")
    @GetMapping("/tree")
    @SaCheckLogin
    public R<List<Map<String, Object>>> tree() {
        return R.ok(selectorService.getTree());
    }

    /** POST /admin/userselector/setfavuser：整体替换收藏名单 */
    @Operation(summary = "Set favorite users", description = "Compatible with srjeeping")
    @PostMapping("/setfavuser")
    @SaCheckLogin
    public R<Void> setFavUser(@RequestBody Map<String, Object> data) {
        selectorService.setFavoriteUsers(
            String.valueOf(LoginHelper.getUserId()), toIdList(data.get("userIds")));
        return R.ok();
    }

    /** POST /admin/userselector/setoftenuser：整体替换常用名单 */
    @Operation(summary = "Set frequent users", description = "Compatible with srjeeping")
    @PostMapping("/setoftenuser")
    @SaCheckLogin
    public R<Void> setOftenUser(@RequestBody Map<String, Object> data) {
        selectorService.setOftenUsers(
            String.valueOf(LoginHelper.getUserId()), toIdList(data.get("userIds")));
        return R.ok();
    }

    /** GET /admin/userselector/simple-page：electronChromium 前端兼容路径 */
    @Operation(summary = "分页查询用户列表")
    @GetMapping("/simple-page")
    @SaCheckLogin
    public R<Map<String, Object>> simplePage(
            @RequestParam(required = false) String nickname,
            @RequestParam(required = false) String username,
            @RequestParam(defaultValue = "1") Integer pageNo,
            @RequestParam(defaultValue = "20") Integer pageSize) {
        Map<String, Object> result = selectorService.getSimplePage(username, nickname, pageNo, pageSize);
        maskSensitive(result.get("data"));
        return R.ok(result);
    }

    /** GET /admin/userselector/simple-list：electronChromium 前端兼容路径 */
    @Operation(summary = "根据ID列表查询用户")
    @GetMapping("/simple-list")
    @SaCheckLogin
    public R<List<Map<String, Object>>> simpleList(@RequestParam String ids) {
        List<Map<String, Object>> records = selectorService.getSimpleList(ids);
        maskSensitive(records);
        return R.ok(records);
    }

    /**
     * 20261201-chenweihua：把数字或字符串混合的 ID 集合归一化为字符串列表。
     * PostgreSQL 严格类型，保留原始 String 会在 INSERT ... CAST 与查询比较时报错；
     * 非法元素跳过，避免单个坏数据打挂整批写入。
     */
    private List<String> toIdList(Object raw) {
        List<String> ids = new ArrayList<>();
        if (!(raw instanceof List<?> list)) {
            return ids;
        }
        for (Object item : list) {
            if (item == null) {
                continue;
            }
            try {
                ids.add(String.valueOf(Long.parseLong(String.valueOf(item).trim())));
            } catch (NumberFormatException e) {
                log.warn("[toIdList] 忽略非法 userId 元素: {}", item);
            }
        }
        return ids;
    }

    /** 非管理员不返回完整手机号与邮箱 */
    @SuppressWarnings("unchecked")
    private void maskSensitive(Object rows) {
        if (LoginHelper.isAdmin() || !(rows instanceof List<?> list)) {
            return;
        }
        for (Object row : list) {
            if (row instanceof Map<?, ?>) {
                Map<String, Object> item = (Map<String, Object>) row;
                item.put("phonenumber", maskPhone((String) item.get("phonenumber")));
                item.put("email", maskEmail((String) item.get("email")));
            }
        }
    }

    private static String maskPhone(String phone) {
        if (phone == null || phone.isBlank() || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    private static String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return email;
        }
        int at = email.indexOf('@');
        return email.charAt(0) + "***" + email.substring(at);
    }
}
