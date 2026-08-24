/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.dev33.satoken.annotation.SaCheckPermission
 *  io.swagger.v3.oas.annotations.Operation
 *  io.swagger.v3.oas.annotations.tags.Tag
 *  jakarta.validation.Valid
 *  lombok.Generated
 *  org.flowengine.common.core.domain.R
 *  org.flowengine.common.log.annotation.Log
 *  org.flowengine.common.log.enums.BusinessType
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
package org.flowengine.community.web.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Map;
import lombok.Generated;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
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

@RestController
@RequestMapping(value={"/fe/community-c/admin/ebook"})
@Tag(name="\u793e\u533a\u7535\u5b50\u4e66\u7ba1\u7406", description="\u793e\u533a\u7535\u5b50\u4e66\u540e\u53f0\u7ba1\u7406\u63a5\u53e3")
public class CommunityEbookAdminController {
    private static final Logger log = LoggerFactory.getLogger(CommunityEbookAdminController.class);
    private final CommunityService communityService;
    private final CommunityIdempotentService idempotentService;
    private final ThreadPoolTaskExecutor communityTaskExecutor;

    @GetMapping(value={"/list"})
    @SaCheckPermission(value={"community:ebook:list"})
    @Operation(summary="\u5206\u9875\u67e5\u8be2\u7535\u5b50\u4e66\u5217\u8868", description="\u5206\u9875\u67e5\u8be2\u7535\u5b50\u4e66\u5217\u8868\uff0c\u652f\u6301\u5173\u952e\u8bcd\u3001\u5206\u7c7b\u7b5b\u9009")
    public R<?> list(@RequestParam(required=false) String keyword, @RequestParam(required=false) String categoryId, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        log.info("[Admin-Ebook] \u5206\u9875\u67e5\u8be2\u7535\u5b50\u4e66\u5217\u8868, keyword={}, categoryId={}", (Object)keyword, (Object)categoryId);
        return R.ok((Object)this.communityService.findEbookPage(keyword, categoryId, pageNo, pageSize));
    }

    @GetMapping(value={"/{id}"})
    @SaCheckPermission(value={"community:ebook:query"})
    @Operation(summary="\u83b7\u53d6\u7535\u5b50\u4e66\u8be6\u60c5", description="\u6839\u636eID\u83b7\u53d6\u7535\u5b50\u4e66\u8be6\u60c5")
    public R<?> detail(@PathVariable Long id) {
        log.info("[Admin-Ebook] \u83b7\u53d6\u7535\u5b50\u4e66\u8be6\u60c5, id={}", (Object)id);
        return R.ok((Object)this.communityService.getEbookDetail(id));
    }

    @GetMapping(value={"/{id}/chapter/list"})
    @SaCheckPermission(value={"community:ebook:query"})
    @Operation(summary="\u83b7\u53d6\u7535\u5b50\u4e66\u7ae0\u8282\u5217\u8868", description="\u83b7\u53d6\u7535\u5b50\u4e66\u7684\u7ae0\u8282\u5217\u8868")
    public R<?> chapterList(@PathVariable Long id) {
        log.info("[Admin-Ebook] \u83b7\u53d6\u7535\u5b50\u4e66\u7ae0\u8282\u5217\u8868, id={}", (Object)id);
        return R.ok((Object)this.communityService.getEbookChapterList(id));
    }

    @GetMapping(value={"/chapter/{chapterId}"})
    @SaCheckPermission(value={"community:ebook:query"})
    @Operation(summary="\u83b7\u53d6\u7ae0\u8282\u5185\u5bb9", description="\u83b7\u53d6\u7ae0\u8282\u7684\u8be6\u7ec6\u5185\u5bb9")
    public R<?> chapterContent(@PathVariable Long chapterId) {
        log.info("[Admin-Ebook] \u83b7\u53d6\u7ae0\u8282\u5185\u5bb9, chapterId={}", (Object)chapterId);
        return R.ok((Object)this.communityService.getEbookChapterContent(chapterId));
    }

    @PostMapping
    @SaCheckPermission(value={"community:ebook:add"})
    @Operation(summary="\u65b0\u589e\u7535\u5b50\u4e66", description="\u521b\u5efa\u65b0\u7684\u7535\u5b50\u4e66")
    @Log(title="\u793e\u533a\u7535\u5b50\u4e66", businessType=BusinessType.INSERT)
    public R<?> add(@Valid @RequestBody Map<String, Object> data) {
        log.info("[Admin-Ebook] \u65b0\u589e\u7535\u5b50\u4e66, data={}", data);
        return R.ok((Object)this.communityService.createEbook(data, "admin", "\u7ba1\u7406\u5458"));
    }

    @PutMapping(value={"/{id}"})
    @SaCheckPermission(value={"community:ebook:edit"})
    @Operation(summary="\u4fee\u6539\u7535\u5b50\u4e66", description="\u4fee\u6539\u7535\u5b50\u4e66\u4fe1\u606f")
    @Log(title="\u793e\u533a\u7535\u5b50\u4e66", businessType=BusinessType.UPDATE)
    public R<?> update(@PathVariable Long id, @Valid @RequestBody Map<String, Object> data) {
        log.info("[Admin-Ebook] \u4fee\u6539\u7535\u5b50\u4e66, id={}", (Object)id);
        return this.communityService.updateEbook(id, data, "admin", "\u7ba1\u7406\u5458") ? R.ok() : R.fail((String)"\u4fee\u6539\u5931\u8d25");
    }

    @DeleteMapping(value={"/{id}"})
    @SaCheckPermission(value={"community:ebook:remove"})
    @Operation(summary="\u5220\u9664\u7535\u5b50\u4e66", description="\u5220\u9664\u7535\u5b50\u4e66")
    @Log(title="\u793e\u533a\u7535\u5b50\u4e66", businessType=BusinessType.DELETE)
    public R<?> delete(@PathVariable Long id) {
        log.info("[Admin-Ebook] \u5220\u9664\u7535\u5b50\u4e66, id={}", (Object)id);
        return this.communityService.deleteEbook(id, "admin") ? R.ok() : R.fail((String)"\u5220\u9664\u5931\u8d25");
    }

    @PostMapping(value={"/{id}/publish"})
    @SaCheckPermission(value={"community:ebook:edit"})
    @Operation(summary="\u53d1\u5e03\u7535\u5b50\u4e66", description="\u53d1\u5e03\u7535\u5b50\u4e66")
    @Log(title="\u793e\u533a\u7535\u5b50\u4e66", businessType=BusinessType.UPDATE)
    public R<?> publish(@PathVariable Long id) {
        log.info("[Admin-Ebook] \u53d1\u5e03\u7535\u5b50\u4e66, id={}", (Object)id);
        return this.communityService.publishEbook(id, "admin") ? R.ok() : R.fail((String)"\u53d1\u5e03\u5931\u8d25");
    }

    @PostMapping(value={"/{id}/chapter"})
    @SaCheckPermission(value={"community:ebook:edit"})
    @Operation(summary="\u65b0\u589e\u7ae0\u8282", description="\u4e3a\u7535\u5b50\u4e66\u6dfb\u52a0\u65b0\u7ae0\u8282")
    @Log(title="\u793e\u533a\u7535\u5b50\u4e66\u7ae0\u8282", businessType=BusinessType.INSERT)
    public R<?> addChapter(@PathVariable Long id, @Valid @RequestBody Map<String, Object> data) {
        log.info("[Admin-Ebook] \u65b0\u589e\u7ae0\u8282, ebookId={}", (Object)id);
        return R.ok((Object)this.communityService.createChapter(id, data, "admin", "\u7ba1\u7406\u5458"));
    }

    @PutMapping(value={"/chapter/{chapterId}"})
    @SaCheckPermission(value={"community:ebook:edit"})
    @Operation(summary="\u4fee\u6539\u7ae0\u8282", description="\u4fee\u6539\u7ae0\u8282\u5185\u5bb9")
    @Log(title="\u793e\u533a\u7535\u5b50\u4e66\u7ae0\u8282", businessType=BusinessType.UPDATE)
    public R<?> updateChapter(@PathVariable Long chapterId, @Valid @RequestBody Map<String, Object> data) {
        log.info("[Admin-Ebook] \u4fee\u6539\u7ae0\u8282, chapterId={}", (Object)chapterId);
        return this.communityService.updateChapter(chapterId, data, "admin", "\u7ba1\u7406\u5458") ? R.ok() : R.fail((String)"\u4fee\u6539\u5931\u8d25");
    }

    @DeleteMapping(value={"/chapter/{chapterId}"})
    @SaCheckPermission(value={"community:ebook:edit"})
    @Operation(summary="\u5220\u9664\u7ae0\u8282", description="\u5220\u9664\u7535\u5b50\u4e66\u7ae0\u8282")
    @Log(title="\u793e\u533a\u7535\u5b50\u4e66\u7ae0\u8282", businessType=BusinessType.DELETE)
    public R<?> deleteChapter(@PathVariable Long chapterId) {
        log.info("[Admin-Ebook] \u5220\u9664\u7ae0\u8282, chapterId={}", (Object)chapterId);
        return this.communityService.deleteChapter(chapterId, "admin") ? R.ok() : R.fail((String)"\u5220\u9664\u5931\u8d25");
    }

    @GetMapping(value={"/statistics"})
    @SaCheckPermission(value={"community:ebook:list"})
    @Operation(summary="\u83b7\u53d6\u7535\u5b50\u4e66\u7edf\u8ba1", description="\u83b7\u53d6\u7535\u5b50\u4e66\u7edf\u8ba1\u6570\u636e")
    public R<?> statistics() {
        log.info("[Admin-Ebook] \u83b7\u53d6\u7535\u5b50\u4e66\u7edf\u8ba1");
        return R.ok((Object)this.communityService.getEbookStatistics());
    }

    @Generated
    public CommunityEbookAdminController(CommunityService communityService, CommunityIdempotentService idempotentService, ThreadPoolTaskExecutor communityTaskExecutor) {
        this.communityService = communityService;
        this.idempotentService = idempotentService;
        this.communityTaskExecutor = communityTaskExecutor;
    }
}
