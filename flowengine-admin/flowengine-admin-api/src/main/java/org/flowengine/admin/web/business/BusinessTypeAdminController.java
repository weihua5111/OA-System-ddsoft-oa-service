package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.BusinessTypeService;
import org.flowengine.admin.domain.model.business.entity.BusinessTypeEntity;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 业务类型管理控制器
 * 路径：/hhy/business-type/*
 *
 * <p>20261214-恢复：原 {@code org.flowengine.market.web.hhy.BusinessTypeController}
 * 随 8cf7a1ca0「下线 flowengine-market 五模块」被删，前端 /app-classify 与
 * /app-classify/business-type 因此 404。路径与返回结构按删除前原样恢复，
 * 前端无需改动；模块从已下线的 flowengine-market 挪到 flowengine-admin
 * （与 /sys/appClassify 同域），并去掉原 market 开关（flowengine.market.enabled）
 * 与限流注解 —— 该开关随模块下线已不存在，留着会导致整个控制器不注册。</p>
 *
 * <p>鉴权：全部接口仅要求登录（{@code @SaCheckLogin}）。</p>
 *
 * <p>20261214-修订：删除前增删改要求超级管理员角色（{@code @SaCheckRole(superadmin)}），
 * 但前端「业务类型管理」页的按钮没有任何权限判断、菜单也对普通管理员可见，
 * 非超管点新增/编辑/删除会直接 403。故统一放宽为登录即可，与该页实际可见范围一致；
 * 业务类型是分类的字典数据，不含敏感信息。</p>
 */
@Slf4j
@RestController("feBusinessTypeAdminController")
@RequiredArgsConstructor
@Tag(name = "个人设置-业务类型管理", description = "业务类型管理相关接口")
@RequestMapping("/hhy/business-type")
public class BusinessTypeAdminController {

    private final BusinessTypeService businessTypeService;

    /**
     * 获取所有业务类型列表
     */
    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "获取所有业务类型列表")
    public R<List<BusinessTypeEntity>> list() {
        return R.ok(businessTypeService.list());
    }

    /**
     * 根据ID获取业务类型
     */
    @SaCheckLogin
    @GetMapping("/{id}")
    @Operation(summary = "获取业务类型详情")
    public R<BusinessTypeEntity> get(@Parameter(description = "业务类型ID") @PathVariable Long id) {
        return R.ok(businessTypeService.getById(id));
    }

    /**
     * 创建业务类型
     */
    @SaCheckLogin
    @PostMapping
    @Operation(summary = "创建业务类型")
    public R<Long> create(@RequestBody BusinessTypeEntity businessType) {
        log.info("[BusinessType] 创建业务类型, name={}, code={}", businessType.getName(), businessType.getCode());
        return R.ok(businessTypeService.create(businessType));
    }

    /**
     * 更新业务类型
     */
    @SaCheckLogin
    @PutMapping("/{id}")
    @Operation(summary = "更新业务类型")
    public R<Void> update(@Parameter(description = "业务类型ID") @PathVariable Long id,
                          @RequestBody BusinessTypeEntity businessType) {
        log.info("[BusinessType] 更新业务类型, id={}", id);
        businessTypeService.update(id, businessType);
        return R.ok();
    }

    /**
     * 删除业务类型（逻辑删除）
     */
    @SaCheckLogin
    @DeleteMapping("/{id}")
    @Operation(summary = "删除业务类型")
    public R<Void> delete(@Parameter(description = "业务类型ID") @PathVariable Long id) {
        log.info("[BusinessType] 删除业务类型, id={}", id);
        businessTypeService.delete(id);
        return R.ok();
    }
}
