/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  io.github.resilience4j.ratelimiter.annotation.RateLimiter
 *  lombok.Generated
 *  org.flowengine.common.core.domain.R
 *  org.slf4j.Logger
 *  org.slf4j.LoggerFactory
 *  org.springframework.validation.annotation.Validated
 *  org.springframework.web.bind.annotation.DeleteMapping
 *  org.springframework.web.bind.annotation.GetMapping
 *  org.springframework.web.bind.annotation.PathVariable
 *  org.springframework.web.bind.annotation.PostMapping
 *  org.springframework.web.bind.annotation.PutMapping
 *  org.springframework.web.bind.annotation.RequestBody
 *  org.springframework.web.bind.annotation.RequestMapping
 *  org.springframework.web.bind.annotation.RequestParam
 *  org.springframework.web.bind.annotation.RestController
 *  org.springframework.web.multipart.MultipartFile
 */
package org.flowengine.community.web.oa;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import java.util.Map;
import lombok.Generated;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.oa.dto.ContractEvaluateDTO;
import org.flowengine.community.application.oa.dto.ContractEvaluateQueryDTO;
import org.flowengine.community.application.oa.service.ContractEvaluateService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import cn.dev33.satoken.annotation.SaCheckPermission;

@RestController
@RequestMapping(value={"/fe/oa-c/contract-evaluate"})
@Validated
public class ContractEvaluateController {
    private static final Logger log = LoggerFactory.getLogger(ContractEvaluateController.class);
    private final ContractEvaluateService evaluateService;

    @SaCheckPermission(value = {"oa:contractEvaluate:list"})
    @GetMapping(value={"/list"})
    @RateLimiter(name="rate:contract:evaluate")
    public R<?> list(ContractEvaluateQueryDTO query) {
        log.info("[ContractEvaluate] \u67e5\u8be2\u8bc4\u4ef7\u5217\u8868, contractId={}", (Object)query.getContractId());
        return R.ok((Object)this.evaluateService.findEvaluateList(query));
    }

    @SaCheckPermission(value = {"oa:contractEvaluate:query"})
    @GetMapping(value={"/{id}"})
    @RateLimiter(name="rate:contract:evaluate")
    public R<?> detail(@PathVariable Long id) {
        log.info("[ContractEvaluate] \u67e5\u8be2\u8bc4\u4ef7\u8be6\u60c5, id={}", (Object)id);
        return R.ok((Object)this.evaluateService.findEvaluateById(id));
    }

    @SaCheckPermission(value = {"oa:contractEvaluate:add"})
    @PostMapping
    @RateLimiter(name="rate:contract:evaluate")
    public R<?> create(@Validated @RequestBody ContractEvaluateDTO dto) {
        log.info("[ContractEvaluate] \u521b\u5efa\u8bc4\u4ef7, contractId={}", (Object)dto.getContractId());
        Long id = this.evaluateService.createEvaluate(dto);
        return R.ok((Object)id);
    }

    @SaCheckPermission(value = {"oa:contractEvaluate:edit"})
    @PutMapping(value={"/{id}"})
    @RateLimiter(name="rate:contract:evaluate")
    public R<?> update(@PathVariable Long id, @Validated @RequestBody ContractEvaluateDTO dto) {
        log.info("[ContractEvaluate] \u66f4\u65b0\u8bc4\u4ef7, id={}", (Object)id);
        this.evaluateService.updateEvaluate(id, dto);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:contractEvaluate:remove"})
    @DeleteMapping(value={"/{id}"})
    @RateLimiter(name="rate:contract:evaluate")
    public R<?> delete(@PathVariable Long id) {
        log.info("[ContractEvaluate] \u5220\u9664\u8bc4\u4ef7, id={}", (Object)id);
        this.evaluateService.deleteEvaluate(id);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:contractEvaluate:reply"})
    @PostMapping(value={"/{id}/reply"})
    @RateLimiter(name="rate:contract:evaluate")
    public R<?> reply(@PathVariable Long id, @RequestBody Map<String, String> params) {
        log.info("[ContractEvaluate] \u56de\u590d\u8bc4\u4ef7, id={}", (Object)id);
        this.evaluateService.replyEvaluate(id, params.get("content"));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:contractEvaluate:query"})
    @GetMapping(value={"/stats/{contractId}"})
    @RateLimiter(name="rate:contract:evaluate")
    public R<?> stats(@PathVariable Long contractId) {
        log.info("[ContractEvaluate] \u83b7\u53d6\u8bc4\u4ef7\u7edf\u8ba1, contractId={}", (Object)contractId);
        return R.ok((Object)this.evaluateService.getEvaluateStats(contractId));
    }

    @SaCheckPermission(value = {"oa:contractEvaluate:attachmentQuery"})
    @GetMapping(value={"/attachment/{id}"})
    @RateLimiter(name="rate:contract:evaluate")
    public R<?> attachment(@PathVariable Long id) {
        log.info("[ContractEvaluate] \u83b7\u53d6\u9644\u4ef6, id={}", (Object)id);
        return R.ok(this.evaluateService.getAttachments(id));
    }

    @SaCheckPermission(value = {"oa:contractEvaluate:attachmentAdd"})
    @PostMapping(value={"/attachment/{evaluateId}"})
    @RateLimiter(name="rate:contract:evaluate")
    public R<?> uploadAttachment(@PathVariable Long evaluateId, @RequestParam(value="file") MultipartFile file) {
        log.info("[ContractEvaluate] \u4e0a\u4f20\u9644\u4ef6, evaluateId={}, fileName={}", (Object)evaluateId, (Object)file.getOriginalFilename());
        this.evaluateService.uploadAttachment(evaluateId, file);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:contractEvaluate:attachmentRemove"})
    @DeleteMapping(value={"/attachment/{id}"})
    @RateLimiter(name="rate:contract:evaluate")
    public R<?> deleteAttachment(@PathVariable Long id) {
        log.info("[ContractEvaluate] \u5220\u9664\u9644\u4ef6, id={}", (Object)id);
        this.evaluateService.deleteAttachment(id);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:contractEvaluate:list"})
    @GetMapping(value={"/my"})
    @RateLimiter(name="rate:contract:evaluate")
    public R<?> myEvaluates(ContractEvaluateQueryDTO query) {
        log.info("[ContractEvaluate] \u67e5\u8be2\u6211\u7684\u8bc4\u4ef7");
        return R.ok((Object)this.evaluateService.findMyEvaluates(query));
    }

    @Generated
    public ContractEvaluateController(ContractEvaluateService evaluateService) {
        this.evaluateService = evaluateService;
    }
}
