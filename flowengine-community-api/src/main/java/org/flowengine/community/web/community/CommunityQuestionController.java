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
 *  org.flowengine.community.infrastructure.community.mapper.QsQuestionMapper
 *  org.springframework.web.bind.annotation.DeleteMapping
 *  org.springframework.web.bind.annotation.GetMapping
 *  org.springframework.web.bind.annotation.PathVariable
 *  org.springframework.web.bind.annotation.PostMapping
 *  org.springframework.web.bind.annotation.PutMapping
 *  org.springframework.web.bind.annotation.RequestBody
 *  org.springframework.web.bind.annotation.RequestHeader
 *  org.springframework.web.bind.annotation.RequestMapping
 *  org.springframework.web.bind.annotation.RequestParam
 *  org.springframework.web.bind.annotation.RestController
 */
package org.flowengine.community.web.community;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import java.io.Serializable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.community.dto.QuestionCreateDTO;
import org.flowengine.community.application.community.service.CommunityService;
import org.flowengine.community.application.community.service.PointsService;
import org.flowengine.community.config.CommunityIdempotentService;
import org.flowengine.community.infrastructure.community.mapper.QsQuestionMapper;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController(value="flowengineCommunityQuestionController")
@RequestMapping(value={"/fe/community-c/question"})
public class CommunityQuestionController {
    private final CommunityService communityService;
    private final CommunityIdempotentService idempotentService;
    private final PointsService pointsService;
    private final QsQuestionMapper questionMapper;

    @PostMapping(value={"/list"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> list(@RequestBody(required=false) Map<String, Object> body) {
        if (body == null) {
            body = new HashMap<String, Object>();
        }
        String keyword = CommunityQuestionController.strVal(body.get("keyword"));
        String category = CommunityQuestionController.strVal(body.get("category"));
        String tag = CommunityQuestionController.strVal(body.get("tags"));
        int pageNo = CommunityQuestionController.intVal(body.get("pageNo"), 1);
        int pageSize = CommunityQuestionController.intVal(body.get("pageSize"), 20);
        return R.ok((Object)this.communityService.findQuestionPage(keyword, category, tag, null, null, null, pageNo, pageSize));
    }

    @GetMapping(value={"/{id}"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> detail(@PathVariable Long id) {
        return R.ok((Object)this.communityService.getQuestionDetail(id));
    }

    @GetMapping(value={"/detail/{id}"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> detailOld(@PathVariable Long id) {
        return R.ok((Object)this.communityService.getQuestionDetail(id));
    }

    @PostMapping
    @RateLimiter(name="communityArticleCreateLimiter")
    public R<?> create(@Valid @RequestBody QuestionCreateDTO dto, @RequestHeader(value="Idempotent-Token", required=false) String token) {
        if (token != null && !token.isBlank() && !this.idempotentService.validateAndConsumeToken("question:publish:" + token)) {
            return R.fail((int)500, (String)"\u8bf7\u6c42\u8fc7\u4e8e\u9891\u7e41\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
        }
        String userId = LoginHelper.getUserId().toString();
        String userName = LoginHelper.getUsername();
        try {
            Long id = this.communityService.publishQuestion(dto, userId, userName, token);
            return R.ok((Object)id);
        }
        catch (IllegalStateException e) {
            return R.fail((int)500, (String)e.getMessage());
        }
    }

    @PostMapping(value={"/publish"})
    @RateLimiter(name="communityArticleCreateLimiter")
    public R<?> publish(@Valid @RequestBody QuestionCreateDTO dto, @RequestHeader(value="Idempotent-Token", required=false) String token) {
        return this.create(dto, token);
    }

    @PutMapping(value={"/{id}"})
    public R<?> update(@PathVariable Long id, @Valid @RequestBody QuestionCreateDTO dto) {
        this.communityService.getQuestionDetail(id);
        return R.ok();
    }

    @DeleteMapping(value={"/{id}"})
    public R<?> delete(@PathVariable Long id) {
        this.questionMapper.deleteById((Serializable)id);
        return R.ok();
    }

    @GetMapping(value={"/my"})
    public R<?> my(@RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        String userId = LoginHelper.getUserId().toString();
        int offset = Math.max(0, (pageNo - 1) * pageSize);
        List list = this.questionMapper.selectByUserId(userId, offset, pageSize);
        int total = this.questionMapper.selectCountByUserId(userId);
        HashMap<String, Object> result = new HashMap<String, Object>();
        result.put("records", list);
        result.put("list", list);
        result.put("total", total);
        result.put("size", pageSize);
        result.put("current", pageNo);
        result.put("pages", (total + pageSize - 1) / pageSize);
        return R.ok(result);
    }

    @PostMapping(value={"/{id}/like"})
    public R<?> like(@PathVariable Long id) {
        this.questionMapper.incrementLikeCount(id);
        return R.ok();
    }

    @DeleteMapping(value={"/{id}/like"})
    public R<?> unlike(@PathVariable Long id) {
        this.questionMapper.decrementLikeCount(id);
        return R.ok();
    }

    @PostMapping(value={"/{id}/collect"})
    public R<?> collect(@PathVariable Long id) {
        this.questionMapper.incrementLikeCount(id);
        return R.ok();
    }

    @DeleteMapping(value={"/{id}/collect"})
    public R<?> uncollect(@PathVariable Long id) {
        this.questionMapper.decrementLikeCount(id);
        return R.ok();
    }

    @GetMapping(value={"/{qid}/answers"})
    public R<?> answers(@PathVariable(value="qid") Long qid, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        this.questionMapper.incrementViewCount(qid);
        return R.ok((Object)this.communityService.findAnswerPage(qid, pageNo, pageSize));
    }

    @PostMapping(value={"/{qid}/answer"})
    public R<?> submitAnswer(@PathVariable(value="qid") Long qid, @RequestBody Map<String, Object> body) {
        String content = CommunityQuestionController.strVal(body == null ? null : body.get("content"));
        if (content == null || content.isBlank()) {
            return R.fail((int)500, (String)"\u56de\u7b54\u5185\u5bb9\u4e0d\u80fd\u4e3a\u7a7a");
        }
        String userId = LoginHelper.getUserId().toString();
        String userName = LoginHelper.getUsername();
        Long answerId = this.communityService.publishAnswer(String.valueOf(qid), null, content, userId, userName, null);
        HashMap<String, Long> result = new HashMap<String, Long>();
        result.put("answerId", answerId);
        result.put("id", answerId);
        return R.ok(result);
    }

    @PostMapping(value={"/answer"})
    public R<?> answerOld(@RequestParam Long questionId, @RequestParam(required=false) Long parentId, @RequestParam String content) {
        String userId = LoginHelper.getUserId().toString();
        String userName = LoginHelper.getUsername();
        this.communityService.publishAnswer(String.valueOf(questionId), parentId == null ? null : String.valueOf(parentId), content, userId, userName, null);
        return R.ok((Object)0L);
    }

    @PostMapping(value={"/{qid}/accept/{aid}"})
    public R<?> accept(@PathVariable(value="qid") Long qid, @PathVariable(value="aid") Long aid) {
        boolean ok = this.communityService.acceptAnswer(qid, aid);
        return ok ? R.ok() : R.fail((int)500, (String)"\u91c7\u7eb3\u5931\u8d25");
    }

    private static String strVal(Object o) {
        return o == null ? null : o.toString();
    }

    private static int intVal(Object o, int def) {
        if (o instanceof Number) {
            Number n = (Number)o;
            return n.intValue();
        }
        if (o == null) {
            return def;
        }
        try {
            return Integer.parseInt(o.toString());
        }
        catch (Exception e) {
            return def;
        }
    }

    @Generated
    public CommunityQuestionController(CommunityService communityService, CommunityIdempotentService idempotentService, PointsService pointsService, QsQuestionMapper questionMapper) {
        this.communityService = communityService;
        this.idempotentService = idempotentService;
        this.pointsService = pointsService;
        this.questionMapper = questionMapper;
    }
}
