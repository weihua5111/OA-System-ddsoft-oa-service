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
import org.flowengine.market.admin.domain.bo.OaProductOrderBo;
import org.flowengine.market.admin.domain.entity.OaProductOrder;
import org.flowengine.market.admin.domain.vo.OaProductOrderStatisticsVo;
import org.flowengine.market.admin.domain.vo.OaProductOrderVo;
import org.flowengine.market.admin.service.IOaProductOrderService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 产品订单 Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Validated
@Tag(name = "产品订单管理", description = "产品订单管理")
@RestController
@RequestMapping("/market/order")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class OaProductOrderController extends BaseController {

    private final IOaProductOrderService service;

    /**
     * 分页查询订单列表
     */
    @SaCheckPermission("market:order:list")
    @Operation(summary = "获取订单列表")
    @GetMapping("/list")
    public R<TableDataInfo<OaProductOrder>> list(OaProductOrderBo bo, PageQuery pageQuery) {
        bo.setPageNum(pageQuery.getPageNum());
        bo.setPageSize(pageQuery.getPageSize());
        IPage<OaProductOrder> page = service.queryPageList(bo);
        return R.ok(TableDataInfo.build(page));
    }

    /**
     * 获取订单详情
     */
    @SaCheckPermission("market:order:list")
    @Operation(summary = "获取订单详情")
    @GetMapping("/{id}")
    public R<OaProductOrder> detail(@PathVariable String id) {
        return R.ok(service.getById(id));
    }

    /**
     * 获取订单详情VO
     */
    @SaCheckPermission("market:order:list")
    @Operation(summary = "获取订单详情VO")
    @GetMapping("/detail/{id}")
    public R<OaProductOrderVo> detailVo(@PathVariable String id) {
        return R.ok(service.getVoById(id));
    }

    /**
     * 创建订单(加入购物车)
     */
    @SaCheckPermission("market:order:add")
    @Operation(summary = "创建订单")
    @Log(title = "产品订单管理", businessType = BusinessType.INSERT)
    @PostMapping
    public R<Void> add(@Validated @RequestBody OaProductOrderBo bo) {
        return toAjax(service.insert(bo));
    }

    /**
     * 直接支付
     */
    @SaCheckPermission("market:order:add")
    @Operation(summary = "直接支付")
    @Log(title = "产品订单管理", businessType = BusinessType.INSERT)
    @PostMapping("/direct-pay")
    public R<Map<String, Object>> directPay(@Validated @RequestBody OaProductOrderBo bo) {
        Map<String, Object> result = service.directPay(bo);
        return R.ok(result);
    }

    /**
     * 购物车支付
     */
    @SaCheckPermission("market:order:add")
    @Operation(summary = "购物车支付")
    @Log(title = "产品订单管理", businessType = BusinessType.INSERT)
    @PostMapping("/shopping-cart-pay")
    public R<Map<String, Object>> shoppingCartPay(
            @RequestParam String orderIds,
            @RequestParam Integer payType) {
        Map<String, Object> result = service.shoppingCartPay(orderIds, payType);
        return R.ok(result);
    }

    /**
     * 更新订单
     */
    @SaCheckPermission("market:order:edit")
    @Operation(summary = "更新订单")
    @Log(title = "产品订单管理", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    public R<Void> edit(@PathVariable String id, @Validated @RequestBody OaProductOrderBo bo) {
        bo.setId(id);
        return toAjax(service.update(bo));
    }

    /**
     * 删除订单
     */
    @SaCheckPermission("market:order:remove")
    @Operation(summary = "删除订单")
    @Log(title = "产品订单管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable String id) {
        return toAjax(service.deleteById(id));
    }

    /**
     * 申请退款
     */
    @SaCheckPermission("market:order:edit")
    @Operation(summary = "申请退款")
    @Log(title = "产品订单管理", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/refund")
    public R<Void> refund(@PathVariable String id, @RequestParam String illustrate) {
        return toAjax(service.requestRefund(id, illustrate));
    }

    /**
     * 获取已购产品列表
     */
    @SaCheckPermission("market:order:list")
    @Operation(summary = "获取已购产品")
    @GetMapping("/my/purchased")
    public R<TableDataInfo<OaProductOrder>> purchasedList(OaProductOrderBo bo, PageQuery pageQuery) {
        bo.setPageNum(pageQuery.getPageNum());
        bo.setPageSize(pageQuery.getPageSize());
        IPage<OaProductOrder> page = service.queryPurchasedPageList(bo);
        return R.ok(TableDataInfo.build(page));
    }

    /**
     * 获取订单统计
     */
    @SaCheckPermission("market:order:list")
    @Operation(summary = "获取订单统计")
    @GetMapping("/statistics")
    public R<OaProductOrderStatisticsVo> statistics(OaProductOrderBo bo) {
        return R.ok(service.getStatistics(bo));
    }
}
