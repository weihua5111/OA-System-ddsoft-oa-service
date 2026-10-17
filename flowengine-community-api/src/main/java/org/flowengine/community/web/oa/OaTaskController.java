/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.hutool.core.bean.BeanUtil
 *  com.baomidou.mybatisplus.core.metadata.IPage
 *  io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker
 *  io.github.resilience4j.ratelimiter.annotation.RateLimiter
 *  lombok.Generated
 *  org.flowengine.common.core.domain.R
 *  org.flowengine.common.security.SecurityContext
 *  org.slf4j.Logger
 *  org.slf4j.LoggerFactory
 *  org.springframework.web.bind.annotation.DeleteMapping
 *  org.springframework.web.bind.annotation.GetMapping
 *  org.springframework.web.bind.annotation.PathVariable
 *  org.springframework.web.bind.annotation.PostMapping
 *  org.springframework.web.bind.annotation.PutMapping
 *  org.springframework.web.bind.annotation.RequestBody
 *  org.springframework.web.bind.annotation.RequestMapping
 *  org.springframework.web.bind.annotation.RequestMethod
 *  org.springframework.web.bind.annotation.RequestParam
 *  org.springframework.web.bind.annotation.RestController
 */
package org.flowengine.community.web.oa;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.security.SecurityContext;
import org.flowengine.community.application.oa.dto.TaskMiniAssignDTO;
import org.flowengine.community.application.oa.dto.TaskMiniUrgeDTO;
import org.flowengine.community.application.oa.service.OaTaskMiniService;
import org.flowengine.community.application.oa.service.OaTaskService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import cn.dev33.satoken.annotation.SaCheckPermission;

@RestController(value="flowengineCommunityOaTaskController")
@RequestMapping(value={"/fe/oa-c/task"})
public class OaTaskController {
    private static final Logger log = LoggerFactory.getLogger(OaTaskController.class);
    private final OaTaskService taskService;
    private final OaTaskMiniService taskMiniService;

    @SaCheckPermission(value = {"oa:task:list"})
    @GetMapping(value={"/list"})
    @RateLimiter(name="rate:oa:task", fallbackMethod="rateLimitFallback")
    @CircuitBreaker(name="rate:oa:task", fallbackMethod="circuitBreakerFallback")
    public R<?> list(@RequestParam(required=false) String keyword, @RequestParam(required=false) Integer status, @RequestParam(required=false) Integer priority, @RequestParam(required=false) String joinType, @RequestParam(required=false) List<String> searchUsers, @RequestParam(required=false) String nodeId, @RequestParam(required=false) String projectId, @RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        long start = System.currentTimeMillis();
        IPage<Map<String, Object>> page = this.taskService.findTaskPage(keyword, status, priority, joinType, searchUsers, nodeId, projectId, this.getCurrentUserId(), pageNo, pageSize);
        long cost = System.currentTimeMillis() - start;
        log.info("[Performance] TaskList API, cost={}ms, total={}", (Object)cost, (Object)page.getTotal());
        return R.ok(page);
    }

    @SaCheckPermission(value = {"oa:task:query"})
    @GetMapping(value={"/detail/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> detail(@PathVariable String id) {
        long start = System.currentTimeMillis();
        Map<String, Object> task = this.taskService.findTaskDetail(id);
        long cost = System.currentTimeMillis() - start;
        log.info("[Performance] TaskDetail API id={}, cost={}ms", (Object)id, (Object)cost);
        return R.ok(task);
    }

    @SaCheckPermission(value = {"oa:task:add"})
    @PostMapping(value={"/create"})
    @RateLimiter(name="rate:oa:task")
    public R<?> create(@RequestBody OaTaskCreateDTO dto) {
        long start = System.currentTimeMillis();
        HashMap<String, Object> data = new HashMap<String, Object>(BeanUtil.beanToMap((Object)dto, (String[])new String[0]));
        String id = this.taskService.createTask(data, this.getCurrentUserId());
        long cost = System.currentTimeMillis() - start;
        log.info("[Performance] TaskCreate API, cost={}ms", (Object)cost);
        return R.ok((Object)id);
    }

    @SaCheckPermission(value = {"oa:task:edit"})
    @PutMapping(value={"/update/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> update(@PathVariable Long id, @RequestBody OaTaskCreateDTO dto) {
        long start = System.currentTimeMillis();
        HashMap<String, Object> data = new HashMap<String, Object>(BeanUtil.beanToMap((Object)dto, (String[])new String[0]));
        data.put("id", id);
        this.taskService.updateTask(String.valueOf(id), data, this.getCurrentUserId());
        long cost = System.currentTimeMillis() - start;
        log.info("[Performance] TaskUpdate API id={}, cost={}ms", (Object)id, (Object)cost);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:task:remove"})
    @DeleteMapping(value={"/delete/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> delete(@PathVariable String id) {
        long start = System.currentTimeMillis();
        this.taskService.deleteTask(id, this.getCurrentUserId());
        long cost = System.currentTimeMillis() - start;
        log.info("[Performance] TaskDelete API id={}, cost={}ms", (Object)id, (Object)cost);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:task:query"})
    @GetMapping(value={"/count/stat"})
    @RateLimiter(name="rate:oa:task")
    public R<?> countStat(@RequestParam(required=false) String searchType, @RequestParam(required=false) Integer priority, @RequestParam(required=false) String joinType, @RequestParam(required=false) String title, @RequestParam(required=false) List<String> searchUsers) {
        long start = System.currentTimeMillis();
        Map<String, Object> stat = this.taskService.countTaskStat(this.getCurrentUserId(), searchType, priority, joinType, title, searchUsers);
        long cost = System.currentTimeMillis() - start;
        log.info("[Performance] TaskCountStat API, cost={}ms", (Object)cost);
        return R.ok(stat);
    }

    @SaCheckPermission(value = {"oa:task:statusQuery"})
    @GetMapping(value={"/status/dict"})
    @RateLimiter(name="rate:oa:task")
    public R<?> statusDict() {
        return R.ok(List.of(Map.of("label", "\u5168\u90e8", "value", "0"), Map.of("label", "\u5f85\u5206\u914d", "value", "1"), Map.of("label", "\u672a\u5f00\u59cb", "value", "2"), Map.of("label", "\u8fdb\u884c\u4e2d", "value", "3"), Map.of("label", "\u5df2\u8d85\u65f6", "value", "4"), Map.of("label", "\u5df2\u5b8c\u6210", "value", "5"), Map.of("label", "\u5df2\u6682\u505c", "value", "9")));
    }

    @SaCheckPermission(value = {"oa:task:query"})
    @GetMapping(value={"/type/dict"})
    @RateLimiter(name="rate:oa:task")
    public R<?> typeDict() {
        return R.ok(List.of(Map.of("label", "\u5e38\u89c4\u4efb\u52a1", "value", "normal"), Map.of("label", "\u7d27\u6025\u4efb\u52a1", "value", "urgent"), Map.of("label", "\u9879\u76ee\u4efb\u52a1", "value", "project")));
    }

    @SaCheckPermission(value = {"oa:task:query"})
    @GetMapping(value={"/emergency/dict"})
    @RateLimiter(name="rate:oa:task")
    public R<?> emergencyDict() {
        return R.ok(List.of(Map.of("label", "\u666e\u901a", "value", "normal"), Map.of("label", "\u7d27\u6025", "value", "urgent"), Map.of("label", "\u975e\u5e38\u7d27\u6025", "value", "critical")));
    }

    public R<?> rateLimitFallback(String keyword, Integer status, Integer priority, String joinType, List<String> searchUsers, String nodeId, String projectId, int pageNo, int pageSize, Throwable t) {
        log.warn("Task API rate limit triggered: {}", (Object)t.getMessage());
        return R.fail((int)429, (String)"\u8bf7\u6c42\u8fc7\u4e8e\u9891\u7e41\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
    }

    public R<?> circuitBreakerFallback(String keyword, Integer status, Integer priority, String joinType, List<String> searchUsers, String nodeId, String projectId, int pageNo, int pageSize, Throwable t) {
        log.error("Task API circuit breaker triggered: {}", (Object)t.getMessage());
        return R.fail((int)503, (String)"\u670d\u52a1\u6682\u65f6\u4e0d\u53ef\u7528\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
    }

    @SaCheckPermission(value = {"oa:task:list"})
    @RequestMapping(value={"/mini/list"}, method={RequestMethod.GET, RequestMethod.POST})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniList(@RequestParam(required=false) String keyword, @RequestParam(required=false) Integer status, @RequestParam(required=false) Integer priority, @RequestParam(required=false) String relatedType, @RequestParam(required=false) String type, @RequestParam(required=false) String label, @RequestParam(required=false) String projectId, @RequestParam(required=false) String beginCreateDate, @RequestParam(required=false) String endCreateDate, @RequestParam(required=false) String beginDeadline, @RequestParam(required=false) String endDeadline, @RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize, @RequestBody(required=false) Map<String, Object> body) {
        String qKeyword = this.pickString(keyword, body, "keyword", "title");
        Integer qStatus = this.pickInteger(status, body, "status");
        Integer qPriority = this.pickInteger(priority, body, "priority");
        String qRelatedType = this.pickString(relatedType, body, "relatedType");
        String qType = this.pickString(type, body, "type");
        String qLabel = this.pickString(label, body, "label");
        String qProjectId = this.pickString(projectId, body, "projectId");
        String qBeginCreateDate = this.pickString(beginCreateDate, body, "beginCreateDate");
        String qEndCreateDate = this.pickString(endCreateDate, body, "endCreateDate");
        String qBeginDeadline = this.pickString(beginDeadline, body, "beginDeadline");
        String qEndDeadline = this.pickString(endDeadline, body, "endDeadline");
        int qPageNo = this.pickInteger(pageNo, body, "pageNo") == null ? pageNo : this.pickInteger(pageNo, body, "pageNo");
        int qPageSize = this.pickInteger(pageSize, body, "pageSize") == null ? pageSize : this.pickInteger(pageSize, body, "pageSize");
        IPage<Map<String, Object>> page = this.taskMiniService.findTaskMiniPage(qKeyword, qStatus, qPriority, qRelatedType, qType, qLabel, qProjectId, this.parseDateTime(qBeginCreateDate, true), this.parseDateTime(qEndCreateDate, false), this.parseDateTime(qBeginDeadline, true), this.parseDateTime(qEndDeadline, false), this.getCurrentUserId(), qPageNo, qPageSize);
        return R.ok(page);
    }

    @SaCheckPermission(value = {"oa:task:query"})
    @GetMapping(value={"/mini/detail/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniDetail(@PathVariable String id) {
        Map<String, Object> task = this.taskMiniService.getById(id);
        return task != null ? R.ok(task) : R.fail((String)"\u4efb\u52a1\u4e0d\u5b58\u5728");
    }

    @SaCheckPermission(value = {"oa:task:query"})
    @GetMapping(value={"/mini/count/stat"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniCountStat(@RequestParam(required=false) String searchType, @RequestParam(required=false) String relatedType) {
        Map<String, Object> stat = this.taskMiniService.findMiniCountStat(relatedType, this.getCurrentUserId());
        return R.ok(stat);
    }

    @SaCheckPermission(value = {"oa:task:start"})
    @GetMapping(value={"/mini/start/{orderId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniStart(@PathVariable String orderId) {
        long start = System.currentTimeMillis();
        this.taskMiniService.startTask(orderId, this.getCurrentUserId());
        log.info("[Performance] Mini task start, orderId={}, cost={}ms", (Object)orderId, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:task:pause"})
    @GetMapping(value={"/mini/pause/{orderId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniPause(@PathVariable String orderId) {
        long start = System.currentTimeMillis();
        this.taskMiniService.pauseTask(orderId, this.getCurrentUserId());
        log.info("[Performance] Mini task pause, orderId={}, cost={}ms", (Object)orderId, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:task:resume"})
    @GetMapping(value={"/mini/resume/{orderId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniResume(@PathVariable String orderId) {
        long start = System.currentTimeMillis();
        this.taskMiniService.resumeTask(orderId, this.getCurrentUserId());
        log.info("[Performance] Mini task resume, orderId={}, cost={}ms", (Object)orderId, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:task:finish"})
    @GetMapping(value={"/mini/finish/{orderId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniFinish(@PathVariable String orderId) {
        long start = System.currentTimeMillis();
        this.taskMiniService.finishTask(orderId, this.getCurrentUserId());
        log.info("[Performance] Mini task finish, orderId={}, cost={}ms", (Object)orderId, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:task:cancelFinish"})
    @GetMapping(value={"/mini/cancelFinish/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniCancelFinish(@PathVariable String id) {
        long start = System.currentTimeMillis();
        this.taskMiniService.cancelFinish(id, this.getCurrentUserId());
        log.info("[Performance] Mini task cancelFinish, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:task:fav"})
    @PostMapping(value={"/mini/fav/{orderId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniFav(@PathVariable String orderId) {
        this.taskMiniService.addFavorite(orderId, this.getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:task:cancelFav"})
    @DeleteMapping(value={"/mini/cancelFav/{orderId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniCancelFav(@PathVariable String orderId) {
        this.taskMiniService.cancelFavorite(orderId, this.getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:task:subscribe"})
    @PostMapping(value={"/mini/subscribe/{orderId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniSubscribe(@PathVariable String orderId) {
        this.taskMiniService.subscribe(orderId, this.getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:task:cancelSubscribe"})
    @DeleteMapping(value={"/mini/cancelSubscribe/{orderId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniCancelSubscribe(@PathVariable String orderId) {
        this.taskMiniService.unsubscribe(orderId, this.getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:task:assign"})
    @PostMapping(value={"/mini/assign"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniAssign(@RequestBody TaskMiniAssignDTO dto) {
        long start = System.currentTimeMillis();
        String userIdsStr = dto.getUserIds() != null ? String.join((CharSequence)",", dto.getUserIds()) : null;
        this.taskMiniService.assignTask(dto.getOrderId(), userIdsStr, dto.getType(), dto.getMemo(), this.getCurrentUserId());
        log.info("[Performance] Mini task assign, orderId={}, cost={}ms", (Object)dto.getOrderId(), (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:task:memberRemove"})
    @DeleteMapping(value={"/mini/member"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniRemoveMember(@RequestParam String orderId, @RequestParam String memberUserId) {
        this.taskMiniService.removeTaskMember(orderId, memberUserId);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:task:predecessor"})
    @PostMapping(value={"/mini/predecessor/{orderId}/{relatedId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniSetPredecessor(@PathVariable String orderId, @PathVariable String relatedId) {
        this.taskMiniService.setPredecessor(orderId, relatedId, this.getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:task:successor"})
    @PostMapping(value={"/mini/successor/{orderId}/{relatedId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniSetSuccessor(@PathVariable String orderId, @PathVariable String relatedId) {
        this.taskMiniService.setSuccessor(orderId, relatedId, this.getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:task:relationRemove"})
    @DeleteMapping(value={"/mini/relation"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniRemoveRelation(@RequestParam String orderId, @RequestParam String relatedId, @RequestParam String relatedType) {
        this.taskMiniService.removeRelation(orderId, relatedId, relatedType);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:task:childAdd"})
    @PostMapping(value={"/mini/child/{id}/{parentId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniSetChild(@PathVariable String id, @PathVariable String parentId) {
        this.taskMiniService.setChildTask(id, parentId, this.getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:task:childRemove"})
    @DeleteMapping(value={"/mini/child/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniRemoveChild(@PathVariable String id) {
        this.taskMiniService.removeParentTask(id, this.getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:task:query"})
    @GetMapping(value={"/mini/tree"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniTree(@RequestParam(required=false) String relatedType) {
        List<Map<String, Object>> tree = this.taskMiniService.findTaskTree();
        return R.ok(tree);
    }

    @SaCheckPermission(value = {"oa:task:week"})
    @GetMapping(value={"/mini/week"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniWeek(@RequestParam(required=false) String relatedType, @RequestParam(required=false) Integer status, @RequestParam(required=false) String beginDate, @RequestParam(required=false) String endDate) {
        List<Map<String, Object>> list = this.taskMiniService.findWeeklyView(relatedType, status, this.parseDateTime(beginDate, true), this.parseDateTime(endDate, false), this.getCurrentUserId());
        return R.ok(list);
    }

    @SaCheckPermission(value = {"oa:task:query"})
    @GetMapping(value={"/mini/calendar"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniCalendar(@RequestParam(required=false) String relatedType, @RequestParam(required=false) String beginDate, @RequestParam(required=false) String endDate) {
        List<Map<String, Object>> list = this.taskMiniService.findCalendarView(relatedType, this.parseDateTime(beginDate, true), this.parseDateTime(endDate, false), this.getCurrentUserId());
        return R.ok(list);
    }

    @SaCheckPermission(value = {"oa:task:query"})
    @GetMapping(value={"/mini/calendarCount"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniCalendarCount(@RequestParam(required=false) String beginCreateDate, @RequestParam(required=false) String endCreateDate) {
        int count = this.taskMiniService.findCalendarCount(this.parseDateTime(beginCreateDate, true), this.parseDateTime(endCreateDate, false), this.getCurrentUserId());
        return R.ok((Object)count);
    }

    @SaCheckPermission(value = {"oa:task:logList"})
    @GetMapping(value={"/mini/log/list"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniLogList(@RequestParam(required=false) String taskId, @RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        List<Map<String, Object>> logs = this.taskMiniService.findTaskLogList(taskId, this.getCurrentUserId(), pageNo, pageSize);
        return R.ok(logs);
    }

    @SaCheckPermission(value = {"oa:task:list"})
    @GetMapping(value={"/mini/favorites"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniFavorites(@RequestParam(required=false) String keyword) {
        List<Map<String, Object>> list = this.taskMiniService.findFavorites(this.getCurrentUserId(), keyword);
        return R.ok(list);
    }

    @SaCheckPermission(value = {"oa:task:urge"})
    @PostMapping(value={"/mini/urge"})
    @RateLimiter(name="rate:oa:task")
    public R<?> miniUrge(@RequestBody TaskMiniUrgeDTO dto) {
        long start = System.currentTimeMillis();
        log.info("[Performance] Mini task urge, orderId={}, cost={}ms", (Object)dto.getOrderId(), (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    private LocalDateTime parseDateTime(String dateStr, boolean isStart) {
        if (dateStr == null || dateStr.isEmpty()) {
            return null;
        }
        try {
            LocalDate date = LocalDate.parse(dateStr);
            return isStart ? date.atStartOfDay() : date.atTime(LocalTime.MAX);
        }
        catch (Exception e) {
            return null;
        }
    }

    private String pickString(String requestValue, Map<String, Object> body, String ... keys) {
        if (requestValue != null && !requestValue.isBlank()) {
            return requestValue;
        }
        if (body == null || keys == null) {
            return requestValue;
        }
        for (String key : keys) {
            String str;
            Object value = body.get(key);
            if (value == null || (str = String.valueOf(value).trim()).isEmpty()) continue;
            return str;
        }
        return requestValue;
    }

    private Integer pickInteger(Integer requestValue, Map<String, Object> body, String key) {
        if (body == null || key == null || key.isBlank() || !body.containsKey(key)) {
            return requestValue;
        }
        Object value = body.get(key);
        if (value == null) {
            return requestValue;
        }
        if (value instanceof Number) {
            Number number = (Number)value;
            return number.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        }
        catch (Exception ignored) {
            return requestValue;
        }
    }

    private String getCurrentUserId() {
        // 20261016-chenweihua-安全加固：原实现取不到登录人时兜底返回 "1"（租户管理员），
        // 叠加 /fe/oa-c/** 的匿名放行，等于匿名请求可以管理员身份创建/指派/催办任务。
        // 「取不到登录人」不是「用管理员继续」的理由，这里直接抛 NotLoginException（401）。
        Long userId = SecurityContext.getCurrentUserIdOrNull();
        if (userId == null) {
            throw NotLoginException.newInstance(StpUtil.getLoginType(),
                "not-login", "未登录或登录状态已失效", null);
        }
        return userId.toString();
    }

    @Generated
    public OaTaskController(OaTaskService taskService, OaTaskMiniService taskMiniService) {
        this.taskService = taskService;
        this.taskMiniService = taskMiniService;
    }

    public static class OaTaskCreateDTO {
        private String title;
        private String comment;
        private String memo;
        private Integer priority;
        private String emergenry;
        private String type;
        private Integer workHour;
        private LocalDateTime startDate;
        private LocalDateTime deadline;
        private String executorId;
        private String projectId;
        private String projectStageId;
        private String parentId;
        private String nodeId;
        private String label;
        private String color;
        private Boolean commentType;
        private Boolean isTask;

        @Generated
        public OaTaskCreateDTO() {
        }

        @Generated
        public String getTitle() {
            return this.title;
        }

        @Generated
        public String getComment() {
            return this.comment;
        }

        @Generated
        public String getMemo() {
            return this.memo;
        }

        @Generated
        public Integer getPriority() {
            return this.priority;
        }

        @Generated
        public String getEmergenry() {
            return this.emergenry;
        }

        @Generated
        public String getType() {
            return this.type;
        }

        @Generated
        public Integer getWorkHour() {
            return this.workHour;
        }

        @Generated
        public LocalDateTime getStartDate() {
            return this.startDate;
        }

        @Generated
        public LocalDateTime getDeadline() {
            return this.deadline;
        }

        @Generated
        public String getExecutorId() {
            return this.executorId;
        }

        @Generated
        public String getProjectId() {
            return this.projectId;
        }

        @Generated
        public String getProjectStageId() {
            return this.projectStageId;
        }

        @Generated
        public String getParentId() {
            return this.parentId;
        }

        @Generated
        public String getNodeId() {
            return this.nodeId;
        }

        @Generated
        public String getLabel() {
            return this.label;
        }

        @Generated
        public String getColor() {
            return this.color;
        }

        @Generated
        public Boolean getCommentType() {
            return this.commentType;
        }

        @Generated
        public Boolean getIsTask() {
            return this.isTask;
        }

        @Generated
        public void setTitle(String title) {
            this.title = title;
        }

        @Generated
        public void setComment(String comment) {
            this.comment = comment;
        }

        @Generated
        public void setMemo(String memo) {
            this.memo = memo;
        }

        @Generated
        public void setPriority(Integer priority) {
            this.priority = priority;
        }

        @Generated
        public void setEmergenry(String emergenry) {
            this.emergenry = emergenry;
        }

        @Generated
        public void setType(String type) {
            this.type = type;
        }

        @Generated
        public void setWorkHour(Integer workHour) {
            this.workHour = workHour;
        }

        @Generated
        public void setStartDate(LocalDateTime startDate) {
            this.startDate = startDate;
        }

        @Generated
        public void setDeadline(LocalDateTime deadline) {
            this.deadline = deadline;
        }

        @Generated
        public void setExecutorId(String executorId) {
            this.executorId = executorId;
        }

        @Generated
        public void setProjectId(String projectId) {
            this.projectId = projectId;
        }

        @Generated
        public void setProjectStageId(String projectStageId) {
            this.projectStageId = projectStageId;
        }

        @Generated
        public void setParentId(String parentId) {
            this.parentId = parentId;
        }

        @Generated
        public void setNodeId(String nodeId) {
            this.nodeId = nodeId;
        }

        @Generated
        public void setLabel(String label) {
            this.label = label;
        }

        @Generated
        public void setColor(String color) {
            this.color = color;
        }

        @Generated
        public void setCommentType(Boolean commentType) {
            this.commentType = commentType;
        }

        @Generated
        public void setIsTask(Boolean isTask) {
            this.isTask = isTask;
        }

        @Generated
        public boolean equals(Object o) {
            if (o == this) {
                return true;
            }
            if (!(o instanceof OaTaskCreateDTO)) {
                return false;
            }
            OaTaskCreateDTO other = (OaTaskCreateDTO)o;
            if (!other.canEqual(this)) {
                return false;
            }
            Integer this$priority = this.getPriority();
            Integer other$priority = other.getPriority();
            if (this$priority == null ? other$priority != null : !((Object)this$priority).equals(other$priority)) {
                return false;
            }
            Integer this$workHour = this.getWorkHour();
            Integer other$workHour = other.getWorkHour();
            if (this$workHour == null ? other$workHour != null : !((Object)this$workHour).equals(other$workHour)) {
                return false;
            }
            Boolean this$commentType = this.getCommentType();
            Boolean other$commentType = other.getCommentType();
            if (this$commentType == null ? other$commentType != null : !((Object)this$commentType).equals(other$commentType)) {
                return false;
            }
            Boolean this$isTask = this.getIsTask();
            Boolean other$isTask = other.getIsTask();
            if (this$isTask == null ? other$isTask != null : !((Object)this$isTask).equals(other$isTask)) {
                return false;
            }
            String this$title = this.getTitle();
            String other$title = other.getTitle();
            if (this$title == null ? other$title != null : !this$title.equals(other$title)) {
                return false;
            }
            String this$comment = this.getComment();
            String other$comment = other.getComment();
            if (this$comment == null ? other$comment != null : !this$comment.equals(other$comment)) {
                return false;
            }
            String this$memo = this.getMemo();
            String other$memo = other.getMemo();
            if (this$memo == null ? other$memo != null : !this$memo.equals(other$memo)) {
                return false;
            }
            String this$emergenry = this.getEmergenry();
            String other$emergenry = other.getEmergenry();
            if (this$emergenry == null ? other$emergenry != null : !this$emergenry.equals(other$emergenry)) {
                return false;
            }
            String this$type = this.getType();
            String other$type = other.getType();
            if (this$type == null ? other$type != null : !this$type.equals(other$type)) {
                return false;
            }
            LocalDateTime this$startDate = this.getStartDate();
            LocalDateTime other$startDate = other.getStartDate();
            if (this$startDate == null ? other$startDate != null : !((Object)this$startDate).equals(other$startDate)) {
                return false;
            }
            LocalDateTime this$deadline = this.getDeadline();
            LocalDateTime other$deadline = other.getDeadline();
            if (this$deadline == null ? other$deadline != null : !((Object)this$deadline).equals(other$deadline)) {
                return false;
            }
            String this$executorId = this.getExecutorId();
            String other$executorId = other.getExecutorId();
            if (this$executorId == null ? other$executorId != null : !this$executorId.equals(other$executorId)) {
                return false;
            }
            String this$projectId = this.getProjectId();
            String other$projectId = other.getProjectId();
            if (this$projectId == null ? other$projectId != null : !this$projectId.equals(other$projectId)) {
                return false;
            }
            String this$projectStageId = this.getProjectStageId();
            String other$projectStageId = other.getProjectStageId();
            if (this$projectStageId == null ? other$projectStageId != null : !this$projectStageId.equals(other$projectStageId)) {
                return false;
            }
            String this$parentId = this.getParentId();
            String other$parentId = other.getParentId();
            if (this$parentId == null ? other$parentId != null : !this$parentId.equals(other$parentId)) {
                return false;
            }
            String this$nodeId = this.getNodeId();
            String other$nodeId = other.getNodeId();
            if (this$nodeId == null ? other$nodeId != null : !this$nodeId.equals(other$nodeId)) {
                return false;
            }
            String this$label = this.getLabel();
            String other$label = other.getLabel();
            if (this$label == null ? other$label != null : !this$label.equals(other$label)) {
                return false;
            }
            String this$color = this.getColor();
            String other$color = other.getColor();
            return !(this$color == null ? other$color != null : !this$color.equals(other$color));
        }

        @Generated
        protected boolean canEqual(Object other) {
            return other instanceof OaTaskCreateDTO;
        }

        @Generated
        public int hashCode() {
            int PRIME = 59;
            int result = 1;
            Integer $priority = this.getPriority();
            result = result * 59 + ($priority == null ? 43 : ((Object)$priority).hashCode());
            Integer $workHour = this.getWorkHour();
            result = result * 59 + ($workHour == null ? 43 : ((Object)$workHour).hashCode());
            Boolean $commentType = this.getCommentType();
            result = result * 59 + ($commentType == null ? 43 : ((Object)$commentType).hashCode());
            Boolean $isTask = this.getIsTask();
            result = result * 59 + ($isTask == null ? 43 : ((Object)$isTask).hashCode());
            String $title = this.getTitle();
            result = result * 59 + ($title == null ? 43 : $title.hashCode());
            String $comment = this.getComment();
            result = result * 59 + ($comment == null ? 43 : $comment.hashCode());
            String $memo = this.getMemo();
            result = result * 59 + ($memo == null ? 43 : $memo.hashCode());
            String $emergenry = this.getEmergenry();
            result = result * 59 + ($emergenry == null ? 43 : $emergenry.hashCode());
            String $type = this.getType();
            result = result * 59 + ($type == null ? 43 : $type.hashCode());
            LocalDateTime $startDate = this.getStartDate();
            result = result * 59 + ($startDate == null ? 43 : ((Object)$startDate).hashCode());
            LocalDateTime $deadline = this.getDeadline();
            result = result * 59 + ($deadline == null ? 43 : ((Object)$deadline).hashCode());
            String $executorId = this.getExecutorId();
            result = result * 59 + ($executorId == null ? 43 : $executorId.hashCode());
            String $projectId = this.getProjectId();
            result = result * 59 + ($projectId == null ? 43 : $projectId.hashCode());
            String $projectStageId = this.getProjectStageId();
            result = result * 59 + ($projectStageId == null ? 43 : $projectStageId.hashCode());
            String $parentId = this.getParentId();
            result = result * 59 + ($parentId == null ? 43 : $parentId.hashCode());
            String $nodeId = this.getNodeId();
            result = result * 59 + ($nodeId == null ? 43 : $nodeId.hashCode());
            String $label = this.getLabel();
            result = result * 59 + ($label == null ? 43 : $label.hashCode());
            String $color = this.getColor();
            result = result * 59 + ($color == null ? 43 : $color.hashCode());
            return result;
        }

        @Generated
        public String toString() {
            return "OaTaskController.OaTaskCreateDTO(title=" + this.getTitle() + ", comment=" + this.getComment() + ", memo=" + this.getMemo() + ", priority=" + this.getPriority() + ", emergenry=" + this.getEmergenry() + ", type=" + this.getType() + ", workHour=" + this.getWorkHour() + ", startDate=" + String.valueOf(this.getStartDate()) + ", deadline=" + String.valueOf(this.getDeadline()) + ", executorId=" + this.getExecutorId() + ", projectId=" + this.getProjectId() + ", projectStageId=" + this.getProjectStageId() + ", parentId=" + this.getParentId() + ", nodeId=" + this.getNodeId() + ", label=" + this.getLabel() + ", color=" + this.getColor() + ", commentType=" + this.getCommentType() + ", isTask=" + this.getIsTask() + ")";
        }
    }
}
