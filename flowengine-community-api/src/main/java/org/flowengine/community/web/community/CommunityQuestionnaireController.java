/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  io.github.resilience4j.ratelimiter.annotation.RateLimiter
 *  jakarta.validation.Valid
 *  lombok.Generated
 *  org.flowengine.common.satoken.utils.LoginHelper
 *  org.flowengine.common.core.domain.R
 *  org.flowengine.community.application.community.service.CommunityService
 *  org.slf4j.Logger
 *  org.slf4j.LoggerFactory
 *  org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor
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
package org.flowengine.community.web.community;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import lombok.Generated;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.community.service.CommunityService;
import org.flowengine.community.config.CommunityIdempotentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController(value="flowengineCommunityQuestionnaireController")
@RequestMapping(value={"/fe/community-c/questionnaire"})
public class CommunityQuestionnaireController {
    private static final Logger log = LoggerFactory.getLogger(CommunityQuestionnaireController.class);
    private final CommunityService communityService;
    private final CommunityIdempotentService idempotentService;
    private final ThreadPoolTaskExecutor communityTaskExecutor;

    @GetMapping(value={"/list"})
    @RateLimiter(name="communityQuestionnaireListLimiter", fallbackMethod="listFallback")
    public R<?> list(@RequestParam(required=false) String keyword, @RequestParam(required=false) Integer state, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        long startTime = System.currentTimeMillis();
        Map result = this.communityService.findQuestionnairePage(keyword, state, pageNo, pageSize);
        long duration = System.currentTimeMillis() - startTime;
        log.info("[Questionnaire] \u95ee\u5377\u5217\u8868\u67e5\u8be2\u6210\u529f, keyword={}, state={}, pageNo={}, duration={}ms", new Object[]{keyword, state, pageNo, duration});
        return R.ok((Object)result);
    }

    @GetMapping(value={"/detail/{id}"})
    @RateLimiter(name="communityQuestionnaireDetailLimiter", fallbackMethod="detailFallback")
    public R<?> detail(@PathVariable Long id) {
        long startTime = System.currentTimeMillis();
        Map result = this.communityService.getQuestionnaireDetail(id);
        long duration = System.currentTimeMillis() - startTime;
        log.info("[Questionnaire] \u95ee\u5377\u8be6\u60c5\u67e5\u8be2\u6210\u529f, id={}, duration={}ms", (Object)id, (Object)duration);
        return R.ok((Object)result);
    }

    @GetMapping(value={"/statistics/{id}"})
    @RateLimiter(name="communityQuestionnaireStatLimiter")
    public R<?> statistics(@PathVariable Long id) {
        long startTime = System.currentTimeMillis();
        Map result = this.communityService.getQuestionnaireStatistics(id);
        long duration = System.currentTimeMillis() - startTime;
        log.info("[Questionnaire] \u95ee\u5377\u7edf\u8ba1\u67e5\u8be2\u6210\u529f, id={}, duration={}ms", (Object)id, (Object)duration);
        return R.ok((Object)result);
    }

    @PostMapping(value={"/create"})
    @RateLimiter(name="communityQuestionnaireCreateLimiter", fallbackMethod="createFallback")
    public R<?> create(@Valid @RequestBody Map<String, Object> data) {
        String userId = LoginHelper.getUserId().toString();
        String userName = LoginHelper.getUsername();
        long startTime = System.currentTimeMillis();
        String idempotentKey = "questionnaire:create:" + userId + ":" + data.hashCode();
        if (!this.idempotentService.tryAcquire(idempotentKey, 5)) {
            log.warn("[Questionnaire] \u521b\u5efa\u95ee\u5377\u8bf7\u6c42\u8fc7\u4e8e\u9891\u7e41, userId={}", (Object)userId);
            return R.fail((String)"\u8bf7\u6c42\u8fc7\u4e8e\u9891\u7e41\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
        }
        Long questionnaireId = this.communityService.createQuestionnaire(data, userId, userName);
        long duration = System.currentTimeMillis() - startTime;
        log.info("[Questionnaire] \u521b\u5efa\u95ee\u5377\u6210\u529f, id={}, userId={}, duration={}ms", new Object[]{questionnaireId, userId, duration});
        return R.ok((Object)questionnaireId);
    }

    @PostMapping(value={"/submit"})
    @RateLimiter(name="communityQuestionnaireSubmitLimiter", fallbackMethod="submitFallback")
    public R<?> submit(@Valid @RequestBody Map<String, Object> data) {
        String userId = LoginHelper.getUserId().toString();
        String userName = LoginHelper.getUsername();
        Long questionnaireId = ((Number)data.get("questionnaireId")).longValue();
        long startTime = System.currentTimeMillis();
        String idempotentKey = "questionnaire:submit:" + questionnaireId + ":" + userId;
        if (!this.idempotentService.tryAcquire(idempotentKey, 5)) {
            log.warn("[Questionnaire] \u95ee\u5377\u63d0\u4ea4\u8bf7\u6c42\u8fc7\u4e8e\u9891\u7e41, questionnaireId={}, userId={}", (Object)questionnaireId, (Object)userId);
            return R.fail((String)"\u8bf7\u52ff\u91cd\u590d\u63d0\u4ea4");
        }
        String lockKey = "questionnaire:lock:submit:" + questionnaireId + ":" + userId;
        return this.communityService.submitQuestionnaireWithLock(data, userId, userName, lockKey) ? R.ok() : R.fail((String)"\u63d0\u4ea4\u5931\u8d25\uff0c\u8bf7\u91cd\u8bd5");
    }

    @PostMapping(value={"/publish/{id}"})
    @RateLimiter(name="communityQuestionnairePublishLimiter")
    public R<?> publish(@PathVariable Long id) {
        String userId = LoginHelper.getUserId().toString();
        long startTime = System.currentTimeMillis();
        String lockKey = "questionnaire:lock:publish:" + id;
        boolean success = this.communityService.publishQuestionnaireWithLock(id, userId, lockKey);
        long duration = System.currentTimeMillis() - startTime;
        if (success) {
            log.info("[Questionnaire] \u53d1\u5e03\u95ee\u5377\u6210\u529f, id={}, userId={}, duration={}ms", new Object[]{id, userId, duration});
            return R.ok();
        }
        log.warn("[Questionnaire] \u53d1\u5e03\u95ee\u5377\u5931\u8d25, id={}, userId={}, duration={}ms", new Object[]{id, userId, duration});
        return R.fail((String)"\u53d1\u5e03\u5931\u8d25\uff0c\u95ee\u5377\u53ef\u80fd\u5df2\u53d1\u5e03");
    }

    @PostMapping(value={"/close/{id}"})
    @RateLimiter(name="communityQuestionnaireCloseLimiter")
    public R<?> close(@PathVariable Long id) {
        String userId = LoginHelper.getUserId().toString();
        long startTime = System.currentTimeMillis();
        String lockKey = "questionnaire:lock:close:" + id;
        boolean success = this.communityService.closeQuestionnaireWithLock(id, userId, lockKey);
        long duration = System.currentTimeMillis() - startTime;
        if (success) {
            log.info("[Questionnaire] \u5173\u95ed\u95ee\u5377\u6210\u529f, id={}, userId={}, duration={}ms", new Object[]{id, userId, duration});
            return R.ok();
        }
        log.warn("[Questionnaire] \u5173\u95ed\u95ee\u5377\u5931\u8d25, id={}, userId={}, duration={}ms", new Object[]{id, userId, duration});
        return R.fail((String)"\u5173\u95ed\u5931\u8d25");
    }

    @PostMapping(value={"/delete/{id}"})
    @RateLimiter(name="communityQuestionnaireDeleteLimiter")
    public R<?> delete(@PathVariable Long id) {
        String userId = LoginHelper.getUserId().toString();
        long startTime = System.currentTimeMillis();
        String lockKey = "questionnaire:lock:delete:" + id;
        boolean success = this.communityService.deleteQuestionnaireWithLock(id, userId, lockKey);
        long duration = System.currentTimeMillis() - startTime;
        if (success) {
            log.info("[Questionnaire] \u5220\u9664\u95ee\u5377\u6210\u529f, id={}, userId={}, duration={}ms", new Object[]{id, userId, duration});
            CompletableFuture.runAsync(() -> this.communityService.evictQuestionnaireCache(id), (Executor)this.communityTaskExecutor);
            return R.ok();
        }
        log.warn("[Questionnaire] \u5220\u9664\u95ee\u5377\u5931\u8d25, id={}, userId={}, duration={}ms", new Object[]{id, userId, duration});
        return R.fail((String)"\u5220\u9664\u5931\u8d25");
    }

    @GetMapping(value={"/export/{id}"})
    @RateLimiter(name="communityQuestionnaireExportLimiter")
    public R<?> exportData(@PathVariable Long id) {
        String userId = LoginHelper.getUserId().toString();
        log.info("[Questionnaire] \u5f00\u59cb\u5bfc\u51fa\u95ee\u5377, id={}, userId={}", (Object)id, (Object)userId);
        CompletableFuture.runAsync(() -> this.communityService.exportQuestionnaireData(id, userId), (Executor)this.communityTaskExecutor);
        return R.ok((Object)"\u5bfc\u51fa\u4efb\u52a1\u5df2\u63d0\u4ea4\uff0c\u8bf7\u5728\u6d88\u606f\u4e2d\u5fc3\u67e5\u770b");
    }

    public R<?> listFallback(String keyword, Integer state, int pageNo, int pageSize, Throwable ex) {
        log.warn("[Questionnaire] \u95ee\u5377\u5217\u8868\u9650\u6d41\u89e6\u53d1, keyword={}, state={}", (Object)keyword, (Object)state);
        return R.fail((String)"\u7cfb\u7edf\u7e41\u5fd9\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
    }

    public R<?> detailFallback(Long id, Throwable ex) {
        log.warn("[Questionnaire] \u95ee\u5377\u8be6\u60c5\u9650\u6d41\u89e6\u53d1, id={}", (Object)id);
        return R.fail((String)"\u7cfb\u7edf\u7e41\u5fd9\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
    }

    public R<?> createFallback(Map<String, Object> data, Throwable ex) {
        log.warn("[Questionnaire] \u521b\u5efa\u95ee\u5377\u9650\u6d41\u89e6\u53d1");
        return R.fail((String)"\u7cfb\u7edf\u7e41\u5fd9\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
    }

    public R<?> submitFallback(Map<String, Object> data, Throwable ex) {
        log.warn("[Questionnaire] \u63d0\u4ea4\u95ee\u5377\u9650\u6d41\u89e6\u53d1");
        return R.fail((String)"\u7cfb\u7edf\u7e41\u5fd9\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
    }

    @GetMapping(value={"/home/stats"})
    @RateLimiter(name="communityQuestionnaireHomeStatsLimiter")
    public R<?> homeStats() {
        long startTime = System.currentTimeMillis();
        Map result = this.communityService.getQuestionnaireHomeStats();
        long duration = System.currentTimeMillis() - startTime;
        log.info("[Questionnaire] \u9996\u9875\u7edf\u8ba1\u6570\u636e\u67e5\u8be2\u6210\u529f, duration={}ms", (Object)duration);
        return R.ok((Object)result);
    }

    @GetMapping(value={"/home/participated"})
    @RateLimiter(name="communityQuestionnaireParticipatedLimiter", fallbackMethod="homeParticipatedFallback")
    public R<?> homeParticipated(@RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="10") int pageSize) {
        long startTime = System.currentTimeMillis();
        String userId = LoginHelper.getUserId().toString();
        Map result = this.communityService.getQuestionnaireParticipatedList(userId, pageNo, pageSize);
        long duration = System.currentTimeMillis() - startTime;
        log.info("[Questionnaire] \u6211\u53c2\u4e0e\u7684\u95ee\u5377\u67e5\u8be2\u6210\u529f, userId={}, pageNo={}, duration={}ms", new Object[]{userId, pageNo, duration});
        return R.ok((Object)result);
    }

    public R<?> homeParticipatedFallback(int pageNo, int pageSize, Throwable ex) {
        log.warn("[Questionnaire] \u6211\u53c2\u4e0e\u7684\u95ee\u5377\u9650\u6d41\u89e6\u53d1, pageNo={}", (Object)pageNo);
        return R.fail((String)"\u7cfb\u7edf\u7e41\u5fd9\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
    }

    @GetMapping(value={"/home/initiated"})
    @RateLimiter(name="communityQuestionnaireInitiatedLimiter", fallbackMethod="homeInitiatedFallback")
    public R<?> homeInitiated(@RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="10") int pageSize) {
        long startTime = System.currentTimeMillis();
        String userId = LoginHelper.getUserId().toString();
        Map result = this.communityService.getQuestionnaireMyInitiatedList(userId, pageNo, pageSize);
        long duration = System.currentTimeMillis() - startTime;
        log.info("[Questionnaire] \u6211\u53d1\u8d77\u7684\u95ee\u5377\u67e5\u8be2\u6210\u529f, userId={}, pageNo={}, duration={}ms", new Object[]{userId, pageNo, duration});
        return R.ok((Object)result);
    }

    public R<?> homeInitiatedFallback(int pageNo, int pageSize, Throwable ex) {
        log.warn("[Questionnaire] \u6211\u53d1\u8d77\u7684\u95ee\u5377\u9650\u6d41\u89e6\u53d1, pageNo={}", (Object)pageNo);
        return R.fail((String)"\u7cfb\u7edf\u7e41\u5fd9\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
    }

    @GetMapping(value={"/preview/{id}"})
    @RateLimiter(name="communityQuestionnairePreviewLimiter")
    public R<?> preview(@PathVariable Long id) {
        long startTime = System.currentTimeMillis();
        String userId = LoginHelper.getUserId().toString();
        Map result = this.communityService.getQuestionnairePreview(id, userId);
        long duration = System.currentTimeMillis() - startTime;
        log.info("[Questionnaire] \u95ee\u5377\u9884\u89c8\u67e5\u8be2\u6210\u529f, id={}, userId={}, duration={}ms", new Object[]{id, userId, duration});
        return R.ok((Object)result);
    }

    @GetMapping(value={"/participants/{id}"})
    @RateLimiter(name="communityQuestionnaireParticipantsLimiter")
    public R<?> participants(@PathVariable Long id, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        long startTime = System.currentTimeMillis();
        // ✅ R2-C 审计 C-25：传登录态，Service 内校验仅问卷创建本人/管理员可看参与者名单
        String userId = LoginHelper.getUserId().toString();
        Map result = this.communityService.getQuestionnaireParticipants(id, pageNo, pageSize, userId);
        long duration = System.currentTimeMillis() - startTime;
        log.info("[Questionnaire] \u53c2\u4e0e\u8005\u5217\u8868\u67e5\u8be2\u6210\u529f, id={}, pageNo={}, duration={}ms", new Object[]{id, pageNo, duration});
        return R.ok((Object)result);
    }

    @GetMapping(value={"/user-answers/{id}"})
    @RateLimiter(name="communityQuestionnaireUserAnswersLimiter")
    public R<?> userAnswers(@PathVariable Long id) {
        long startTime = System.currentTimeMillis();
        String userId = LoginHelper.getUserId().toString();
        Map result = this.communityService.getUserQuestionnaireAnswers(id, userId);
        long duration = System.currentTimeMillis() - startTime;
        log.info("[Questionnaire] \u7528\u6237\u7b54\u6848\u67e5\u8be2\u6210\u529f, id={}, userId={}, duration={}ms", new Object[]{id, userId, duration});
        return R.ok((Object)result);
    }

    @GetMapping(value={"/question-stats/{id}"})
    @RateLimiter(name="communityQuestionnaireQuestionStatsLimiter")
    public R<?> questionStats(@PathVariable Long id) {
        long startTime = System.currentTimeMillis();
        Map result = this.communityService.getQuestionnaireQuestionStats(id);
        long duration = System.currentTimeMillis() - startTime;
        log.info("[Questionnaire] \u9898\u76ee\u7edf\u8ba1\u67e5\u8be2\u6210\u529f, id={}, duration={}ms", (Object)id, (Object)duration);
        return R.ok((Object)result);
    }

    @PutMapping(value={"/update/{id}"})
    @RateLimiter(name="communityQuestionnaireUpdateLimiter")
    public R<?> update(@PathVariable Long id, @Valid @RequestBody Map<String, Object> data) {
        String userId = LoginHelper.getUserId().toString();
        String userName = LoginHelper.getUsername();
        long startTime = System.currentTimeMillis();
        String idempotentKey = "questionnaire:update:" + id + ":" + userId;
        if (!this.idempotentService.tryAcquire(idempotentKey, 5)) {
            log.warn("[Questionnaire] \u66f4\u65b0\u95ee\u5377\u8bf7\u6c42\u8fc7\u4e8e\u9891\u7e41, id={}, userId={}", (Object)id, (Object)userId);
            return R.fail((String)"\u8bf7\u6c42\u8fc7\u4e8e\u9891\u7e41\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
        }
        boolean success = this.communityService.updateQuestionnaire(id, data, userId, userName);
        long duration = System.currentTimeMillis() - startTime;
        if (success) {
            log.info("[Questionnaire] \u66f4\u65b0\u95ee\u5377\u6210\u529f, id={}, userId={}, duration={}ms", new Object[]{id, userId, duration});
            CompletableFuture.runAsync(() -> this.communityService.evictQuestionnaireCache(id), (Executor)this.communityTaskExecutor);
            return R.ok();
        }
        log.warn("[Questionnaire] \u66f4\u65b0\u95ee\u5377\u5931\u8d25, id={}, userId={}, duration={}ms", new Object[]{id, userId, duration});
        return R.fail((String)"\u66f4\u65b0\u5931\u8d25");
    }

    @DeleteMapping(value={"/remove/{id}"})
    @RateLimiter(name="communityQuestionnaireRemoveLimiter")
    public R<?> remove(@PathVariable Long id) {
        String userId = LoginHelper.getUserId().toString();
        long startTime = System.currentTimeMillis();
        String lockKey = "questionnaire:lock:remove:" + id;
        boolean success = this.communityService.deleteQuestionnaireWithLock(id, userId, lockKey);
        long duration = System.currentTimeMillis() - startTime;
        if (success) {
            log.info("[Questionnaire] \u5220\u9664\u95ee\u5377\u6210\u529f, id={}, userId={}, duration={}ms", new Object[]{id, userId, duration});
            CompletableFuture.runAsync(() -> this.communityService.evictQuestionnaireCache(id), (Executor)this.communityTaskExecutor);
            return R.ok();
        }
        log.warn("[Questionnaire] \u5220\u9664\u95ee\u5377\u5931\u8d25, id={}, userId={}, duration={}ms", new Object[]{id, userId, duration});
        return R.fail((String)"\u5220\u9664\u5931\u8d25");
    }

    @Generated
    public CommunityQuestionnaireController(CommunityService communityService, CommunityIdempotentService idempotentService, ThreadPoolTaskExecutor communityTaskExecutor) {
        this.communityService = communityService;
        this.idempotentService = idempotentService;
        this.communityTaskExecutor = communityTaskExecutor;
    }
}
