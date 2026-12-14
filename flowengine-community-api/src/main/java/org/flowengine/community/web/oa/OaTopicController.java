/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.baomidou.mybatisplus.core.metadata.IPage
 *  io.github.resilience4j.ratelimiter.annotation.RateLimiter
 *  lombok.Generated
 *  org.flowengine.common.core.domain.R
 *  org.flowengine.community.domain.service.oa.OaTopicDomainService
 *  org.slf4j.Logger
 *  org.slf4j.LoggerFactory
 *  org.springframework.web.bind.annotation.GetMapping
 *  org.springframework.web.bind.annotation.PathVariable
 *  org.springframework.web.bind.annotation.RequestMapping
 *  org.springframework.web.bind.annotation.RequestParam
 *  org.springframework.web.bind.annotation.RestController
 */
package org.flowengine.community.web.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import lombok.Generated;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.domain.service.oa.OaTopicDomainService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import cn.dev33.satoken.annotation.SaCheckPermission;

@RestController
@RequestMapping(value={"/fe/oa-c/topic"})
public class OaTopicController {
    private static final Logger log = LoggerFactory.getLogger(OaTopicController.class);
    private final OaTopicDomainService topicService;

    @SaCheckPermission(value = {"oa:topic:list"})
    @GetMapping(value={"/list"})
    @RateLimiter(name="rate:oa:topic")
    public R<?> list(@RequestParam(required=false) String keyword, @RequestParam(required=false) String type, @RequestParam(required=false) String status, @RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        long start = System.currentTimeMillis();
        IPage page = OaPageCompat.toMpPage(this.topicService.findTopicPage(keyword, type, status, pageNo, pageSize));
        log.info("[Performance] TopicList API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)page);
    }

    @SaCheckPermission(value = {"oa:topic:query"})
    @GetMapping(value={"/detail/{id}"})
    @RateLimiter(name="rate:oa:topic")
    public R<?> detail(@PathVariable String id) {
        return R.ok((Object)this.topicService.findTopicDetail(id));
    }

    @Generated
    public OaTopicController(OaTopicDomainService topicService) {
        this.topicService = topicService;
    }
}
