package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.model.business.entity.*;
import org.flowengine.admin.infrastructure.business.mapper.*;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * IM设置 - 消息存储时长 + 全量聚合接口
 * <p>
 * 本 Controller 提供两个能力：
 * <ol>
 *   <li>聚合接口 {@code GET /admin/imMsgSaveSetting/getImMsgSettingAll}：一次性返回设置页 8 个子功能的全部配置，
 *       对应前端 im-config.vue 的 loadAllData / fetchGetImMsgSettingAll。</li>
 *   <li>8.2 消息存储时长的保存 / 删除：对应前端 fetchSaveMsgSaveTime / fetchDeleteMsgSaveTime。</li>
 * </ol>
 * 注意：聚合接口所在的 URL 前缀 {@code /admin/imMsgSaveSetting} 与 8.2 保存前缀一致（沿用前端约定）。
 *
 */
@Slf4j
@RestController("feImMsgSaveSettingController")
@RequiredArgsConstructor
@RequestMapping("/admin/imMsgSaveSetting")
@Tag(name = "IM设置-存储时长/聚合", description = "消息存储时长配置与 IM 设置全量聚合")
public class ImMsgSaveSettingController {

    private final ImMsgSaveSettingMapper msgSaveSettingMapper;
    private final ImMsgRecallSettingMapper msgRecallSettingMapper;
    private final ImMsgMonitoringSettingMapper msgMonitoringSettingMapper;
    private final ImMsgJinyanSettingMapper msgJinyanSettingMapper;
    private final ImMsgForbiddeSettingMapper msgForbiddeSettingMapper;
    private final ImSettingsCustomListMapper settingsCustomListMapper;
    private final ImSettingsCornerMapper settingsCornerMapper;
    private final IMSettingsMapper imSettingsMapper;

    /**
     * IM设置全量聚合：返回 8 个子功能配置，前端 loadAllData 一次性加载。
     */
    @SaCheckLogin
    @GetMapping("/getImMsgSettingAll")
    @Operation(summary = "获取全部IM设置", description = "聚合返回窗体显示/存储时长/撤回/监控/禁言/禁用/列表自定义/左上角自定义的全部配置")
    public R<ImMsgSettingAllVO> getImMsgSettingAll() {
        try {
            ImMsgSettingAllVO vo = new ImMsgSettingAllVO();
            // 8.1 窗体右边显示（sys_im_settings，含 xianshi / authorityManagement）
            vo.setImMsgSetting(imSettingsMapper.selectList(null));
            // 8.2 ~ 8.8
            vo.setImMsgSaveSettings(msgSaveSettingMapper.selectList(null));
            vo.setImMsgRecallSettings(msgRecallSettingMapper.selectList(null));
            vo.setImMsgMonitoringSettings(msgMonitoringSettingMapper.selectList(null));
            vo.setImMsgJinyanSettings(msgJinyanSettingMapper.selectList(null));
            vo.setImMsgForbiddeSettings(msgForbiddeSettingMapper.selectList(null));
            vo.setImCustomLists(settingsCustomListMapper.selectList(null));
            vo.setImTopLeftCornerCustoms(settingsCornerMapper.selectList(null));
            return R.ok(vo);
        } catch (Exception e) {
            log.error("[IMSettings] 获取全部 IM 设置失败: {}", e.getMessage());
            return R.fail("获取全部 IM 设置失败: " + e.getMessage());
        }
    }

    /**
     * 保存（新增/更新）消息存储时长配置。对应前端 fetchSaveMsgSaveTime。
     */
    @SaCheckPermission("system:im:edit")
    @PostMapping("/saveImMsgSaveSetting")
    @Operation(summary = "保存消息存储时长", description = "新增或更新一条消息存储时长配置")
    public R<Void> saveImMsgSaveSetting(@RequestBody ImMsgSaveSetting setting) {
        try {
            if (setting == null) {
                return R.fail("保存失败：参数为空");
            }
            if (setting.getMsgSaveId() == null) {
                msgSaveSettingMapper.insert(setting);
            } else {
                msgSaveSettingMapper.updateById(setting);
            }
            return R.ok("success");
        } catch (Exception e) {
            log.error("[IMSettings] 保存消息存储时长失败: {}", e.getMessage());
            return R.fail("保存消息存储时长失败: " + e.getMessage());
        }
    }

    /**
     * 删除消息存储时长配置。对应前端 fetchDeleteMsgSaveTime（参数名 msgSaveId）。
     */
    @SaCheckPermission("system:im:remove")
    @GetMapping("/deleteImMsgSaveSettingById")
    @Operation(summary = "删除消息存储时长", description = "按 msgSaveId 逻辑删除一条配置")
    public R<Void> deleteImMsgSaveSettingById(
            @Parameter(description = "消息存储时长配置ID") @RequestParam Long msgSaveId) {
        try {
            msgSaveSettingMapper.deleteById(msgSaveId);
            return R.ok("success");
        } catch (Exception e) {
            log.error("[IMSettings] 删除消息存储时长失败: {}", e.getMessage());
            return R.fail("删除消息存储时长失败: " + e.getMessage());
        }
    }
}
