package org.flowengine.configuration.web.configuration;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.configuration.application.configuration.dto.*;
import org.flowengine.configuration.application.configuration.service.SystemConfigApplicationService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 20260328-陈伟建-系统配置管理 Controller
 * 提供系统配置管理的RESTful API 接口
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/config")
public class SystemConfigController {

    private final SystemConfigApplicationService configService;

    // ==================== 系统配置 ====================

    /**
     * 查询系统配置
     * GET /config/findData
     */
    @GetMapping("/findData")
    public R<SystemConfigVO> findData() {
        try {
            SystemConfigVO vo = configService.findConfig();
            return R.ok(vo);
        } catch (Exception e) {
            log.error("查询系统配置失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 更新系统配置
     * POST /config/updateInfo
     */
    @PostMapping("/updateInfo")
    public R<Void> updateInfo(@RequestBody SystemConfigVO vo) {
        try {
            String userId = LoginHelper.getUsername();
            configService.updateConfig(vo, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("更新系统配置失败", e);
            return R.fail("更新失败: " + e.getMessage());
        }
    }

    // ==================== 自定义皮肤（样式相关菜单） ====================

    /**
     * 保存自定义皮肤
     * POST /config/saveCssSettin
     */
    @PostMapping("/saveCssSettin")
    public R<Void> saveCssSettin(@RequestBody CssSettingVO vo) {
        try {
            String userId = LoginHelper.getUsername();
            configService.saveCssSetting(vo, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("保存皮肤配置失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 删除自定义皮肤
     * POST /config/delCssSettin（按 id 删除）
     */
    @PostMapping("/delCssSettin")
    public R<Void> delCssSettin(@RequestBody CssSettingVO vo) {
        try {
            if (vo.getId() == null) {
                return R.fail("缺少皮肤ID");
            }
            configService.deleteCssSetting(vo.getId());
            return R.ok();
        } catch (Exception e) {
            log.error("删除皮肤配置失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    // ==================== 首页设置 ====================

    /**
     * 查询首页设置
     * GET /config/findIndexSetting
     */
    @GetMapping("/findIndexSetting")
    public R<List<IndexSettingVO>> findIndexSetting() {
        try {
            List<IndexSettingVO> list = configService.findIndexSettings();
            return R.ok(list);
        } catch (Exception e) {
            log.error("查询首页设置失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 保存首页设置
     * POST /config/saveIndexSetting
     */
    @PostMapping("/saveIndexSetting")
    public R<Void> saveIndexSetting(@RequestBody IndexSettingVO vo) {
        try {
            String userId = LoginHelper.getUsername();
            configService.saveIndexSetting(vo, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("保存首页设置失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 删除首页设置
     * DELETE /config/deleteIndexSetting
     */
    @DeleteMapping("/deleteIndexSetting")
    public R<Void> deleteIndexSetting(@RequestParam Long id) {
        try {
            configService.deleteIndexSetting(id);
            return R.ok();
        } catch (Exception e) {
            log.error("删除首页设置失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    // ==================== 个人信息 ====================

    /**
     * 获取个人信息
     * GET /config/getPersion
     */
    @GetMapping("/getPersion")
    public R<PersonalInfoVO> getPersonalInfo() {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            PersonalInfoVO vo = configService.getPersonalInfo(userId);
            return R.ok(vo);
        } catch (Exception e) {
            log.error("获取个人信息失败", e);
            return R.fail("获取失败: " + e.getMessage());
        }
    }

    /**
     * 保存个人信息
     * POST /config/savePersion
     */
    @PostMapping("/savePersion")
    public R<Void> savePersonalInfo(@RequestBody PersonalInfoVO vo) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            configService.savePersonalInfo(vo, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("保存个人信息失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    // ==================== 应用图标 ====================

    /**
     * 查询应用图标列表
     * POST /config/findAppIcon
     */
    @PostMapping("/findAppIcon")
    public R<List<AppIconVO>> findAppIcons(@RequestBody AppIconVO vo) {
        try {
            List<AppIconVO> list = configService.findAppIcons(vo);
            return R.ok(list);
        } catch (Exception e) {
            log.error("查询应用图标失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 保存应用图标
     * POST /config/saveAppIcon
     */
    @PostMapping("/saveAppIcon")
    public R<Void> saveAppIcon(@RequestBody AppIconVO vo) {
        try {
            String userId = LoginHelper.getUsername();
            configService.saveAppIcon(vo, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("保存应用图标失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 删除应用图标
     * DELETE /config/deleteAppIcon
     */
    @DeleteMapping("/deleteAppIcon")
    public R<Void> deleteAppIcon(@RequestParam Long id) {
        try {
            configService.deleteAppIcon(id);
            return R.ok();
        } catch (Exception e) {
            log.error("删除应用图标失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }
}
