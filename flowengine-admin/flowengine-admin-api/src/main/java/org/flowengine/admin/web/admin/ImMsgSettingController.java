package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.business.entity.IMSettings;
import org.flowengine.admin.infrastructure.business.mapper.IMSettingsMapper;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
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
        // 全局配置：直接返回所有启用项，前端按 configType 区分使用（小助手/开场白/快捷回复/输入提示）
        return R.ok(imSettingsMapper.selectEnabled());
    }

    /**
     * 保存（新增 / 更新）IM 设置配置项
     * <p>对应前端 {@code saveImMsgSetting}。id 为空视为新增，否则按 id 更新。</p>
     */
    @SaCheckPermission("system:im:edit")
    @PostMapping("/saveImMsgSetting")
    @Operation(summary = "保存IM设置", description = "新增或更新一条 IM 设置配置项")
    public R<Void> saveImMsgSetting(@RequestBody IMSettings settings) {
        if (settings == null) {
            throw new ServiceException("保存失败：参数为空");
        }
        // 20261227-chenweihua：sys_im_settings.config_type / config_name 为 NOT NULL 且无默认值，
        // 新增必须补齐；is_enabled 是 character(1)，前端布尔值需归一化为 '1'/'0'。
        settings.setIsEnabled(normalizeEnabled(settings.getIsEnabled()));
        if (settings.getId() == null) {
            if (settings.getConfigType() == null || settings.getConfigType().isBlank()) {
                settings.setConfigType(IMSettings.CONFIG_TYPE_ASSISTANT);
            }
            if (settings.getConfigName() == null || settings.getConfigName().isBlank()) {
                settings.setConfigName("IM消息设置");
            }
            imSettingsMapper.insert(settings);
        } else {
            imSettingsMapper.updateById(settings);
        }
        return R.ok();
    }

    private String normalizeEnabled(String value) {
        if (value == null || value.isBlank()) {
            return IMSettings.ENABLED;
        }
        if ("true".equalsIgnoreCase(value) || "1".equals(value)) {
            return IMSettings.ENABLED;
        }
        if ("false".equalsIgnoreCase(value) || "0".equals(value)) {
            return IMSettings.DISABLED;
        }
        throw new ServiceException("is_enabled 仅支持 1/0 或 true/false");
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
        if (id == null) {
            throw new ServiceException("删除失败：参数 id 为空");
        }
        imSettingsMapper.deleteById(id);
        return R.ok();
    }
}
