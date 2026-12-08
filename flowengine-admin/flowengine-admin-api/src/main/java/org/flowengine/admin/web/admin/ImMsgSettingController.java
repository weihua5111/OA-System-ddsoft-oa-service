package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.model.business.entity.IMSettings;
import org.flowengine.admin.infrastructure.business.mapper.IMSettingsMapper;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * IM 个人设置接口（小助手 / 开场白 / 快捷回复 / 输入提示）
 * <p>
 * 前端通过 {@code /admin/imMsgSetting/*} 调用本接口。
 * 原后端仅有 {@link IMSettings} 实体与 {@link IMSettingsMapper}，缺 Controller 暴露，
 * 导致前端 {@code getImMsgSettingByUserId} / {@code saveImMsgSetting} 调用 404。本次补全该缺口。
 * <p>
 * 说明：{@code sys_im_settings} 表按 {@code config_type} 存储多条<b>全局</b>配置，无 {@code user_id} 维度，
 * 因此 {@code getImMsgSettingByUserId} 忽略传入的 userId，直接按启用状态返回全部配置项，
 * 由前端按 {@code configType} 区分使用。
 *
 */
@Slf4j
@RestController("feImMsgSettingController")
@RequiredArgsConstructor
@RequestMapping("/admin/imMsgSetting")
@Tag(name = "IM设置接口", description = "IM 个人设置（小助手/开场白/快捷回复）的查询与保存")
public class ImMsgSettingController {

    private final IMSettingsMapper imSettingsMapper;

    /**
     * 获取 IM 设置配置项列表
     * <p>对应前端 {@code getImMsgSettingByUserId}。返回所有启用状态的配置，前端按 configType 分类渲染。</p>
     */
    @SaCheckLogin
    @GetMapping("/getImMsgSettingByUserId")
    @Operation(summary = "获取IM设置", description = "按启用状态返回所有 IM 设置配置项（全局维度）")
    public R<List<IMSettings>> getImMsgSettingByUserId(
            @Parameter(description = "用户ID（预留参数，当前配置为全局维度，不参与过滤）")
            @RequestParam(required = false) String userId) {
        try {
            // 全局配置：直接返回所有启用项，前端按 configType 区分使用（小助手/开场白/快捷回复/输入提示）
            List<IMSettings> list = imSettingsMapper.selectEnabled();
            return R.ok(list);
        } catch (Exception e) {
            log.error("[IMSettings] 获取 IM 设置失败: {}", e.getMessage());
            return R.fail("获取 IM 设置失败: " + e.getMessage());
        }
    }

    /**
     * 保存（新增 / 更新）IM 设置配置项
     * <p>对应前端 {@code saveImMsgSetting}。id 为空视为新增，否则按 id 更新。</p>
     */
    @SaCheckPermission("system:im:edit")
    @PostMapping("/saveImMsgSetting")
    @Operation(summary = "保存IM设置", description = "新增或更新一条 IM 设置配置项")
    public R<Void> saveImMsgSetting(@RequestBody IMSettings settings) {
        try {
            if (settings == null) {
                return R.fail("保存失败：参数为空");
            }
            if (settings.getId() == null) {
                // 新增：默认启用，createBy/updateBy/createTime 由 MetaObjectHandler 自动填充
                if (settings.getIsEnabled() == null) {
                    settings.setIsEnabled(IMSettings.ENABLED);
                }
                imSettingsMapper.insert(settings);
            } else {
                // 更新：updateBy/updateTime 由 MetaObjectHandler 自动填充
                imSettingsMapper.updateById(settings);
            }
            return R.ok("success");
        } catch (Exception e) {
            log.error("[IMSettings] 保存 IM 设置失败: {}", e.getMessage());
            return R.fail("保存 IM 设置失败: " + e.getMessage());
        }
    }

    /**
     * 删除 IM 设置配置项（逻辑删除）
     * <p>对应前端 {@code fetchDeleteImMsgSetting(id)}。调用 {@link IMSettingsMapper#deleteById(Long)} 逻辑删除。</p>
     */
    @SaCheckPermission("system:im:remove")
    @GetMapping("/deleteById")
    @Operation(summary = "删除IM设置", description = "按 id 逻辑删除一条 IM 设置配置项")
    public R<Void> deleteById(
            @Parameter(description = "配置项ID") @RequestParam Long id) {
        try {
            if (id == null) {
                return R.fail("删除失败：参数 id 为空");
            }
            imSettingsMapper.deleteById(id);
            return R.ok("success");
        } catch (Exception e) {
            log.error("[IMSettings] 删除 IM 设置失败: {}", e.getMessage());
            return R.fail("删除 IM 设置失败: " + e.getMessage());
        }
    }
}
