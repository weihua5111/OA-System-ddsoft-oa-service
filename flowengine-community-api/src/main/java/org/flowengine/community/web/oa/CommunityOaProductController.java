/*
 * Decompiled with CFR 0.152.
 *
 * Could not load the following classes:
 *  cn.hutool.core.bean.BeanUtil
 *  com.baomidou.mybatisplus.core.metadata.IPage
 *  io.github.resilience4j.ratelimiter.annotation.RateLimiter
 *  lombok.Generated
 *  org.flowengine.common.core.domain.R
 *  org.flowengine.community.domain.service.oa.OaProductDomainService
 *  org.slf4j.Logger
 *  org.slf4j.LoggerFactory
 *  org.springframework.web.bind.annotation.DeleteMapping
 *  org.springframework.web.bind.annotation.GetMapping
 *  org.springframework.web.bind.annotation.PathVariable
 *  org.springframework.web.bind.annotation.PostMapping
 *  org.springframework.web.bind.annotation.PutMapping
 *  org.springframework.web.bind.annotation.RequestBody
 *  org.springframework.web.bind.annotation.RequestMapping
 *  org.springframework.web.bind.annotation.RequestParam
 *  org.springframework.web.bind.annotation.RestController
 */
package org.flowengine.community.web.oa;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import java.util.HashMap;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import lombok.Generated;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.domain.service.oa.OaProductDomainService;
import org.flowengine.community.web.oa.po.OaProductCategoryPO;
import org.flowengine.community.web.oa.po.OaProductOrderPO;
import org.flowengine.community.web.oa.po.OaProductPO;
import org.flowengine.community.web.oa.po.OaProductPricePO;
import org.flowengine.common.security.SecurityContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import cn.dev33.satoken.annotation.SaCheckPermission;

@RestController
@RequestMapping(value={"/fe/oa-c/product"})
public class CommunityOaProductController {
    private static final Logger log = LoggerFactory.getLogger(CommunityOaProductController.class);
    private final OaProductDomainService productService;

    @SaCheckPermission(value = {"oa:product:list"})
    @GetMapping(value={"/list"})
    @RateLimiter(name="rate:oa:default")
    public R<?> list(@RequestParam(required=false) String keyword, @RequestParam(required=false) String categoryId, @RequestParam(required=false) String status, @RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        long start = System.currentTimeMillis();
        IPage page = OaPageCompat.toMpPage(this.productService.findProductPage(keyword, categoryId, status, pageNo, pageSize));
        log.info("[Performance] ProductList API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)page);
    }

    @SaCheckPermission(value = {"oa:product:query"})
    @GetMapping(value={"/detail/{id}"})
    @RateLimiter(name="rate:oa:default")
    public R<?> detail(@PathVariable String id) {
        return R.ok((Object)this.productService.findProductDetail(id));
    }

    @SaCheckPermission(value = {"oa:product:add"})
    @PostMapping(value={"/create"})
    @RateLimiter(name="rate:oa:default")
    public R<?> create(@RequestBody OaProductPO product) {
        long start = System.currentTimeMillis();
        HashMap data = new HashMap(BeanUtil.beanToMap((Object)product, (String[])new String[0]));
        String id = this.productService.createProduct(data, this.getCurrentUserId());
        log.info("[Performance] CreateProduct API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)id);
    }

    @SaCheckPermission(value = {"oa:product:edit"})
    @PutMapping(value={"/update/{id}"})
    @RateLimiter(name="rate:oa:default")
    public R<?> update(@PathVariable String id, @RequestBody OaProductPO product) {
        long start = System.currentTimeMillis();
        HashMap data = new HashMap(BeanUtil.beanToMap((Object)product, (String[])new String[0]));
        this.productService.updateProduct(id, data, this.getCurrentUserId());
        log.info("[Performance] UpdateProduct API id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:product:remove"})
    @DeleteMapping(value={"/delete/{id}"})
    @RateLimiter(name="rate:oa:default")
    public R<?> delete(@PathVariable String id) {
        long start = System.currentTimeMillis();
        this.productService.deleteProduct(id, this.getCurrentUserId());
        log.info("[Performance] DeleteProduct API id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:product:categoryList"})
    @GetMapping(value={"/category/list"})
    @RateLimiter(name="rate:oa:default")
    public R<?> categoryList(@RequestParam(required=false) String parentId) {
        return R.ok((Object)this.productService.findCategoryList(parentId));
    }

    @SaCheckPermission(value = {"oa:product:categoryAdd"})
    @PostMapping(value={"/category/create"})
    @RateLimiter(name="rate:oa:default")
    public R<?> createCategory(@RequestBody OaProductCategoryPO category) {
        long start = System.currentTimeMillis();
        HashMap data = new HashMap(BeanUtil.beanToMap((Object)category, (String[])new String[0]));
        String id = this.productService.createCategory(data, this.getCurrentUserId());
        log.info("[Performance] CreateCategory API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)id);
    }

    @SaCheckPermission(value = {"oa:product:categoryEdit"})
    @PutMapping(value={"/category/update/{id}"})
    @RateLimiter(name="rate:oa:default")
    public R<?> updateCategory(@PathVariable String id, @RequestBody OaProductCategoryPO category) {
        long start = System.currentTimeMillis();
        HashMap data = new HashMap(BeanUtil.beanToMap((Object)category, (String[])new String[0]));
        this.productService.updateCategory(id, data, this.getCurrentUserId());
        log.info("[Performance] UpdateCategory API id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:product:categoryRemove"})
    @DeleteMapping(value={"/category/delete/{id}"})
    @RateLimiter(name="rate:oa:default")
    public R<?> deleteCategory(@PathVariable String id) {
        long start = System.currentTimeMillis();
        this.productService.deleteCategory(id, this.getCurrentUserId());
        log.info("[Performance] DeleteCategory API id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:product:priceList"})
    @GetMapping(value={"/price/list"})
    @RateLimiter(name="rate:oa:default")
    public R<?> priceList(@RequestParam String productId) {
        return R.ok((Object)this.productService.findPriceList(productId));
    }

    @SaCheckPermission(value = {"oa:product:priceAdd"})
    @PostMapping(value={"/price/save"})
    @RateLimiter(name="rate:oa:default")
    public R<?> savePrice(@RequestBody OaProductPricePO price) {
        long start = System.currentTimeMillis();
        HashMap data = new HashMap(BeanUtil.beanToMap((Object)price, (String[])new String[0]));
        String id = this.productService.savePrice(data, this.getCurrentUserId());
        log.info("[Performance] SavePrice API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)id);
    }

    @SaCheckPermission(value = {"oa:product:priceRemove"})
    @DeleteMapping(value={"/price/delete/{id}"})
    @RateLimiter(name="rate:oa:default")
    public R<?> deletePrice(@PathVariable String id) {
        long start = System.currentTimeMillis();
        this.productService.deletePrice(id, this.getCurrentUserId());
        log.info("[Performance] DeletePrice API id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:product:orderList"})
    @GetMapping(value={"/order/list"})
    @RateLimiter(name="rate:oa:default")
    public R<?> orderList(@RequestParam(required=false) String keyword, @RequestParam(required=false) String status, @RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        return R.ok((Object) OaPageCompat.toMpPage(this.productService.findOrderPage(keyword, status, pageNo, pageSize)));
    }

    @SaCheckPermission(value = {"oa:product:orderAdd"})
    @PostMapping(value={"/order/create"})
    @RateLimiter(name="rate:oa:default")
    public R<?> createOrder(@RequestBody OaProductOrderPO order) {
        long start = System.currentTimeMillis();
        HashMap data = new HashMap(BeanUtil.beanToMap((Object)order, (String[])new String[0]));
        String id = this.productService.createOrder(data, this.getCurrentUserId());
        log.info("[Performance] CreateOrder API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)id);
    }

    @SaCheckPermission(value = {"oa:product:orderStatus"})
    @PutMapping(value={"/order/status/{id}"})
    @RateLimiter(name="rate:oa:default")
    public R<?> updateOrderStatus(@PathVariable String id, @RequestParam String status, @RequestParam(required=false) String payMethod) {
        long start = System.currentTimeMillis();
        this.productService.updateOrderStatus(id, status, this.getCurrentUserId());
        log.info("[Performance] UpdateOrderStatus API id={}, status={}, cost={}ms", new Object[]{id, status, System.currentTimeMillis() - start});
        return R.ok();
    }

    private String getCurrentUserId() {
        // 原实现把操作人固定为 "1"（租户管理员 userId），
        // 叠加 /fe/oa-c/** 的匿名放行，匿名请求能以管理员身份改订单状态，且所有留痕都记成 1 号用户。
        // 改为取真实登录人，取不到即抛 NotLoginException（401）：
        // 「取不到登录人」不等于「用管理员继续」。
        Long userId = SecurityContext.getCurrentUserIdOrNull();
        if (userId == null) {
            throw NotLoginException.newInstance(StpUtil.getLoginType(),
                "not-login", "未登录或登录状态已失效", null);
        }
        return userId.toString();
    }

    @Generated
    public CommunityOaProductController(OaProductDomainService productService) {
        this.productService = productService;
    }
}
