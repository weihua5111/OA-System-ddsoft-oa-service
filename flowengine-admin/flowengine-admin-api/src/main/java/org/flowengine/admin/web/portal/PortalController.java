package org.flowengine.admin.web.portal;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.portal.dto.PortalPanelSaveDTO;
import org.flowengine.admin.application.portal.dto.PortalShortcutSaveDTO;
import org.flowengine.admin.application.portal.dto.PortalUserLayoutSaveDTO;
import org.flowengine.admin.application.portal.service.PortalPanelService;
import org.flowengine.admin.application.portal.service.PortalShortcutService;
import org.flowengine.admin.application.portal.service.PortalUserLayoutService;
import org.flowengine.admin.application.portal.vo.HomePanelDataVO;
import org.flowengine.admin.domain.entity.PortalPanelEntity;
import org.flowengine.admin.domain.entity.PortalShortcutEntity;
import org.flowengine.admin.domain.entity.PortalUserLayoutEntity;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 门户控制器
 * 提供门户面板配置、用户布局、快捷方式等API
 *
 * <p><b>20261018 安全加固（F-12）</b>：布局与快捷方式本质是「每个用户自己的数据」，
 * 但此前所有接口都从 query 参数接收 {@code userId} 并直接透传给 Service，
 * 任意登录用户只要把 {@code userId} 换成别人的就能读改他人门户布局。
 * 现统一走 {@link #resolveTargetUserId(Long, String)}：
 * <ul>
 *   <li>不传 {@code userId} → 用登录态里的本人 ID；</li>
 *   <li>传的 {@code userId} 等于本人 → 放行；</li>
 *   <li>传的是他人 ID → 必须持有对应的管理权限码，否则 403。</li>
 * </ul>
 * 顺带修掉了 {@link #getCurrentUserId()} 在取不到登录态时回落到 {@code 1L}（超管）的问题——
 * 那是比 IDOR 更严重的「未登录即超管」缺陷。
 */
@Slf4j
@Validated
@RestController("fePortalController")
@RequestMapping("/fe/portal")
@RequiredArgsConstructor
@Tag(name = "门户管理", description = "门户面板配置、用户布局、快捷方式管理")
public class PortalController {

    /** 查看/管理他人门户布局所需的权限码（与 layout/list 同码，避免新增权限点）。 */
    private static final String LAYOUT_MANAGE_PERM = "portal:layout:list";

    /** 查看/管理他人快捷方式所需的权限码（与 shortcut/list 同码）。 */
    private static final String SHORTCUT_MANAGE_PERM = "portal:shortcut:list";

    private final PortalPanelService panelService;
    private final PortalUserLayoutService layoutService;
    private final PortalShortcutService shortcutService;

    // ==================== 面板配置接口 ====================

    @SaCheckPermission("portal:panel:list")
    @GetMapping("/panel/list/enabled")
    @Operation(summary = "获取所有启用的面板", description = "查询所有状态为正常的面板配置")
    public R<List<PortalPanelEntity>> getEnabledPanels() {
        return R.ok(panelService.getEnabledPanels());
    }

    @SaCheckPermission("portal:panel:list")
    @GetMapping("/panel/list")
    @Operation(summary = "获取所有面板", description = "查询所有面板配置，包括停用的")
    public R<List<PortalPanelEntity>> getAllPanels() {
        return R.ok(panelService.getAllPanels());
    }

    @SaCheckPermission("portal:panel:list")
    @GetMapping("/panel/list/category/{category}")
    @Operation(summary = "根据分类查询面板", description = "根据面板分类查询面板列表")
    public R<List<PortalPanelEntity>> getPanelsByCategory(
            @Parameter(description = "面板分类") @PathVariable String category) {
        return R.ok(panelService.getPanelsByCategory(category));
    }

    @SaCheckPermission("portal:panel:query")
    @GetMapping("/panel/code/{panelCode}")
    @Operation(summary = "根据编码查询面板", description = "根据面板编码查询单个面板")
    public R<PortalPanelEntity> getPanelByCode(
            @Parameter(description = "面板编码") @PathVariable String panelCode) {
        return R.ok(panelService.getPanelByCode(panelCode));
    }

    @SaCheckPermission("portal:panel:query")
    @GetMapping("/panel/detail/{id}")
    @Operation(summary = "查询面板详情", description = "根据ID查询面板详情")
    public R<PortalPanelEntity> getPanelById(
            @Parameter(description = "面板ID") @PathVariable String id) {
        return R.ok(panelService.getPanelById(id));
    }

    @SaCheckPermission("portal:panel:add")
    @PostMapping("/panel")
    @Operation(summary = "保存面板", description = "新增或更新面板配置")
    public R<Void> savePanel(@Valid @RequestBody PortalPanelSaveDTO dto) {
        return toAjax(panelService.savePanel(dto));
    }

    @SaCheckPermission("portal:panel:remove")
    @DeleteMapping("/panel/{id}")
    @Operation(summary = "删除面板", description = "根据ID删除面板配置")
    public R<Void> deletePanel(
            @Parameter(description = "面板ID") @PathVariable String id) {
        return toAjax(panelService.deletePanel(id));
    }

    @SaCheckPermission("portal:panel:edit")
    @PutMapping("/panel/status/{id}")
    @Operation(summary = "更新面板状态", description = "启用或停用面板")
    public R<Void> updatePanelStatus(
            @Parameter(description = "面板ID") @PathVariable String id,
            @Parameter(description = "状态") @RequestParam String status) {
        return toAjax(panelService.updatePanelStatus(id, status));
    }

    @SaCheckPermission("portal:panel:add")
    @PostMapping("/panel/init")
    @Operation(summary = "初始化默认面板", description = "初始化系统默认面板配置")
    public R<Void> initDefaultPanels() {
        panelService.initDefaultPanels();
        return R.ok();
    }

    // ==================== 用户布局接口 ====================

    @GetMapping("/layout/home")
    @Operation(summary = "获取首页面板数据", description = "获取用户首页的面板数据和统计数据")
    public R<HomePanelDataVO> getHomePanelData(
            @Parameter(description = "用户ID（不传则取当前登录用户）") @RequestParam(required = false) Long userId,
            @Parameter(description = "布局类型") @RequestParam(defaultValue = "home") String layoutType) {
        return R.ok(panelService.getHomePanelData(resolveTargetUserId(userId, LAYOUT_MANAGE_PERM), layoutType));
    }

    @SaCheckPermission("portal:layout:list")
    @GetMapping("/layout/list")
    @Operation(summary = "查询用户布局列表", description = "查询指定用户的所有布局")
    public R<List<PortalUserLayoutEntity>> getUserLayouts(
            @Parameter(description = "用户ID（不传则取当前登录用户）") @RequestParam(required = false) Long userId) {
        return R.ok(layoutService.getUserLayouts(resolveTargetUserId(userId, LAYOUT_MANAGE_PERM)));
    }

    @SaCheckPermission("portal:layout:query")
    @GetMapping("/layout/detail/{id}")
    @Operation(summary = "查询布局详情", description = "根据ID查询布局详情")
    public R<PortalUserLayoutEntity> getLayoutById(
            @Parameter(description = "布局ID") @PathVariable String id) {
        return R.ok(layoutService.getLayoutById(id));
    }

    @SaCheckPermission("portal:layout:add")
    @PostMapping("/layout")
    @Operation(summary = "保存布局", description = "新增或更新用户布局")
    public R<Void> saveLayout(@Valid @RequestBody PortalUserLayoutSaveDTO dto) {
        return toAjax(layoutService.saveLayout(dto));
    }

    @SaCheckPermission("portal:layout:edit")
    @PutMapping("/layout/config")
    @Operation(summary = "快速保存布局配置", description = "快速保存用户布局配置JSON")
    public R<Void> saveLayoutConfig(
            @Parameter(description = "用户ID（不传则取当前登录用户）") @RequestParam(required = false) Long userId,
            @Parameter(description = "布局类型") @RequestParam String layoutType,
            @RequestBody String layoutConfig) {
        Long targetUserId = resolveTargetUserId(userId, LAYOUT_MANAGE_PERM);
        PortalUserLayoutEntity defaultLayout = layoutService.getUserLayouts(targetUserId).stream()
                .filter(l -> layoutType.equals(l.getLayoutType()) && "1".equals(l.getIsDefault()))
                .findFirst()
                .orElse(null);
        String layoutId = defaultLayout != null ? defaultLayout.getId() : null;
        return toAjax(layoutService.saveLayoutConfig(layoutId, targetUserId, layoutType, layoutConfig));
    }

    @SaCheckPermission("portal:layout:remove")
    @DeleteMapping("/layout/{id}")
    @Operation(summary = "删除布局", description = "根据ID删除布局")
    public R<Void> deleteLayout(
            @Parameter(description = "布局ID") @PathVariable String id) {
        return toAjax(layoutService.deleteLayout(id));
    }

    @SaCheckPermission("portal:layout:edit")
    @PutMapping("/layout/default/{id}")
    @Operation(summary = "设置默认布局", description = "设置指定布局为用户默认布局")
    public R<Void> setDefaultLayout(
            @Parameter(description = "布局ID") @PathVariable String id,
            @Parameter(description = "用户ID（不传则取当前登录用户）") @RequestParam(required = false) Long userId,
            @Parameter(description = "布局类型") @RequestParam(defaultValue = "home") String layoutType) {
        return toAjax(layoutService.setDefaultLayout(id, resolveTargetUserId(userId, LAYOUT_MANAGE_PERM), layoutType));
    }

    @SaCheckPermission("portal:layout:add")
    @PostMapping("/layout/init")
    @Operation(summary = "初始化用户布局", description = "为用户创建默认布局")
    public R<Void> initUserLayout(
            @Parameter(description = "用户ID（不传则取当前登录用户）") @RequestParam(required = false) Long userId) {
        layoutService.initUserLayout(resolveTargetUserId(userId, LAYOUT_MANAGE_PERM));
        return R.ok();
    }

    // ==================== 快捷方式接口 ====================

    @SaCheckPermission("portal:shortcut:list")
    @GetMapping("/shortcut/list")
    @Operation(summary = "查询用户快捷方式", description = "查询指定用户的快捷方式列表")
    public R<List<PortalShortcutEntity>> getUserShortcuts(
            @Parameter(description = "用户ID（不传则取当前登录用户）") @RequestParam(required = false) Long userId) {
        return R.ok(shortcutService.getUserShortcuts(resolveTargetUserId(userId, SHORTCUT_MANAGE_PERM)));
    }

    @SaCheckPermission("portal:shortcut:query")
    @GetMapping("/shortcut/detail/{id}")
    @Operation(summary = "查询快捷方式详情", description = "根据ID查询快捷方式详情")
    public R<PortalShortcutEntity> getShortcutById(
            @Parameter(description = "快捷方式ID") @PathVariable String id) {
        return R.ok(shortcutService.getShortcutById(id));
    }

    @SaCheckPermission("portal:shortcut:add")
    @PostMapping("/shortcut")
    @Operation(summary = "保存快捷方式", description = "新增或更新快捷方式")
    public R<Void> saveShortcut(@Valid @RequestBody PortalShortcutSaveDTO dto) {
        return toAjax(shortcutService.saveShortcut(dto));
    }

    @SaCheckPermission("portal:shortcut:remove")
    @DeleteMapping("/shortcut/{id}")
    @Operation(summary = "删除快捷方式", description = "根据ID删除快捷方式")
    public R<Void> deleteShortcut(
            @Parameter(description = "快捷方式ID") @PathVariable String id) {
        return toAjax(shortcutService.deleteShortcut(id));
    }

    @SaCheckPermission("portal:shortcut:remove")
    @DeleteMapping("/shortcut/batch")
    @Operation(summary = "批量删除快捷方式", description = "批量删除快捷方式")
    public R<Void> deleteShortcuts(@RequestBody List<String> ids) {
        return toAjax(shortcutService.deleteShortcuts(ids));
    }

    @SaCheckPermission("portal:shortcut:add")
    @PostMapping("/shortcut/batch")
    @Operation(summary = "批量保存快捷方式", description = "批量保存用户快捷方式配置")
    public R<Void> batchSaveShortcuts(
            @Parameter(description = "用户ID（不传则取当前登录用户）") @RequestParam(required = false) Long userId,
            @Validated @RequestBody List<@Valid PortalShortcutSaveDTO> shortcuts) {
        return toAjax(shortcutService.batchSaveShortcuts(resolveTargetUserId(userId, SHORTCUT_MANAGE_PERM), shortcuts));
    }

    @GetMapping("/shortcut/system")
    @Operation(summary = "获取系统快捷方式", description = "获取系统预定义的快捷方式列表")
    public R<List<PortalShortcutEntity>> getSystemShortcuts() {
        return R.ok(shortcutService.getSystemShortcuts());
    }

    // ==================== 辅助方法 ====================

    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }

    /**
     * 解析本次操作的目标用户。
     *
     * <p>20261018（F-12）：门户布局/快捷方式是「每个用户自己的数据」，
     * 客户端传来的 {@code userId} 只能用来「指定自己」或「管理员指定他人」，
     * 不能成为越权读写的入口。规则：
     * <ol>
     *   <li>未传 → 取登录态本人；</li>
     *   <li>传了本人 ID → 放行；</li>
     *   <li>传了他人 ID → 必须持有 {@code managePerm}，否则拒绝。</li>
     * </ol>
     */
    private Long resolveTargetUserId(Long requestedUserId, String managePerm) {
        Long currentUserId = getCurrentUserId();
        if (requestedUserId == null || requestedUserId.equals(currentUserId)) {
            return currentUserId;
        }
        if (StpUtil.hasPermission(managePerm)) {
            log.info("用户 {} 以管理权限 {} 访问用户 {} 的门户数据", currentUserId, managePerm, requestedUserId);
            return requestedUserId;
        }
        throw new ServiceException("无权操作其他用户的门户数据");
    }

    /**
     * 取当前登录用户 ID。
     *
     * <p>20261018（F-12）：原实现取不到登录态时 {@code return 1L}——1 号用户通常是超管，
     * 等于「未登录即超管」。现改为直接拒绝。
     */
    private Long getCurrentUserId() {
        Object userId = LoginHelper.getUserId();
        if (userId == null) {
            throw new ServiceException("未获取到登录用户信息");
        }
        try {
            return Long.parseLong(userId.toString());
        } catch (NumberFormatException e) {
            throw new ServiceException("登录用户ID格式非法");
        }
    }
}
