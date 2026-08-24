/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  io.github.resilience4j.ratelimiter.annotation.RateLimiter
 *  lombok.Generated
 *  org.flowengine.common.core.domain.R
 *  org.flowengine.community.domain.service.oa.OaMeetingExtendDomainService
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

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.domain.service.oa.OaMeetingExtendDomainService;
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
@RequestMapping(value={"/fe/oa-c/meeting-ext"})
public class OaMeetingExtendController {
    private static final Logger log = LoggerFactory.getLogger(OaMeetingExtendController.class);
    private final OaMeetingExtendDomainService extendService;

    @GetMapping(value={"/signin/list/{meetingId}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> signinList(@PathVariable String meetingId) {
        long start = System.currentTimeMillis();
        List list = this.extendService.findSigninList(meetingId);
        log.info("[Performance] MeetingSigninList API, meetingId={}, cost={}ms", (Object)meetingId, (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)list);
    }

    @PostMapping(value={"/signin"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> signin(@RequestBody Map<String, Object> signin) {
        long start = System.currentTimeMillis();
        String id = this.extendService.signin(signin, this.getCurrentUserId());
        log.info("[Performance] MeetingSignin API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)id);
    }

    @GetMapping(value={"/minutes/list"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> minutesList(@RequestParam(required=false) String meetingId) {
        long start = System.currentTimeMillis();
        List list = this.extendService.findMinutesList(meetingId);
        log.info("[Performance] MeetingMinutesList API, meetingId={}, cost={}ms", (Object)meetingId, (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)list);
    }

    @GetMapping(value={"/minutes/detail/{id}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> minutesDetail(@PathVariable String id) {
        return R.ok((Object)this.extendService.findMinutesDetail(id));
    }

    @PostMapping(value={"/minutes/create"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> createMinutes(@RequestBody Map<String, Object> minutes) {
        long start = System.currentTimeMillis();
        String id = this.extendService.createMinutes(minutes, this.getCurrentUserId());
        log.info("[Performance] CreateMinutes API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)id);
    }

    @PutMapping(value={"/minutes/update/{id}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> updateMinutes(@PathVariable String id, @RequestBody Map<String, Object> minutes) {
        long start = System.currentTimeMillis();
        HashMap<String, Object> data = new HashMap<String, Object>(minutes);
        data.put("id", id);
        this.extendService.updateMinutes(id, data, this.getCurrentUserId());
        log.info("[Performance] UpdateMinutes API id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @PostMapping(value={"/minutes/publish/{id}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> publishMinutes(@PathVariable String id) {
        long start = System.currentTimeMillis();
        this.extendService.publishMinutes(id, this.getCurrentUserId());
        log.info("[Performance] PublishMinutes API id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @DeleteMapping(value={"/minutes/delete/{id}"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> deleteMinutes(@PathVariable String id) {
        long start = System.currentTimeMillis();
        this.extendService.deleteMinutes(id, this.getCurrentUserId());
        log.info("[Performance] DeleteMinutes API id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @PostMapping(value={"/notify"})
    @RateLimiter(name="rate:oa:meeting")
    public R<?> notify(@RequestBody Map<String, Object> data) {
        long start = System.currentTimeMillis();
        String meetingId = (String)data.get("meetingId");
        String content = (String)data.getOrDefault("content", "\u60a8\u6709\u4e00\u4e2a\u4f1a\u8bae\u5373\u5c06\u5f00\u59cb\uff0c\u8bf7\u51c6\u65f6\u53c2\u52a0");
        String remindTo = (String)data.get("remindTo");
        HashMap<String, Object> payload = new HashMap<String, Object>();
        payload.put("meetingId", meetingId);
        payload.put("content", content);
        payload.put("remindTo", remindTo);
        Map result = this.extendService.sendMeetingNotification(payload, this.getCurrentUserId());
        log.info("[Performance] MeetingNotify API, meetingId={}, cost={}ms", (Object)meetingId, (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)result);
    }

    private String getCurrentUserId() {
        return "1";
    }

    @Generated
    public OaMeetingExtendController(OaMeetingExtendDomainService extendService) {
        this.extendService = extendService;
    }
}
