/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.dev33.satoken.annotation.SaCheckPermission
 *  io.swagger.v3.oas.annotations.Operation
 *  io.swagger.v3.oas.annotations.tags.Tag
 *  jakarta.validation.Valid
 *  lombok.Generated
 *  org.flowengine.common.satoken.utils.LoginHelper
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
import jakarta.validation.Valid;
import lombok.Generated;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import org.flowengine.community.application.community.dto.QuestionCreateDTO;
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
@RequestMapping(value={"/fe/community-c/admin/question"})
@Tag(name="\u793e\u533a\u95ee\u7b54\u7ba1\u7406", description="\u793e\u533a\u95ee\u7b54\u540e\u53f0\u7ba1\u7406\u63a5\u53e3")
public class CommunityQuestionAdminController {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(CommunityQuestionAdminController.class);
    private final CommunityService communityService;

    @GetMapping(value={"/list"})
    @SaCheckPermission(value={"community:question:list"})
    @Operation(summary="\u5206\u9875\u67e5\u8be2\u95ee\u7b54\u5217\u8868", description="\u5206\u9875\u67e5\u8be2\u95ee\u7b54\u5217\u8868\uff0c\u652f\u6301\u5173\u952e\u8bcd\u3001\u6807\u7b7e\u3001\u72b6\u6001\u7b5b\u9009")
    public R<?> list(@RequestParam(required=false) String keyword, @RequestParam(required=false) String tag, @RequestParam(required=false) String topFlag, @RequestParam(required=false) String eliteFlag, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        log.info("[Admin-Question] \u5206\u9875\u67e5\u8be2\u95ee\u7b54\u5217\u8868, keyword={}, tag={}", (Object)keyword, (Object)tag);
        return R.ok((Object)this.communityService.findQuestionPage(keyword, null, null, tag, topFlag, eliteFlag, pageNo, pageSize));
    }

    @GetMapping(value={"/{id}"})
    @SaCheckPermission(value={"community:question:query"})
    @Operation(summary="\u83b7\u53d6\u95ee\u7b54\u8be6\u60c5", description="\u6839\u636eID\u83b7\u53d6\u95ee\u7b54\u8be6\u60c5")
    public R<?> detail(@PathVariable Long id) {
        log.info("[Admin-Question] \u83b7\u53d6\u95ee\u7b54\u8be6\u60c5, id={}", (Object)id);
        return R.ok((Object)this.communityService.getQuestionDetail(id));
    }

    @PostMapping
    @SaCheckPermission(value={"community:question:add"})
    @Operation(summary="\u53d1\u5e03\u95ee\u9898", description="\u53d1\u5e03\u65b0\u95ee\u9898")
    @Log(title="\u793e\u533a\u95ee\u7b54", businessType=BusinessType.INSERT)
    public R<?> add(@Valid @RequestBody QuestionCreateDTO dto) {
        String userId = this.currentUserId();
        String userName = this.currentUserName();
        String userPhoto = this.currentUserPhoto();
        log.info("[Admin-Question] \u53d1\u5e03\u95ee\u9898, title={}, operator={}", (Object)dto.getTitle(), (Object)userId);
        return R.ok((Object)this.communityService.publishQuestion(dto, userId, userName, userPhoto));
    }

    @PutMapping(value={"/{id}"})
    @SaCheckPermission(value={"community:question:edit"})
    @Operation(summary="\u4fee\u6539\u95ee\u9898", description="\u4fee\u6539\u95ee\u9898\u4fe1\u606f")
    @Log(title="\u793e\u533a\u95ee\u7b54", businessType=BusinessType.UPDATE)
    public R<?> update(@PathVariable Long id, @Valid @RequestBody QuestionCreateDTO dto) {
        String userId = this.currentUserId();
        log.info("[Admin-Question] \u4fee\u6539\u95ee\u9898, id={}, title={}, operator={}", new Object[]{id, dto.getTitle(), userId});
        return this.communityService.updateQuestion(id, dto) ? R.ok() : R.fail((String)"\u4fee\u6539\u5931\u8d25");
    }

    @DeleteMapping(value={"/{id}"})
    @SaCheckPermission(value={"community:question:remove"})
    @Operation(summary="\u5220\u9664\u95ee\u9898", description="\u5220\u9664\u95ee\u9898\uff08\u8f6f\u5220\u9664\uff09")
    @Log(title="\u793e\u533a\u95ee\u7b54", businessType=BusinessType.DELETE)
    public R<?> delete(@PathVariable Long id) {
        String userId = this.currentUserId();
        log.info("[Admin-Question] \u5220\u9664\u95ee\u9898, id={}, operator={}", (Object)id, (Object)userId);
        return this.communityService.deleteQuestion(id, userId) ? R.ok() : R.fail((String)"\u5220\u9664\u5931\u8d25");
    }

    @PutMapping(value={"/top/{id}"})
    @SaCheckPermission(value={"community:question:edit"})
    @Operation(summary="\u95ee\u9898\u7f6e\u9876", description="\u8bbe\u7f6e/\u53d6\u6d88\u95ee\u9898\u7f6e\u9876")
    @Log(title="\u793e\u533a\u95ee\u7b54", businessType=BusinessType.UPDATE)
    public R<?> top(@PathVariable Long id, @RequestParam(defaultValue="1") String topFlag) {
        log.info("[Admin-Question] \u95ee\u9898\u7f6e\u9876, id={}, topFlag={}", (Object)id, (Object)topFlag);
        return this.communityService.updateQuestionTop(id, "1".equals(topFlag)) ? R.ok() : R.fail((String)"\u64cd\u4f5c\u5931\u8d25");
    }

    @PutMapping(value={"/elite/{id}"})
    @SaCheckPermission(value={"community:question:edit"})
    @Operation(summary="\u95ee\u9898\u52a0\u7cbe", description="\u8bbe\u7f6e/\u53d6\u6d88\u95ee\u9898\u52a0\u7cbe")
    @Log(title="\u793e\u533a\u95ee\u7b54", businessType=BusinessType.UPDATE)
    public R<?> elite(@PathVariable Long id, @RequestParam(defaultValue="1") String eliteFlag) {
        log.info("[Admin-Question] \u95ee\u9898\u52a0\u7cbe, id={}, eliteFlag={}", (Object)id, (Object)eliteFlag);
        return this.communityService.updateQuestionElite(id, "1".equals(eliteFlag)) ? R.ok() : R.fail((String)"\u64cd\u4f5c\u5931\u8d25");
    }

    @GetMapping(value={"/answer/list/{questionId}"})
    @SaCheckPermission(value={"community:question:query"})
    @Operation(summary="\u83b7\u53d6\u56de\u7b54\u5217\u8868", description="\u83b7\u53d6\u6307\u5b9a\u95ee\u9898\u7684\u56de\u7b54\u5217\u8868")
    public R<?> answerList(@PathVariable Long questionId, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        log.info("[Admin-Question] \u83b7\u53d6\u56de\u7b54\u5217\u8868, questionId={}", (Object)questionId);
        return R.ok((Object)this.communityService.findAnswerPage(questionId, pageNo, pageSize));
    }

    @PutMapping(value={"/answer/accept/{questionId}/{answerId}"})
    @SaCheckPermission(value={"community:question:edit"})
    @Operation(summary="\u91c7\u7eb3\u56de\u7b54", description="\u91c7\u7eb3\u6307\u5b9a\u56de\u7b54\u4e3a\u6700\u4f73\u7b54\u6848")
    @Log(title="\u793e\u533a\u95ee\u7b54", businessType=BusinessType.UPDATE)
    public R<?> acceptAnswer(@PathVariable Long questionId, @PathVariable Long answerId) {
        log.info("[Admin-Question] \u91c7\u7eb3\u56de\u7b54, questionId={}, answerId={}", (Object)questionId, (Object)answerId);
        return this.communityService.acceptAnswer(questionId, answerId) ? R.ok() : R.fail((String)"\u64cd\u4f5c\u5931\u8d25");
    }

    @DeleteMapping(value={"/answer/{id}"})
    @SaCheckPermission(value={"community:question:remove"})
    @Operation(summary="\u5220\u9664\u56de\u7b54", description="\u5220\u9664\u56de\u7b54")
    @Log(title="\u793e\u533a\u95ee\u7b54\u56de\u7b54", businessType=BusinessType.DELETE)
    public R<?> deleteAnswer(@PathVariable Long id) {
        log.info("[Admin-Question] \u5220\u9664\u56de\u7b54, id={}", (Object)id);
        return this.communityService.deleteAnswer(id) ? R.ok() : R.fail((String)"\u5220\u9664\u5931\u8d25");
    }

    @GetMapping(value={"/statistics"})
    @SaCheckPermission(value={"community:question:list"})
    @Operation(summary="\u83b7\u53d6\u95ee\u7b54\u7edf\u8ba1", description="\u83b7\u53d6\u95ee\u7b54\u7edf\u8ba1\u6570\u636e")
    public R<?> statistics() {
        log.info("[Admin-Question] \u83b7\u53d6\u95ee\u7b54\u7edf\u8ba1");
        return R.ok((Object)this.communityService.getQuestionStatistics());
    }

    private String currentUserId() {
        try {
            return String.valueOf(LoginHelper.getUserId());
        }
        catch (Exception e) {
            throw new IllegalStateException("\u672a\u83b7\u53d6\u5230\u767b\u5f55\u7ba1\u7406\u5458\u4fe1\u606f\uff0c\u8bf7\u5148\u767b\u5f55", e);
        }
    }

    private String currentUserName() {
        try {
            return LoginHelper.getUsername();
        }
        catch (Exception e) {
            throw new IllegalStateException("\u672a\u83b7\u53d6\u5230\u767b\u5f55\u7ba1\u7406\u5458\u4fe1\u606f\uff0c\u8bf7\u5148\u767b\u5f55", e);
        }
    }

    private String currentUserPhoto() {
        return null;
    }

    @Generated
    public CommunityQuestionAdminController(CommunityService communityService) {
        this.communityService = communityService;
    }
}
