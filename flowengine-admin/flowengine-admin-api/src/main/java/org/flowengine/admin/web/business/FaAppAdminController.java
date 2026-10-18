package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.AppClassifyService;
import org.flowengine.admin.application.service.SysMenuTypeService;
import org.flowengine.admin.application.vo.AppClassifyTreeVO;
import org.flowengine.admin.domain.entity.SysMenuType;
import org.flowengine.admin.domain.model.business.entity.CarouselEntity;
import org.flowengine.admin.domain.model.business.entity.ColumnEntity;
import org.flowengine.admin.domain.model.business.entity.PersonalConfigEntity;
import org.flowengine.admin.infrastructure.business.mapper.CarouselMapper;
import org.flowengine.admin.infrastructure.business.mapper.ColumnMapper;
import org.flowengine.admin.infrastructure.business.mapper.PersonalConfigMapper;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 个人设置-应用设置（FaApp）配置控制器（C 组 20261002 补齐）
 * 承载 fa-app-setting.vue 的配置读写与下拉/树选择器数据源：
 *   POST /admin/config/getFaAppSetting        读取 FaApp 配置（真实查库，缺失返回空数组对象）
 *   POST /admin/config/saveFaAppSetting       保存 FaApp 配置（真实落库 KV，失败返回 fail 杜绝假成功）
 *   POST /admin/knowledge/listColumn          栏目列表（service_column 表）
 *   GET  /admin/carousel/list                 轮播图列表（sys_carousel 表，fa-app 选择器数据源）
 *   GET  /admin/bus/application/group/treeData 应用分类树（app_classify 体系）
 *   POST /sys/menu/getMenuType                菜单类型列表（fa-app 菜单选择器数据源）
 *
 * @author ChenWeihua
 */
@Slf4j
@RestController("feFaAppAdminController")
@RequiredArgsConstructor
@Tag(name = "个人设置-FaApp配置", description = "fa-app-setting.vue 配置与选择器数据源")
public class FaAppAdminController {

    /** FaApp 配置 KV 键 */
    private static final String KV_FA_APP_SETTING = "fa_app_setting";

    private final PersonalConfigMapper personalConfigMapper;
    private final ColumnMapper columnMapper;
    private final CarouselMapper carouselMapper;
    private final AppClassifyService appClassifyService;
    private final ObjectMapper objectMapper;
    private final SysMenuTypeService sysMenuTypeService;

    // ==================== FaApp 配置读写 ====================

    /**
     * 获取 FaApp 配置
     * POST /admin/config/getFaAppSetting
     * 返回对象含 6 个数组字段，缺失时返回空数组（前端 addFocusedProp 兼容）
     */
    @SaCheckLogin
    @PostMapping("/admin/config/getFaAppSetting")
    @Operation(summary = "获取FaApp配置")
    public R<Map<String, Object>> getFaAppSetting() {
        try {
            LambdaQueryWrapper<PersonalConfigEntity> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(PersonalConfigEntity::getConfigKey, KV_FA_APP_SETTING);
            PersonalConfigEntity entity = personalConfigMapper.selectOne(wrapper);
            Map<String, Object> result = new HashMap<>();
            result.put("carouselList", new ArrayList<>());
            result.put("notificationList", new ArrayList<>());
            result.put("informationList", new ArrayList<>());
            result.put("appCategoryList", new ArrayList<>());
            result.put("folderList", new ArrayList<>());
            result.put("contextMenuList", new ArrayList<>());
            if (entity != null && entity.getConfigValue() != null && !entity.getConfigValue().isBlank()) {
                try {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> stored = objectMapper.readValue(entity.getConfigValue(), Map.class);
                    if (stored != null) {
                        stored.forEach((k, v) -> {
                            if (result.containsKey(k)) {
                                result.put(k, v);
                            }
                        });
                    }
                } catch (Exception e) {
                    log.error("解析FaApp配置失败: configValue={}", entity.getConfigValue(), e);
                }
            }
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取FaApp配置失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 保存 FaApp 配置
     * POST /admin/config/saveFaAppSetting
     * 存在则更新、不存在则插入，返回真实写库结果
     */
    @SaCheckPermission("system:faapp:edit")
    @PostMapping("/admin/config/saveFaAppSetting")
    @Operation(summary = "保存FaApp配置")
    public R<Void> saveFaAppSetting(@RequestBody Map<String, Object> body) {
        try {
            String operator = LoginHelper.getUserIdStr();
            String json = objectMapper.writeValueAsString(body == null ? Map.of() : body);
            LambdaQueryWrapper<PersonalConfigEntity> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(PersonalConfigEntity::getConfigKey, KV_FA_APP_SETTING);
            PersonalConfigEntity entity = personalConfigMapper.selectOne(wrapper);
            if (entity != null) {
                entity.setConfigValue(json);
                entity.setUpdateBy(operator);
                entity.setUpdateTime(LocalDateTime.now());
                int rows = personalConfigMapper.update(entity, new LambdaQueryWrapper<PersonalConfigEntity>()
                        .eq(PersonalConfigEntity::getId, entity.getId()));
                return rows > 0 ? R.ok() : R.fail("保存FaApp配置失败");
            }
            PersonalConfigEntity insert = new PersonalConfigEntity();
            insert.setId(IdWorker.getId());
            insert.setConfigKey(KV_FA_APP_SETTING);
            insert.setConfigValue(json);
            insert.setDescription("FaApp 首页应用设置（fa-app-setting.vue）");
            insert.setCreateBy(operator);
            insert.setCreateTime(LocalDateTime.now());
            insert.setUpdateBy(operator);
            insert.setUpdateTime(LocalDateTime.now());
            insert.setDelFlag("0");
            int rows = personalConfigMapper.insert(insert);
            return rows > 0 ? R.ok() : R.fail("保存FaApp配置失败");
        } catch (Exception e) {
            log.error("保存FaApp配置失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    // ==================== 选择器数据源 ====================

    /**
     * 获取栏目列表（knowledge/知识栏目）
     * POST /admin/knowledge/listColumn
     */
    @SaCheckLogin
    @PostMapping("/admin/knowledge/listColumn")
    @Operation(summary = "获取栏目列表")
    public R<List<Map<String, Object>>> listColumn() {
        try {
            LambdaQueryWrapper<ColumnEntity> wrapper = new LambdaQueryWrapper<>();
            wrapper.orderByAsc(ColumnEntity::getSort);
            List<ColumnEntity> columns = columnMapper.selectList(wrapper);
            List<Map<String, Object>> result = new ArrayList<>();
            if (columns != null) {
                for (ColumnEntity column : columns) {
                    Map<String, Object> item = new HashMap<>();
                    item.put("id", column.getId());
                    item.put("name", column.getName());
                    result.add(item);
                }
            }
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取栏目列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 获取轮播图列表（FaApp 选择器数据源）
     * GET /admin/carousel/list
     */
    @SaCheckLogin
    @GetMapping("/admin/carousel/list")
    @Operation(summary = "获取轮播图列表")
    public R<List<CarouselEntity>> carouselList(
            @RequestParam(required = false) Integer status) {
        try {
            LambdaQueryWrapper<CarouselEntity> wrapper = new LambdaQueryWrapper<>();
            if (status != null) {
                wrapper.eq(CarouselEntity::getStatus, status);
            }
            wrapper.eq(CarouselEntity::getDelFlag, "0").orderByAsc(CarouselEntity::getSortOrder);
            return R.ok(carouselMapper.selectList(wrapper));
        } catch (Exception e) {
            log.error("获取轮播图列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 获取应用分类树（FaApp 选择器数据源）
     * GET /admin/bus/application/group/treeData
     */
    @SaCheckLogin
    @GetMapping("/admin/bus/application/group/treeData")
    @Operation(summary = "获取应用分类树")
    public R<List<Map<String, Object>>> groupTreeData(
            @RequestParam(required = false) Integer typeStatus) {
        try {
            List<AppClassifyTreeVO> tree = appClassifyService.getTree();
            return R.ok(convertClassifyTree(tree));
        } catch (Exception e) {
            log.error("获取应用分类树失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 获取菜单类型列表（FaApp 菜单选择器数据源）
     * POST /sys/menu/getMenuType
     */
    @SaCheckLogin
    @PostMapping("/sys/menu/getMenuType")
    @Operation(summary = "获取菜单类型列表")
    public R<List<SysMenuType>> menuType() {
        try {
            return R.ok(sysMenuTypeService.list());
        } catch (Exception e) {
            log.error("获取菜单类型列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    // ==================== 私有方法 ====================

    /** AppClassifyTreeVO → {id, name, children}（fa-app 树选择器期望 name 字段） */
    private List<Map<String, Object>> convertClassifyTree(List<AppClassifyTreeVO> tree) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (tree == null) {
            return result;
        }
        for (AppClassifyTreeVO vo : tree) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", vo.getId());
            item.put("name", vo.getClassifyName());
            item.put("parentId", vo.getParentId());
            item.put("children", convertClassifyTree(vo.getChildren()));
            result.add(item);
        }
        return result;
    }
}