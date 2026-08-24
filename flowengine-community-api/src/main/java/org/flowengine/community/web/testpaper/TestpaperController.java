/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.dev33.satoken.annotation.SaCheckLogin
 *  cn.dev33.satoken.stp.StpUtil
 *  io.swagger.v3.oas.annotations.Operation
 *  io.swagger.v3.oas.annotations.tags.Tag
 *  jakarta.validation.Valid
 *  lombok.Generated
 *  org.flowengine.common.core.domain.R
 *  org.slf4j.Logger
 *  org.slf4j.LoggerFactory
 *  org.springframework.web.bind.annotation.GetMapping
 *  org.springframework.web.bind.annotation.PathVariable
 *  org.springframework.web.bind.annotation.PostMapping
 *  org.springframework.web.bind.annotation.RequestBody
 *  org.springframework.web.bind.annotation.RequestMapping
 *  org.springframework.web.bind.annotation.RequestParam
 *  org.springframework.web.bind.annotation.RestController
 */
package org.flowengine.community.web.testpaper;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.Generated;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.testpaper.dto.AnswerSubmitDTO;
import org.flowengine.community.application.testpaper.dto.TestpaperQueryDTO;
import org.flowengine.community.application.testpaper.service.TestpaperService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value={"/fe/edu-c/testpaper"})
@Tag(name="\u8bd5\u5377\u7528\u6237", description="\u8bd5\u5377\u7528\u6237\u53c2\u4e0e\u63a5\u53e3")
public class TestpaperController {
    private static final Logger log = LoggerFactory.getLogger(TestpaperController.class);
    private final TestpaperService testpaperService;

    private String getCurrentUserId() {
        return String.valueOf(StpUtil.getLoginId());
    }

    private String getCurrentUserName() {
        Object loginName = StpUtil.getSession().get("nickName");
        return loginName != null ? loginName.toString() : "\u7528\u6237";
    }

    @GetMapping(value={"/{id}/preview"})
    @SaCheckLogin
    @Operation(summary="\u9884\u89c8\u8bd5\u5377", description="\u9884\u89c8\u8bd5\u5377\uff08\u4e0d\u542b\u7b54\u6848\uff09")
    public R<?> preview(@PathVariable Long id) {
        String userId = this.getCurrentUserId();
        log.info("[Testpaper] \u9884\u89c8\u8bd5\u5377, id={}, userId={}", (Object)id, (Object)userId);
        return R.ok((Object)this.testpaperService.previewTestpaper(id, userId));
    }

    @PostMapping(value={"/submit"})
    @SaCheckLogin
    @Operation(summary="\u63d0\u4ea4\u7b54\u6848", description="\u63d0\u4ea4\u8bd5\u5377\u7b54\u6848")
    public R<?> submit(@Valid @RequestBody AnswerSubmitDTO dto) {
        String userId = this.getCurrentUserId();
        String userName = this.getCurrentUserName();
        log.info("[Testpaper] \u63d0\u4ea4\u7b54\u6848, testpaperId={}, userId={}", (Object)dto.getTestpaperId(), (Object)userId);
        this.testpaperService.submitAnswer(dto, userId, userName);
        return R.ok();
    }

    @GetMapping(value={"/{id}/my-answer"})
    @SaCheckLogin
    @Operation(summary="\u83b7\u53d6\u6211\u7684\u7b54\u6848", description="\u83b7\u53d6\u7528\u6237\u63d0\u4ea4\u7684\u7b54\u6848")
    public R<?> getMyAnswer(@PathVariable Long id, @RequestParam(defaultValue="false") boolean showAnswer) {
        String userId = this.getCurrentUserId();
        log.info("[Testpaper] \u83b7\u53d6\u6211\u7684\u7b54\u6848, testpaperId={}, userId={}", (Object)id, (Object)userId);
        return R.ok(this.testpaperService.getUserAnswer(id, userId, showAnswer));
    }

    @GetMapping(value={"/{id}/ranking"})
    @SaCheckLogin
    @Operation(summary="\u83b7\u53d6\u6392\u540d", description="\u83b7\u53d6\u7528\u6237\u6392\u540d")
    public R<?> ranking(@PathVariable Long id, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        String userId = this.getCurrentUserId();
        log.info("[Testpaper] \u83b7\u53d6\u6392\u540d, testpaperId={}, userId={}", (Object)id, (Object)userId);
        return R.ok((Object)this.testpaperService.getUserRanking(id, userId, pageNo, pageSize));
    }

    @GetMapping(value={"/my-involved"})
    @SaCheckLogin
    @Operation(summary="\u83b7\u53d6\u6211\u53c2\u4e0e\u7684\u8bd5\u5377", description="\u83b7\u53d6\u5f85\u53c2\u4e0e\u7684\u8bd5\u5377\u5217\u8868")
    public R<?> getMyInvolved(@RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        String userId = this.getCurrentUserId();
        log.info("[Testpaper] \u83b7\u53d6\u6211\u53c2\u4e0e\u7684\u8bd5\u5377, userId={}", (Object)userId);
        TestpaperQueryDTO query = new TestpaperQueryDTO(null, 2, pageNo, pageSize);
        return R.ok(this.testpaperService.getMyInvolvedPage(query, userId));
    }

    @GetMapping(value={"/my-completed"})
    @SaCheckLogin
    @Operation(summary="\u83b7\u53d6\u6211\u5df2\u53c2\u4e0e\u7684\u8bd5\u5377", description="\u83b7\u53d6\u5df2\u5b8c\u6210\u7b54\u9898\u7684\u8bd5\u5377\u5217\u8868")
    public R<?> getMyCompleted(@RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        String userId = this.getCurrentUserId();
        log.info("[Testpaper] \u83b7\u53d6\u6211\u5df2\u53c2\u4e0e\u7684\u8bd5\u5377, userId={}", (Object)userId);
        TestpaperQueryDTO query = new TestpaperQueryDTO(null, null, pageNo, pageSize);
        return R.ok(this.testpaperService.getMyAlreadyInvolvedPage(query, userId));
    }

    @GetMapping(value={"/my-created"})
    @SaCheckLogin
    @Operation(summary="\u83b7\u53d6\u6211\u53d1\u8d77\u7684\u8bd5\u5377", description="\u83b7\u53d6\u6211\u521b\u5efa\u7684\u8bd5\u5377\u5217\u8868")
    public R<?> getMyCreated(@RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        String userId = this.getCurrentUserId();
        log.info("[Testpaper] \u83b7\u53d6\u6211\u53d1\u8d77\u7684\u8bd5\u5377, userId={}", (Object)userId);
        TestpaperQueryDTO query = new TestpaperQueryDTO(null, null, pageNo, pageSize);
        return R.ok(this.testpaperService.getMyInitiatedPage(query, userId));
    }

    @GetMapping(value={"/home/statistics"})
    @SaCheckLogin
    @Operation(summary="\u83b7\u53d6\u9996\u9875\u7edf\u8ba1", description="\u83b7\u53d6\u9996\u9875\u7edf\u8ba1\u6570\u636e")
    public R<?> getHomeStatistics() {
        String userId = this.getCurrentUserId();
        log.info("[Testpaper] \u83b7\u53d6\u9996\u9875\u7edf\u8ba1, userId={}", (Object)userId);
        return R.ok((Object)this.testpaperService.getHomeStatistics(userId));
    }

    @Generated
    public TestpaperController(TestpaperService testpaperService) {
        this.testpaperService = testpaperService;
    }
}
