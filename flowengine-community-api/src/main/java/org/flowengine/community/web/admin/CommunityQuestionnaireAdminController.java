/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.dev33.satoken.annotation.SaCheckPermission
 *  io.swagger.v3.oas.annotations.Operation
 *  io.swagger.v3.oas.annotations.tags.Tag
 *  lombok.Generated
 *  org.flowengine.common.core.domain.R
 *  org.flowengine.common.log.annotation.Log
 *  org.flowengine.common.log.enums.BusinessType
 *  org.flowengine.community.application.community.service.CommunityService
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
package org.flowengine.community.web.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import lombok.Generated;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import org.flowengine.community.application.community.service.CommunityService;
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

@RestController
@RequestMapping(value={"/fe/community-c/admin/questionnaire"})
@Tag(name="\u793e\u533a\u95ee\u5377\u7ba1\u7406", description="\u793e\u533a\u95ee\u5377\u540e\u53f0\u7ba1\u7406\u63a5\u53e3")
public class CommunityQuestionnaireAdminController {
    private static final Logger log = LoggerFactory.getLogger(CommunityQuestionnaireAdminController.class);
    private final CommunityService communityService;

    @GetMapping(value={"/list"})
    @SaCheckPermission(value={"community:questionnaire:list"})
    @Operation(summary="\u5206\u9875\u67e5\u8be2\u95ee\u5377\u5217\u8868", description="\u5206\u9875\u67e5\u8be2\u95ee\u5377\u5217\u8868\uff0c\u652f\u6301\u5173\u952e\u8bcd\u3001\u72b6\u6001\u7b5b\u9009")
    public R<?> list(@RequestParam(required=false) String keyword, @RequestParam(required=false) Integer state, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        log.info("[Admin-Questionnaire] \u5206\u9875\u67e5\u8be2\u95ee\u5377\u5217\u8868, keyword={}, state={}", (Object)keyword, (Object)state);
        return R.ok((Object)this.communityService.findQuestionnairePage(keyword, state, pageNo, pageSize));
    }

    @GetMapping(value={"/{id}"})
    @SaCheckPermission(value={"community:questionnaire:query"})
    @Operation(summary="\u83b7\u53d6\u95ee\u5377\u8be6\u60c5", description="\u6839\u636eID\u83b7\u53d6\u95ee\u5377\u8be6\u60c5\uff0c\u5305\u542b\u9898\u76ee\u4fe1\u606f")
    public R<?> detail(@PathVariable Long id) {
        log.info("[Admin-Questionnaire] \u83b7\u53d6\u95ee\u5377\u8be6\u60c5, id={}", (Object)id);
        return R.ok((Object)this.communityService.getQuestionnaireDetail(id));
    }

    @PostMapping
    @SaCheckPermission(value={"community:questionnaire:add"})
    @Operation(summary="\u521b\u5efa\u95ee\u5377", description="\u521b\u5efa\u65b0\u95ee\u5377\uff0c\u5305\u542b\u9898\u76ee\u914d\u7f6e")
    @Log(title="\u793e\u533a\u95ee\u5377", businessType=BusinessType.INSERT)
    public R<?> add(@RequestBody Map<String, Object> data) {
        log.info("[Admin-Questionnaire] \u521b\u5efa\u95ee\u5377, data={}", data);
        return R.ok((Object)this.communityService.createQuestionnaire(data, "admin", "\u7ba1\u7406\u5458"));
    }

    @PutMapping(value={"/{id}"})
    @SaCheckPermission(value={"community:questionnaire:edit"})
    @Operation(summary="\u4fee\u6539\u95ee\u5377", description="\u4fee\u6539\u95ee\u5377\u4fe1\u606f\u548c\u9898\u76ee\u914d\u7f6e")
    @Log(title="\u793e\u533a\u95ee\u5377", businessType=BusinessType.UPDATE)
    public R<?> update(@PathVariable Long id, @RequestBody Map<String, Object> data) {
        log.info("[Admin-Questionnaire] \u4fee\u6539\u95ee\u5377, id={}", (Object)id);
        return this.communityService.updateQuestionnaire(id, data, "admin", "\u7ba1\u7406\u5458") ? R.ok() : R.fail((String)"\u4fee\u6539\u5931\u8d25");
    }

    @DeleteMapping(value={"/{id}"})
    @SaCheckPermission(value={"community:questionnaire:remove"})
    @Operation(summary="\u5220\u9664\u95ee\u5377", description="\u5220\u9664\u95ee\u5377")
    @Log(title="\u793e\u533a\u95ee\u5377", businessType=BusinessType.DELETE)
    public R<?> delete(@PathVariable Long id) {
        log.info("[Admin-Questionnaire] \u5220\u9664\u95ee\u5377, id={}", (Object)id);
        return this.communityService.deleteQuestionnaireWithLock(id, "admin", "lock:" + id) ? R.ok() : R.fail((String)"\u5220\u9664\u5931\u8d25");
    }

    @PostMapping(value={"/{id}/publish"})
    @SaCheckPermission(value={"community:questionnaire:edit"})
    @Operation(summary="\u53d1\u5e03\u95ee\u5377", description="\u53d1\u5e03\u95ee\u5377")
    @Log(title="\u793e\u533a\u95ee\u5377", businessType=BusinessType.UPDATE)
    public R<?> publish(@PathVariable Long id) {
        log.info("[Admin-Questionnaire] \u53d1\u5e03\u95ee\u5377, id={}", (Object)id);
        return this.communityService.publishQuestionnaireWithLock(id, "admin", "lock:publish:" + id) ? R.ok() : R.fail((String)"\u53d1\u5e03\u5931\u8d25");
    }

    @PostMapping(value={"/{id}/close"})
    @SaCheckPermission(value={"community:questionnaire:edit"})
    @Operation(summary="\u5173\u95ed\u95ee\u5377", description="\u5173\u95ed\u95ee\u5377")
    @Log(title="\u793e\u533a\u95ee\u5377", businessType=BusinessType.UPDATE)
    public R<?> close(@PathVariable Long id) {
        log.info("[Admin-Questionnaire] \u5173\u95ed\u95ee\u5377, id={}", (Object)id);
        return this.communityService.closeQuestionnaireWithLock(id, "admin", "lock:close:" + id) ? R.ok() : R.fail((String)"\u5173\u95ed\u5931\u8d25");
    }

    @GetMapping(value={"/{id}/statistics"})
    @SaCheckPermission(value={"community:questionnaire:query"})
    @Operation(summary="\u83b7\u53d6\u95ee\u5377\u7edf\u8ba1", description="\u83b7\u53d6\u95ee\u5377\u7edf\u8ba1\u7ed3\u679c")
    public R<?> statistics(@PathVariable Long id) {
        log.info("[Admin-Questionnaire] \u83b7\u53d6\u95ee\u5377\u7edf\u8ba1, id={}", (Object)id);
        return R.ok((Object)this.communityService.getQuestionnaireStatistics(id));
    }

    @GetMapping(value={"/{id}/participants"})
    @SaCheckPermission(value={"community:questionnaire:query"})
    @Operation(summary="\u83b7\u53d6\u95ee\u5377\u53c2\u4e0e\u540d\u5355", description="\u83b7\u53d6\u95ee\u5377\u53c2\u4e0e\u4eba\u5458\u5217\u8868")
    public R<?> participants(@PathVariable Long id, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        log.info("[Admin-Questionnaire] \u83b7\u53d6\u95ee\u5377\u53c2\u4e0e\u540d\u5355, id={}", (Object)id);
        return R.ok((Object)this.communityService.getQuestionnaireParticipants(id, pageNo, pageSize));
    }

    @GetMapping(value={"/{id}/question-stats"})
    @SaCheckPermission(value={"community:questionnaire:query"})
    @Operation(summary="\u83b7\u53d6\u9898\u76ee\u7edf\u8ba1", description="\u83b7\u53d6\u95ee\u5377\u9898\u76ee\u7edf\u8ba1\u7ed3\u679c")
    public R<?> questionStats(@PathVariable Long id) {
        log.info("[Admin-Questionnaire] \u83b7\u53d6\u9898\u76ee\u7edf\u8ba1, id={}", (Object)id);
        return R.ok((Object)this.communityService.getQuestionnaireQuestionStats(id));
    }

    @GetMapping(value={"/statistics"})
    @SaCheckPermission(value={"community:questionnaire:list"})
    @Operation(summary="\u83b7\u53d6\u95ee\u5377\u7edf\u8ba1\u6982\u89c8", description="\u83b7\u53d6\u95ee\u5377\u7edf\u8ba1\u6982\u89c8")
    public R<?> statistics() {
        log.info("[Admin-Questionnaire] \u83b7\u53d6\u95ee\u5377\u7edf\u8ba1\u6982\u89c8");
        return R.ok((Object)this.communityService.getQuestionnaireStatisticsOverview());
    }

    @GetMapping(value={"/export/{id}"})
    @SaCheckPermission(value={"community:questionnaire:query"})
    @Operation(summary="\u5bfc\u51fa\u95ee\u5377\u7ed3\u679c", description="\u5bfc\u51fa\u95ee\u5377\u7ed3\u679c\u4e3aExcel")
    public R<?> export(@PathVariable Long id) {
        log.info("[Admin-Questionnaire] \u5bfc\u51fa\u95ee\u5377\u7ed3\u679c, id={}", (Object)id);
        CompletableFuture.runAsync(() -> this.communityService.exportQuestionnaireData(id, "admin"));
        return R.ok((Object)"\u5bfc\u51fa\u4efb\u52a1\u5df2\u63d0\u4ea4");
    }

    @Generated
    public CommunityQuestionnaireAdminController(CommunityService communityService) {
        this.communityService = communityService;
    }
}
