package org.flowengine.community.web.oa;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.security.SecurityContext;
import org.flowengine.community.domain.service.oa.OaContractMgtService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 合同一期管理 Controller（台账 / 签署终止 / 用印 / 收付计划 / 到期逾期）
 *
 * <p>独立前缀 /fe/oa-c/mgt-contract，不改动存量半残合同链；Controller 只转发，规则在服务层。</p>
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/fe/oa-c/mgt-contract")
public class ContractMgtController {

    private final OaContractMgtService contractService;

    // ==================== 台账 ====================

    @SaCheckPermission(value = {"oa:contract:list"})
    @GetMapping("/list")
    @RateLimiter(name = "rate:oa:default")
    public R<?> list(@RequestParam(required = false) String keyword,
                     @RequestParam(required = false) String contractType,
                     @RequestParam(required = false) String status,
                     @RequestParam(required = false) String partyB,
                     @RequestParam(defaultValue = "1") int pageNo,
                     @RequestParam(defaultValue = "20") int pageSize) {
        return R.ok((Object) OaPageCompat.toMpPage(contractService.findPage(keyword, contractType, status, partyB, pageNo, pageSize)));
    }

    @SaCheckPermission(value = {"oa:contract:query"})
    @GetMapping("/detail/{id}")
    @RateLimiter(name = "rate:oa:default")
    public R<?> detail(@PathVariable Long id) {
        return R.ok(contractService.findDetail(id));
    }

    @SaCheckPermission(value = {"oa:contract:add"})
    @PostMapping("/create")
    @RateLimiter(name = "rate:oa:default")
    public R<?> create(@RequestBody Map<String, Object> data) {
        return R.ok("操作成功", contractService.create(data, getCurrentUserId()));
    }

    @SaCheckPermission(value = {"oa:contract:edit"})
    @PutMapping("/update/{id}")
    @RateLimiter(name = "rate:oa:default")
    public R<?> update(@PathVariable Long id, @RequestBody Map<String, Object> data) {
        contractService.update(id, data, getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:contract:remove"})
    @DeleteMapping("/delete/{id}")
    @RateLimiter(name = "rate:oa:default")
    public R<?> delete(@PathVariable Long id) {
        contractService.delete(id, getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:contract:edit"})
    @PostMapping("/{id}/sign")
    @RateLimiter(name = "rate:oa:default")
    public R<?> sign(@PathVariable Long id) {
        contractService.sign(id, getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:contract:edit"})
    @PostMapping("/{id}/activate")
    @RateLimiter(name = "rate:oa:default")
    public R<?> activate(@PathVariable Long id) {
        contractService.activate(id, getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:contract:edit"})
    @PostMapping("/{id}/terminate")
    @RateLimiter(name = "rate:oa:default")
    public R<?> terminate(@PathVariable Long id, @RequestParam(required = false) String reason) {
        contractService.terminate(id, reason, getCurrentUserId());
        return R.ok();
    }

    // ==================== 用印 ====================

    @SaCheckPermission(value = {"oa:contract:query"})
    @GetMapping("/seal/list")
    @RateLimiter(name = "rate:oa:default")
    public R<?> sealList(@RequestParam Long contractId) {
        return R.ok(contractService.sealList(contractId));
    }

    @SaCheckPermission(value = {"oa:contract:add"})
    @PostMapping("/seal/apply")
    @RateLimiter(name = "rate:oa:default")
    public R<?> sealApply(@RequestBody Map<String, Object> data) {
        return R.ok("操作成功", contractService.sealApply(data, getCurrentUserId()));
    }

    @SaCheckPermission(value = {"oa:contract:edit"})
    @PostMapping("/seal/{sealId}/done")
    @RateLimiter(name = "rate:oa:default")
    public R<?> sealDone(@PathVariable Long sealId) {
        contractService.sealDone(sealId, getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:contract:remove"})
    @DeleteMapping("/seal/{sealId}")
    @RateLimiter(name = "rate:oa:default")
    public R<?> sealDelete(@PathVariable Long sealId) {
        contractService.sealDelete(sealId, getCurrentUserId());
        return R.ok();
    }

    // ==================== 收付计划 ====================

    @SaCheckPermission(value = {"oa:contract:query"})
    @GetMapping("/plan/list")
    @RateLimiter(name = "rate:oa:default")
    public R<?> planList(@RequestParam Long contractId) {
        return R.ok(contractService.planList(contractId));
    }

    @SaCheckPermission(value = {"oa:contract:add"})
    @PostMapping("/plan/create")
    @RateLimiter(name = "rate:oa:default")
    public R<?> planCreate(@RequestBody Map<String, Object> data) {
        return R.ok("操作成功", contractService.planCreate(data, getCurrentUserId()));
    }

    @SaCheckPermission(value = {"oa:contract:edit"})
    @PutMapping("/plan/{planId}")
    @RateLimiter(name = "rate:oa:default")
    public R<?> planUpdate(@PathVariable Long planId, @RequestBody Map<String, Object> data) {
        contractService.planUpdate(planId, data, getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:contract:edit"})
    @PostMapping("/plan/{planId}/settle")
    @RateLimiter(name = "rate:oa:default")
    public R<?> planSettle(@PathVariable Long planId, @RequestParam BigDecimal actualAmount) {
        contractService.planSettle(planId, actualAmount, getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:contract:remove"})
    @DeleteMapping("/plan/{planId}")
    @RateLimiter(name = "rate:oa:default")
    public R<?> planDelete(@PathVariable Long planId) {
        contractService.planDelete(planId, getCurrentUserId());
        return R.ok();
    }

    // ==================== 到期 / 逾期 ====================

    @SaCheckPermission(value = {"oa:contract:list"})
    @GetMapping("/expiring")
    @RateLimiter(name = "rate:oa:default")
    public R<?> expiring(@RequestParam(defaultValue = "30") int days,
                         @RequestParam(defaultValue = "1") int pageNo,
                         @RequestParam(defaultValue = "20") int pageSize) {
        return R.ok((Object) OaPageCompat.toMpPage(contractService.expiring(days, pageNo, pageSize)));
    }

    @SaCheckPermission(value = {"oa:contract:list"})
    @GetMapping("/overdue")
    @RateLimiter(name = "rate:oa:default")
    public R<?> overdue(@RequestParam(defaultValue = "1") int pageNo,
                        @RequestParam(defaultValue = "20") int pageSize) {
        return R.ok((Object) OaPageCompat.toMpPage(contractService.overdue(pageNo, pageSize)));
    }

    private String getCurrentUserId() {
        Long userId = SecurityContext.getCurrentUserIdOrNull();
        if (userId == null) {
            throw NotLoginException.newInstance(StpUtil.getLoginType(),
                    "not-login", "未登录或登录状态已失效", null);
        }
        return userId.toString();
    }
}
