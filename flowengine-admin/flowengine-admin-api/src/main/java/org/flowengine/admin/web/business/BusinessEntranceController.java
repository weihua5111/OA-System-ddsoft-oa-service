package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.model.business.entity.BusinessEntranceEntity;
import org.flowengine.admin.infrastructure.business.mapper.BusinessEntranceMapper;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 业务新建入口配置控制器
 * 路径：/system/business/entrance*
 * 承载 add-business-setting.vue 的业务入口配置，真实落库 sys_business_entrance，
 * 保存/删除均以数据库影响行数判定成功失败（杜绝假成功）
 *
 * @author ChenWeihua
 */
@Slf4j
@RestController("feBusinessEntranceController")
@RequiredArgsConstructor
@Tag(name = "业务新建入口配置", description = "add-business-setting 业务入口")
@RequestMapping("/system/business")
public class BusinessEntranceController {

    private final BusinessEntranceMapper businessEntranceMapper;

    /**
     * 获取业务入口列表（前端 fetchGetBusinessEntranceList 期望 res.data 为数组）
     * GET /system/business/entranceList
     */
    @SaCheckLogin
    @GetMapping("/entranceList")
    @Operation(summary = "获取业务入口列表")
    public R<List<BusinessEntranceEntity>> entranceList() {
        try {
            return R.ok(businessEntranceMapper.selectList());
        } catch (Exception e) {
            log.error("查询业务入口列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 新增业务入口（POST /system/business/entrance，id 为空走新增）
     */
    @SaCheckPermission("system:business:add")
    @PostMapping("/entrance")
    @Operation(summary = "新增业务入口")
    public R<Void> add(@RequestBody BusinessEntranceEntity entity) {
        try {
            entity.setId(null);
            String operator = LoginHelper.getUsername();
            entity.setCreateBy(operator);
            entity.setUpdateBy(operator);
            if (entity.getStatus() == null) {
                entity.setStatus("1");
            }
            int rows = businessEntranceMapper.insert(entity);
            return rows > 0 ? R.ok() : R.fail("新增业务入口失败");
        } catch (Exception e) {
            log.error("新增业务入口失败", e);
            return R.fail("新增失败: " + e.getMessage());
        }
    }

    /**
     * 更新业务入口（PUT /system/business/entrance，id 非空走更新）
     */
    @SaCheckPermission("system:business:edit")
    @PutMapping("/entrance")
    @Operation(summary = "更新业务入口")
    public R<Void> update(@RequestBody BusinessEntranceEntity entity) {
        try {
            if (entity.getId() == null) {
                return R.fail("业务入口ID不能为空");
            }
            entity.setUpdateBy(LoginHelper.getUsername());
            int rows = businessEntranceMapper.update(entity);
            return rows > 0 ? R.ok() : R.fail("更新业务入口失败");
        } catch (Exception e) {
            log.error("更新业务入口失败", e);
            return R.fail("更新失败: " + e.getMessage());
        }
    }

    /**
     * 删除业务入口（DELETE /system/business/entrance/{id}）
     */
    @SaCheckPermission("system:business:remove")
    @DeleteMapping("/entrance/{id}")
    @Operation(summary = "删除业务入口")
    public R<Void> delete(@PathVariable Long id) {
        try {
            int rows = businessEntranceMapper.logicDelete(id);
            return rows > 0 ? R.ok() : R.fail("删除业务入口失败");
        } catch (Exception e) {
            log.error("删除业务入口失败: id={}", id, e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }
}