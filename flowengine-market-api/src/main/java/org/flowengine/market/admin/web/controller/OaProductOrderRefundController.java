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
import org.flowengine.market.admin.domain.bo.OaProductOrderRefundBo;
import org.flowengine.market.admin.domain.entity.OaProductOrderRefund;
import org.flowengine.market.admin.service.IOaProductOrderRefundService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 产品订单退款 Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Validated
@Tag(name = "产品订单退款管理", description = "产品订单退款管理")
@RestController
@RequestMapping("/market/order/refund")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class OaProductOrderRefundController extends BaseController {

    private final IOaProductOrderRefundService service;

    /**
     * 分页查询退款列表
     */
    @SaCheckPermission("market:order:refund:list")
    @Operation(summary = "获取退款列表")
    @GetMapping("/list")
    public R<TableDataInfo<OaProductOrderRefund>> list(OaProductOrderRefundBo bo, PageQuery pageQuery) {
        bo.setPageNum(pageQuery.getPageNum());
        bo.setPageSize(pageQuery.getPageSize());
        IPage<OaProductOrderRefund> page = service.queryPageList(bo);
        return R.ok(TableDataInfo.build(page));
    }

    /**
     * 获取退款详情
     */
    @SaCheckPermission("market:order:refund:list")
    @Operation(summary = "获取退款详情")
    @GetMapping("/{id}")
    public R<OaProductOrderRefund> detail(@PathVariable String id) {
        return R.ok(service.getById(id));
    }

    /**
     * 申请退款
     */
    @SaCheckPermission("market:order:refund:add")
    @Operation(summary = "申请退款")
    @Log(title = "产品订单退款管理", businessType = BusinessType.INSERT)
    @PostMapping
    public R<Void> add(@Validated @RequestBody OaProductOrderRefundBo bo) {
        return toAjax(service.insert(bo));
    }

    /**
     * 同意退款
     */
    @SaCheckPermission("market:order:refund:edit")
    @Operation(summary = "同意退款")
    @Log(title = "产品订单退款管理", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/approve")
    public R<Void> approve(@PathVariable String id) {
        return toAjax(service.approveRefund(id));
    }

    /**
     * 更新退款
     */
    @SaCheckPermission("market:order:refund:edit")
    @Operation(summary = "更新退款")
    @Log(title = "产品订单退款管理", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    public R<Void> edit(@PathVariable String id, @Validated @RequestBody OaProductOrderRefundBo bo) {
        bo.setId(id);
        return toAjax(service.update(bo));
    }

    /**
     * 删除退款
     */
    @SaCheckPermission("market:order:refund:remove")
    @Operation(summary = "删除退款")
    @Log(title = "产品订单退款管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable String id) {
        return toAjax(service.deleteById(id));
    }
}
