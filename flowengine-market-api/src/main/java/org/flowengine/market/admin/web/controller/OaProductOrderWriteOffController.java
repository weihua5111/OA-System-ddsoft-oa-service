package org.flowengine.market.admin.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import org.flowengine.common.mybatis.core.page.PageQuery;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.common.web.core.BaseController;
import org.flowengine.market.admin.domain.bo.OaProductOrderWriteOffBo;
import org.flowengine.market.admin.domain.entity.OaProductOrderWriteOff;
import org.flowengine.market.admin.service.IOaProductOrderWriteOffService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 产品订单核销 Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Validated
@Tag(name = "产品订单核销管理", description = "产品订单核销管理")
@RestController
@RequestMapping("/market/order/writeoff")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class OaProductOrderWriteOffController extends BaseController {

    private final IOaProductOrderWriteOffService service;

    /**
     * 分页查询核销列表
     */
    @SaCheckPermission("market:order:writeoff:list")
    @Operation(summary = "获取核销列表")
    @GetMapping("/list")
    public R<TableDataInfo<OaProductOrderWriteOff>> list(OaProductOrderWriteOffBo bo, PageQuery pageQuery) {
        bo.setPageNum(pageQuery.getPageNum());
        bo.setPageSize(pageQuery.getPageSize());
        IPage<OaProductOrderWriteOff> page = service.queryPageList(bo);
        return R.ok(TableDataInfo.build(page));
    }

    /**
     * 获取核销详情
     */
    @SaCheckPermission("market:order:writeoff:list")
    @Operation(summary = "获取核销详情")
    @GetMapping("/{id}")
    public R<OaProductOrderWriteOff> detail(@PathVariable String id) {
        return R.ok(service.getById(id));
    }

    /**
     * 核销/反核销
     */
    @SaCheckPermission("market:order:writeoff:add")
    @Operation(summary = "核销/反核销")
    @Log(title = "产品订单核销管理", businessType = BusinessType.INSERT)
    @PostMapping
    public R<Void> add(@Validated @RequestBody OaProductOrderWriteOffBo bo) {
        return toAjax(service.insert(bo));
    }

    /**
     * 删除核销记录
     */
    @SaCheckPermission("market:order:writeoff:remove")
    @Operation(summary = "删除核销记录")
    @Log(title = "产品订单核销管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable String id) {
        return toAjax(service.deleteById(id));
    }
}
