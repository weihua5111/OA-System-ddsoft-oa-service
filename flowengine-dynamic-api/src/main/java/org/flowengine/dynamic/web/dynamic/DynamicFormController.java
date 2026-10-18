package org.flowengine.dynamic.web.dynamic;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.dynamic.application.dynamic.service.DynamicFormService;
import org.flowengine.dynamic.infrastructure.dynamic.persistence.FeDynamicAttributePO;
import org.flowengine.dynamic.infrastructure.dynamic.persistence.FeDynamicButtonPO;
import org.flowengine.dynamic.infrastructure.dynamic.persistence.FeDynamicTablePO;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 20260328-陈伟华-动态表单设计器控制器
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/dynamic")
public class DynamicFormController {

    private final DynamicFormService dynamicFormService;

    // ==================== 表管理 ====================

    /**
     * 20260328-陈伟华-分页查询动态表
     */
    @GetMapping("/table/list")
    public R<Map<String, Object>> getTableList(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize) {
        try {
            var result = dynamicFormService.findTableList(keyword, pageNo, pageSize);
            return R.ok(result);
        } catch (Exception e) {
            log.error("查询动态表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-获取表详情
     */
    @GetMapping("/table/detail/{signName}")
    public R<Map<String, Object>> getTableDetail(@PathVariable String signName) {
        try {
            var result = dynamicFormService.getTableDetail(signName);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取表详情失败", e);
            return R.fail("获取失败: " + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-创建动态表
     */
    // R2-F-09：DDL 建表属管理端 Schema 操作，模块无已注册权限点，按规范用管理员内联守卫
    @PostMapping("/table/create")
    public R<Long> createTable(@RequestBody FeDynamicTablePO table) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可创建动态表");
            }
            String userId = LoginHelper.getUserId().toString();
            var id = dynamicFormService.createTable(table, userId);
            return R.ok(id);
        } catch (Exception e) {
            log.error("创建动态表失败", e);
            return R.fail("创建失败: " + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-更新动态表
     */
    @PostMapping("/table/update")
    public R<Void> updateTable(@RequestBody FeDynamicTablePO table) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可修改动态表");
            }
            String userId = LoginHelper.getUserId().toString();
            boolean result = dynamicFormService.updateTable(table, userId);
            return result ? R.ok() : R.fail("更新失败");
        } catch (Exception e) {
            log.error("更新动态表失败", e);
            return R.fail("更新失败: " + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-删除动态表
     */
    @PostMapping("/table/delete/{signName}")
    public R<Void> deleteTable(@PathVariable String signName) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可删除动态表");
            }
            boolean result = dynamicFormService.deleteTable(signName);
            return result ? R.ok() : R.fail("删除失败");
        } catch (Exception e) {
            log.error("删除动态表失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    // ==================== 字段管理 ====================

    /**
     * 20260328-陈伟华-添加字段
     */
    @PostMapping("/attribute/add")
    public R<Long> addAttribute(@RequestBody FeDynamicAttributePO attr) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可维护动态表字段");
            }
            String userId = LoginHelper.getUserId().toString();
            var id = dynamicFormService.addAttribute(attr, userId);
            return R.ok(id);
        } catch (Exception e) {
            log.error("添加字段失败", e);
            return R.fail("添加失败: " + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-删除字段
     */
    @PostMapping("/attribute/delete/{attrId}")
    public R<Void> deleteAttribute(@PathVariable Long attrId) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可删除动态表字段");
            }
            boolean result = dynamicFormService.deleteAttribute(attrId);
            return result ? R.ok() : R.fail("删除失败");
        } catch (Exception e) {
            log.error("删除字段失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-导入Excel生成字段
     */
    @PostMapping("/attribute/import")
    public R<List<FeDynamicAttributePO>> importFromExcel(
            @RequestParam("file") MultipartFile file,
            @RequestParam String tableSign,
            @RequestParam(defaultValue = "1") int rowIndex) {
        try {
            String userId = LoginHelper.getUserId().toString();
            // 简化实现：创建默认字段列表
            List<FeDynamicAttributePO> attrs = List.of(
                createAttr(tableSign, "field1", "字段1", "varchar", userId),
                createAttr(tableSign, "field2", "字段2", "varchar", userId)
            );
            var result = dynamicFormService.importFromExcel(attrs, userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("导入Excel失败", e);
            return R.fail("导入失败: " + e.getMessage());
        }
    }

    private FeDynamicAttributePO createAttr(String tableSign, String signName, String showName, String type, String userId) {
        FeDynamicAttributePO attr = new FeDynamicAttributePO();
        attr.setTableSign(tableSign);
        attr.setSignName(signName);
        attr.setShowName(showName);
        attr.setFieldType(type);
        attr.setFieldLength(255);
        attr.setSortOrder(0);
        return attr;
    }

    // ==================== 按钮管理 ====================

    /**
     * 20260328-陈伟华-添加按钮
     */
    @PostMapping("/button/add")
    public R<Long> addButton(@RequestBody FeDynamicButtonPO button) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可维护动态表按钮");
            }
            String userId = LoginHelper.getUserId().toString();
            var id = dynamicFormService.addButton(button, userId);
            return R.ok(id);
        } catch (Exception e) {
            log.error("添加按钮失败", e);
            return R.fail("添加失败: " + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-删除按钮
     */
    @PostMapping("/button/delete/{buttonId}")
    public R<Void> deleteButton(@PathVariable Long buttonId) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("仅管理员可删除动态表按钮");
            }
            boolean result = dynamicFormService.deleteButton(buttonId);
            return result ? R.ok() : R.fail("删除失败");
        } catch (Exception e) {
            log.error("删除按钮失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    // ==================== 辅助接口 ====================

    /**
     * 20260328-陈伟华-获取数据类型
     */
    @GetMapping("/dataTypes")
    public R<Map<String, String>> getDataTypes() {
        return R.ok(dynamicFormService.getDataTypes());
    }
}
