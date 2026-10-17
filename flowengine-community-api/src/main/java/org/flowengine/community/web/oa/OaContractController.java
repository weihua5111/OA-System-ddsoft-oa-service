/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.baomidou.mybatisplus.core.metadata.IPage
 *  io.github.resilience4j.ratelimiter.annotation.RateLimiter
 *  lombok.Generated
 *  org.flowengine.common.core.domain.R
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

import com.baomidou.mybatisplus.core.metadata.IPage;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.oa.service.OaContractService;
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
@RequestMapping(value={"/fe/oa-c/contract"})
public class OaContractController {
    private static final Logger log = LoggerFactory.getLogger(OaContractController.class);
    private final OaContractService contractService;

    @SaCheckPermission(value = {"oa:contract:list"})
    @GetMapping(value={"/list"})
    @RateLimiter(name="rate:oa:contract")
    public R<?> list(@RequestParam(required=false) String keyword, @RequestParam(required=false) String type, @RequestParam(required=false) String status, @RequestParam(required=false) String partyA, @RequestParam(required=false) String partyB, @RequestParam(required=false) String startDate, @RequestParam(required=false) String endDate, @RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        long start = System.currentTimeMillis();
        IPage<Map<String, Object>> page = this.contractService.findContractPage(keyword, status, pageNo, pageSize);
        log.info("[Performance] ContractList API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok(page);
    }

    @SaCheckPermission(value = {"oa:contract:query"})
    @GetMapping(value={"/detail/{id}"})
    @RateLimiter(name="rate:oa:contract")
    public R<?> detail(@PathVariable String id) {
        return R.ok(this.contractService.findContractDetail(id));
    }

    @SaCheckPermission(value = {"oa:contract:add"})
    @PostMapping(value={"/create"})
    @RateLimiter(name="rate:oa:contract")
    public R<?> create(@RequestBody Map<String, Object> params) {
        this.contractService.createContract(params);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:contract:edit"})
    @PutMapping(value={"/update/{id}"})
    @RateLimiter(name="rate:oa:contract")
    public R<?> update(@PathVariable String id, @RequestBody Map<String, Object> params) {
        this.contractService.updateContract(id, params);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:contract:remove"})
    @DeleteMapping(value={"/delete/{id}"})
    @RateLimiter(name="rate:oa:contract")
    public R<?> delete(@PathVariable String id) {
        this.contractService.deleteContract(id);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:contract:submit"})
    @PostMapping(value={"/submit/{id}"})
    @RateLimiter(name="rate:oa:contract")
    public R<?> submit(@PathVariable String id) {
        this.contractService.submitContract(id);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:contract:query"})
    @GetMapping(value={"/statistics"})
    @RateLimiter(name="rate:oa:contract")
    public R<?> statistics(@RequestParam(required=false) String startDate, @RequestParam(required=false) String endDate) {
        return R.ok(this.contractService.getContractStatistics(startDate, endDate));
    }

    @SaCheckPermission(value = {"oa:contract:query"})
    @GetMapping(value={"/home/stats"})
    @RateLimiter(name="rate:oa:contract")
    public R<?> homeStats() {
        return R.ok(this.contractService.getHomeStats());
    }

    @SaCheckPermission(value = {"oa:contract:list"})
    @GetMapping(value={"/expiring"})
    @RateLimiter(name="rate:oa:contract")
    public R<?> expiring(@RequestParam(required=false, defaultValue="30") int days, @RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="10") int pageSize) {
        return R.ok(this.contractService.getExpiringContracts(days, pageNo, pageSize));
    }

    @SaCheckPermission(value = {"oa:contract:list"})
    @GetMapping(value={"/overdue"})
    @RateLimiter(name="rate:oa:contract")
    public R<?> overdue(@RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        return R.ok(this.contractService.getOverdueContracts(pageNo, pageSize));
    }

    @SaCheckPermission(value = {"oa:contract:remove"})
    @PostMapping(value={"/batch/delete"})
    @RateLimiter(name="rate:oa:contract")
    public R<?> batchDelete(@RequestBody List<String> ids) {
        this.contractService.batchDeleteContracts(ids);
        return R.ok();
    }

    @Generated
    public OaContractController(OaContractService contractService) {
        this.contractService = contractService;
    }
}
