package org.flowengine.market.web.hhy;

import cn.dev33.satoken.annotation.SaCheckRole;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.constant.TenantConstants;
import org.flowengine.common.core.domain.R;
import org.flowengine.market.application.hhy.service.BusinessTypeService;
import org.flowengine.market.common.MarketConstants;
import org.flowengine.market.infrastructure.persistence.BusinessTypePO;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 业务类型Controller
 *
 * @author 陈伟华
 */
@Slf4j
@RestController
@RequestMapping("/hhy/business-type")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class BusinessTypeController {

    private final BusinessTypeService businessTypeService;

    /**
     * 获取所有业务类型列表
     */
    @GetMapping("/list")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<List<BusinessTypePO>> list() {
        log.info("[BusinessType] 获取业务类型列表");
        return R.ok(businessTypeService.findAll());
    }

    /**
     * 根据ID获取业务类型
     */
    @GetMapping("/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<BusinessTypePO> get(@PathVariable Long id) {
        log.info("[BusinessType] 获取业务类型详情, id={}", id);
        return R.ok(businessTypeService.findById(id));
    }

    /**
     * 创建业务类型
     */
    @SaCheckRole(TenantConstants.SUPER_ADMIN_ROLE_KEY)
    @PostMapping
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<Long> create(@RequestBody BusinessTypePO businessType) {
        log.info("[BusinessType] 创建业务类型, name={}", businessType.getName());
        return R.ok(businessTypeService.create(businessType));
    }

    /**
     * 更新业务类型
     */
    @SaCheckRole(TenantConstants.SUPER_ADMIN_ROLE_KEY)
    @PutMapping("/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<Void> update(@PathVariable Long id, @RequestBody BusinessTypePO businessType) {
        log.info("[BusinessType] 更新业务类型, id={}", id);
        businessTypeService.update(id, businessType);
        return R.ok();
    }

    /**
     * 删除业务类型
     */
    @SaCheckRole(TenantConstants.SUPER_ADMIN_ROLE_KEY)
    @DeleteMapping("/{id}")
    @RateLimiter(name = MarketConstants.RATE_LIMIT_DEFAULT)
    public R<Void> delete(@PathVariable Long id) {
        log.info("[BusinessType] 删除业务类型, id={}", id);
        businessTypeService.delete(id);
        return R.ok();
    }
}
