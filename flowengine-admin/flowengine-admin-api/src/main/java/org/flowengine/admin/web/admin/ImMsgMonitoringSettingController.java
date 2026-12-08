package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.model.business.entity.ImMsgMonitoringSetting;
import org.flowengine.admin.infrastructure.business.mapper.ImMsgMonitoringSettingMapper;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

/**
 * IM设置 - 聊天监控配置（设置页 8.4）
 * <p>对应前端 fetchSaveMonitoringSet / fetchDeleteMonitoringSet，URL 前缀与参数名沿用前端约定。</p>
 *
 */
@Slf4j
@RestController("feImMsgMonitoringSettingController")
@RequiredArgsConstructor
@RequestMapping("/admin/imMsgMonitoringSetting")
@Tag(name = "IM设置-聊天监控", description = "聊天监控配置的新增/更新/删除")
public class ImMsgMonitoringSettingController {

    private final ImMsgMonitoringSettingMapper msgMonitoringSettingMapper;

    @SaCheckPermission("system:im:edit")
    @PostMapping("/saveImMsgMonitoringSetting")
    @Operation(summary = "保存聊天监控设置", description = "新增或更新一条聊天监控配置")
    public R<Void> saveImMsgMonitoringSetting(@RequestBody ImMsgMonitoringSetting setting) {
        try {
            if (setting == null) {
                return R.fail("保存失败：参数为空");
            }
            if (setting.getMsgMonitoringId() == null) {
                msgMonitoringSettingMapper.insert(setting);
            } else {
                msgMonitoringSettingMapper.updateById(setting);
            }
            return R.ok("success");
        } catch (Exception e) {
            log.error("[IMSettings] 保存聊天监控配置失败: {}", e.getMessage());
            return R.fail("保存聊天监控配置失败: " + e.getMessage());
        }
    }

    @SaCheckPermission("system:im:remove")
    @GetMapping("/deleteImMsgMonitoringSettingById")
    @Operation(summary = "删除聊天监控设置", description = "按 msgMonitoringId 逻辑删除")
    public R<Void> deleteImMsgMonitoringSettingById(
            @Parameter(description = "聊天监控配置ID") @RequestParam Long msgMonitoringId) {
        try {
            msgMonitoringSettingMapper.deleteById(msgMonitoringId);
            return R.ok("success");
        } catch (Exception e) {
            log.error("[IMSettings] 删除聊天监控配置失败: {}", e.getMessage());
            return R.fail("删除聊天监控配置失败: " + e.getMessage());
        }
    }
}
