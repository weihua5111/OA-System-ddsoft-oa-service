package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.model.business.entity.ImMsgForbiddeSetting;
import org.flowengine.admin.infrastructure.business.mapper.ImMsgForbiddeSettingMapper;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

/**
 * IM设置 - 禁用IM配置（设置页 8.6）
 * <p>对应前端 fetchSaveForbiddenSet / fetchDeleteForbiddenSet，URL 前缀与参数名沿用前端约定。</p>
 *
 */
@Slf4j
@RestController("feImMsgForbiddeSettingController")
@RequiredArgsConstructor
@RequestMapping("/admin/imMsgForbiddeSetting")
@Tag(name = "IM设置-禁用IM", description = "禁用IM配置的新增/更新/删除")
public class ImMsgForbiddeSettingController {

    private final ImMsgForbiddeSettingMapper msgForbiddeSettingMapper;

    @SaCheckPermission("system:im:edit")
    @PostMapping("/saveImMsgForbiddeSetting")
    @Operation(summary = "保存禁用IM设置", description = "新增或更新一条禁用IM配置")
    public R<Void> saveImMsgForbiddeSetting(@RequestBody ImMsgForbiddeSetting setting) {
        try {
            if (setting == null) {
                return R.fail("保存失败：参数为空");
            }
            if (setting.getMsgForbiddenId() == null) {
                msgForbiddeSettingMapper.insert(setting);
            } else {
                msgForbiddeSettingMapper.updateById(setting);
            }
            return R.ok("success");
        } catch (Exception e) {
            log.error("[IMSettings] 保存禁用IM配置失败: {}", e.getMessage());
            return R.fail("保存禁用IM配置失败: " + e.getMessage());
        }
    }

    @SaCheckPermission("system:im:remove")
    @GetMapping("/deleteImMsgForbiddeSettingAllById")
    @Operation(summary = "删除禁用IM设置", description = "按 msgForbiddenId 逻辑删除")
    public R<Void> deleteImMsgForbiddeSettingAllById(
            @Parameter(description = "禁用IM配置ID") @RequestParam Long msgForbiddenId) {
        try {
            msgForbiddeSettingMapper.deleteById(msgForbiddenId);
            return R.ok("success");
        } catch (Exception e) {
            log.error("[IMSettings] 删除禁用IM配置失败: {}", e.getMessage());
            return R.fail("删除禁用IM配置失败: " + e.getMessage());
        }
    }
}
