/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.baomidou.mybatisplus.core.metadata.IPage
 *  io.github.resilience4j.ratelimiter.annotation.RateLimiter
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
package org.flowengine.community.web.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.oa.dto.TaskMiniAssignDTO;
import org.flowengine.community.application.oa.dto.TaskMiniQueryDTO;
import org.flowengine.community.application.oa.dto.TaskMiniStatusDTO;
import org.flowengine.community.application.oa.dto.TaskMiniUrgeDTO;
import org.flowengine.community.application.oa.service.OaTaskMiniService;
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
@RequestMapping(value={"/fe/oa-c/task-mini"})
public class OaTaskMiniController {
    private static final Logger log = LoggerFactory.getLogger(OaTaskMiniController.class);
    private final OaTaskMiniService taskMiniService;

    @PostMapping(value={"/list"})
    @RateLimiter(name="rate:oa:task")
    public R<?> queryTaskList(@RequestBody(required=false) TaskMiniQueryDTO query) {
        if (query == null) {
            query = new TaskMiniQueryDTO();
        }
        long start = System.currentTimeMillis();
        IPage<Map<String, Object>> page = this.taskMiniService.findTaskMiniPage(query.getKeyword(), query.getStatus(), query.getPriority(), query.getRelatedType(), query.getType(), query.getLabel(), query.getProjectId(), query.getBeginCreateDate(), query.getEndCreateDate(), query.getBeginDeadline(), query.getEndDeadline(), this.getCurrentUserId(), query.getPageNo() != null ? query.getPageNo() : 1, query.getPageSize() != null ? query.getPageSize() : 20);
        log.info("[Performance] QueryTaskList API, cost={}ms, total={}", (Object)(System.currentTimeMillis() - start), (Object)page.getTotal());
        return R.ok(page);
    }

    @PostMapping(value={"/list/all"})
    @RateLimiter(name="rate:oa:task")
    public R<?> queryTaskListAll(@RequestBody(required=false) TaskMiniQueryDTO query) {
        if (query == null) {
            query = new TaskMiniQueryDTO();
        }
        long start = System.currentTimeMillis();
        List<Map<String, Object>> list = this.taskMiniService.findTaskMiniList(query.getKeyword(), query.getStatus(), query.getPriority(), query.getRelatedType(), query.getType(), query.getLabel(), query.getProjectId(), query.getBeginCreateDate(), query.getEndCreateDate(), query.getBeginDeadline(), query.getEndDeadline(), this.getCurrentUserId());
        log.info("[Performance] QueryTaskListAll API, cost={}ms, size={}", (Object)(System.currentTimeMillis() - start), (Object)list.size());
        return R.ok(list);
    }

    @GetMapping(value={"/detail/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> getDetail(@PathVariable String id) {
        long start = System.currentTimeMillis();
        Map<String, Object> task = this.taskMiniService.getById(id);
        log.info("[Performance] GetTaskMiniDetail API, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok(task);
    }

    @GetMapping(value={"/count/stat"})
    @RateLimiter(name="rate:oa:task")
    public R<?> countBySearchType(@RequestParam(required=false) String searcType, @RequestParam(required=false) String relatedType, @RequestParam(required=false) String readFlag) {
        long start = System.currentTimeMillis();
        Map<String, Object> stat = this.taskMiniService.findMiniCountStat(relatedType, this.getCurrentUserId());
        log.info("[Performance] CountBySearchType API, cost={}ms", (Object)(System.currentTimeMillis() - start));
        return R.ok(Collections.singletonMap("data", List.of(stat)));
    }

    @PostMapping(value={"/week"})
    @RateLimiter(name="rate:oa:task")
    public R<?> queryWeeklyView(@RequestBody(required=false) TaskMiniQueryDTO query) {
        if (query == null) {
            query = new TaskMiniQueryDTO();
        }
        long start = System.currentTimeMillis();
        List<Map<String, Object>> list = this.taskMiniService.findWeeklyView(query.getRelatedType(), query.getStatus(), query.getBeginDeadline(), query.getEndDeadline(), this.getCurrentUserId());
        log.info("[Performance] QueryWeeklyView API, cost={}ms, size={}", (Object)(System.currentTimeMillis() - start), (Object)list.size());
        return R.ok(list);
    }

    @PostMapping(value={"/calendar/view"})
    @RateLimiter(name="rate:oa:task")
    public R<?> queryCalendarView(@RequestBody(required=false) TaskMiniQueryDTO query) {
        if (query == null) {
            query = new TaskMiniQueryDTO();
        }
        long start = System.currentTimeMillis();
        List<Map<String, Object>> list = this.taskMiniService.findCalendarView(query.getRelatedType(), query.getBeginDeadline(), query.getEndDeadline(), this.getCurrentUserId());
        log.info("[Performance] QueryCalendarView API, cost={}ms, size={}", (Object)(System.currentTimeMillis() - start), (Object)list.size());
        return R.ok(list);
    }

    @GetMapping(value={"/calendar/count"})
    @RateLimiter(name="rate:oa:task")
    public R<?> getCalendarCount(@RequestParam(required=false) String beginCreateDate, @RequestParam(required=false) String endCreateDate) {
        long start = System.currentTimeMillis();
        LocalDateTime begin = beginCreateDate != null ? LocalDateTime.parse(beginCreateDate) : null;
        LocalDateTime end = endCreateDate != null ? LocalDateTime.parse(endCreateDate) : null;
        int count = this.taskMiniService.findCalendarCount(begin, end, this.getCurrentUserId());
        log.info("[Performance] GetCalendarCount API, cost={}ms, count={}", (Object)(System.currentTimeMillis() - start), (Object)count);
        return R.ok(List.of(Map.of("date", beginCreateDate, "count", count)));
    }

    @PostMapping(value={"/fav"})
    @RateLimiter(name="rate:oa:task")
    public R<?> addFavorite(@RequestParam String orderId) {
        long start = System.currentTimeMillis();
        this.taskMiniService.addFavorite(orderId, this.getCurrentUserId());
        log.info("[Performance] AddFavorite API, taskId={}, cost={}ms", (Object)orderId, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @PostMapping(value={"/cancel/fav"})
    @RateLimiter(name="rate:oa:task")
    public R<?> cancelFavorite(@RequestParam String orderId) {
        long start = System.currentTimeMillis();
        this.taskMiniService.cancelFavorite(orderId, this.getCurrentUserId());
        log.info("[Performance] CancelFavorite API, taskId={}, cost={}ms", (Object)orderId, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @GetMapping(value={"/favorite/list"})
    @RateLimiter(name="rate:oa:task")
    public R<?> searchFavorites(@RequestParam(required=false) String keyword) {
        long start = System.currentTimeMillis();
        List<Map<String, Object>> list = this.taskMiniService.findFavorites(this.getCurrentUserId(), keyword);
        log.info("[Performance] SearchFavorites API, cost={}ms, size={}", (Object)(System.currentTimeMillis() - start), (Object)list.size());
        return R.ok(list);
    }

    @PostMapping(value={"/subscribe"})
    @RateLimiter(name="rate:oa:task")
    public R<?> subscribe(@RequestParam String orderId) {
        long start = System.currentTimeMillis();
        this.taskMiniService.subscribe(orderId, this.getCurrentUserId());
        log.info("[Performance] Subscribe API, taskId={}, cost={}ms", (Object)orderId, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @PostMapping(value={"/cancel/subscribe"})
    @RateLimiter(name="rate:oa:task")
    public R<?> unsubscribe(@RequestParam String orderId) {
        long start = System.currentTimeMillis();
        this.taskMiniService.unsubscribe(orderId, this.getCurrentUserId());
        log.info("[Performance] Unsubscribe API, taskId={}, cost={}ms", (Object)orderId, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @PostMapping(value={"/start"})
    @RateLimiter(name="rate:oa:task")
    public R<?> startTask(@RequestParam String orderId) {
        long start = System.currentTimeMillis();
        this.taskMiniService.startTask(orderId, this.getCurrentUserId());
        log.info("[Performance] StartTask API, taskId={}, cost={}ms", (Object)orderId, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @PostMapping(value={"/finish"})
    @RateLimiter(name="rate:oa:task")
    public R<?> completeTask(@RequestParam String orderId) {
        long start = System.currentTimeMillis();
        this.taskMiniService.finishTask(orderId, this.getCurrentUserId());
        log.info("[Performance] CompleteTask API, taskId={}, cost={}ms", (Object)orderId, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @PostMapping(value={"/pause"})
    @RateLimiter(name="rate:oa:task")
    public R<?> pauseTask(@RequestParam String orderId) {
        long start = System.currentTimeMillis();
        this.taskMiniService.pauseTask(orderId, this.getCurrentUserId());
        log.info("[Performance] PauseTask API, taskId={}, cost={}ms", (Object)orderId, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @PostMapping(value={"/resume"})
    @RateLimiter(name="rate:oa:task")
    public R<?> resumeTask(@RequestParam String orderId) {
        long start = System.currentTimeMillis();
        this.taskMiniService.resumeTask(orderId, this.getCurrentUserId());
        log.info("[Performance] ResumeTask API, taskId={}, cost={}ms", (Object)orderId, (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @PostMapping(value={"/cancelFinish"})
    @RateLimiter(name="rate:oa:task")
    public R<?> cancelFinish(@RequestBody TaskMiniStatusDTO dto) {
        long start = System.currentTimeMillis();
        this.taskMiniService.cancelFinish(String.valueOf(dto.getId()), this.getCurrentUserId());
        log.info("[Performance] CancelFinish API, taskId={}, cost={}ms", (Object)dto.getId(), (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @PostMapping(value={"/assign"})
    @RateLimiter(name="rate:oa:task")
    public R<?> assignTask(@RequestBody TaskMiniAssignDTO dto) {
        long start = System.currentTimeMillis();
        String userIdsStr = dto.getUserIds() != null ? String.join((CharSequence)",", dto.getUserIds()) : null;
        this.taskMiniService.assignTask(String.valueOf(dto.getId()), userIdsStr, dto.getType(), dto.getMemo(), this.getCurrentUserId());
        log.info("[Performance] AssignTask API, taskId={}, cost={}ms", (Object)dto.getId(), (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @PostMapping(value={"/member/remove"})
    @RateLimiter(name="rate:oa:task")
    public R<?> removeTaskMember(@RequestBody TaskMiniAssignDTO dto) {
        long start = System.currentTimeMillis();
        this.taskMiniService.removeTaskMember(String.valueOf(dto.getId()), dto.getUserIds() != null && !dto.getUserIds().isEmpty() ? dto.getUserIds().get(0) : null);
        log.info("[Performance] RemoveTaskMember API, taskId={}, cost={}ms", (Object)dto.getId(), (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @PostMapping(value={"/set/predecessor"})
    @RateLimiter(name="rate:oa:task")
    public R<?> setPredecessor(@RequestParam String orderId, @RequestParam String relatedId) {
        long start = System.currentTimeMillis();
        this.taskMiniService.setPredecessor(orderId, relatedId, this.getCurrentUserId());
        log.info("[Performance] SetPredecessor API, taskId={}, predecessorId={}, cost={}ms", new Object[]{orderId, relatedId, System.currentTimeMillis() - start});
        return R.ok();
    }

    @PostMapping(value={"/set/successor"})
    @RateLimiter(name="rate:oa:task")
    public R<?> setSuccessor(@RequestParam String orderId, @RequestParam String relatedId) {
        long start = System.currentTimeMillis();
        this.taskMiniService.setSuccessor(orderId, relatedId, this.getCurrentUserId());
        log.info("[Performance] SetSuccessor API, taskId={}, successorId={}, cost={}ms", new Object[]{orderId, relatedId, System.currentTimeMillis() - start});
        return R.ok();
    }

    @PostMapping(value={"/set/child"})
    @RateLimiter(name="rate:oa:task")
    public R<?> setChild(@RequestBody Map<String, Object> body) {
        long start = System.currentTimeMillis();
        String taskId = String.valueOf(body.get("id"));
        Object parentObj = body.get("parent");
        String parentId = parentObj != null && parentObj instanceof Map ? String.valueOf(((Map)parentObj).get("id")) : null;
        this.taskMiniService.setChildTask(taskId, parentId, this.getCurrentUserId());
        log.info("[Performance] SetChild API, taskId={}, parentId={}, cost={}ms", new Object[]{taskId, parentId, System.currentTimeMillis() - start});
        return R.ok();
    }

    @PostMapping(value={"/relation/remove"})
    @RateLimiter(name="rate:oa:task")
    public R<?> removeRelation(@RequestBody TaskMiniStatusDTO dto) {
        long start = System.currentTimeMillis();
        this.taskMiniService.removeRelation(String.valueOf(dto.getId()), dto.getUserId(), dto.getStatus() != null ? String.valueOf(dto.getStatus()) : null);
        log.info("[Performance] RemoveRelation API, taskId={}, cost={}ms", (Object)dto.getId(), (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @PostMapping(value={"/parent/remove"})
    @RateLimiter(name="rate:oa:task")
    public R<?> removeParent(@RequestBody TaskMiniStatusDTO dto) {
        long start = System.currentTimeMillis();
        this.taskMiniService.removeParentTask(String.valueOf(dto.getId()), this.getCurrentUserId());
        log.info("[Performance] RemoveParent API, taskId={}, cost={}ms", (Object)dto.getId(), (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    @GetMapping(value={"/tree"})
    @RateLimiter(name="rate:oa:task")
    public R<?> getTree(@RequestParam(required=false) String relatedType) {
        long start = System.currentTimeMillis();
        List<Map<String, Object>> tree = this.taskMiniService.findTaskTree();
        log.info("[Performance] GetTree API, cost={}ms, size={}", (Object)(System.currentTimeMillis() - start), (Object)tree.size());
        return R.ok(tree);
    }

    @GetMapping(value={"/log/list"})
    @RateLimiter(name="rate:oa:task")
    public R<?> getTaskLog(@RequestParam(required=false) String id, @RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        long start = System.currentTimeMillis();
        List<Map<String, Object>> logs = this.taskMiniService.findTaskLogList(id, this.getCurrentUserId(), pageNo, pageSize);
        log.info("[Performance] GetTaskLog API, taskId={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok(Map.of("list", logs, "total", logs.size(), "pageNo", pageNo, "pageSize", pageSize));
    }

    @PostMapping(value={"/urge"})
    @RateLimiter(name="rate:oa:task")
    public R<?> urgeTask(@RequestBody TaskMiniUrgeDTO dto) {
        long start = System.currentTimeMillis();
        String userIdsStr = dto.getUserIds() != null ? String.join((CharSequence)",", dto.getUserIds()) : null;
        this.taskMiniService.urgeTask(String.valueOf(dto.getId()), dto.getOrderId(), userIdsStr, null, null, this.getCurrentUserId());
        log.info("[Performance] UrgeTask API, taskId={}, cost={}ms", (Object)dto.getId(), (Object)(System.currentTimeMillis() - start));
        return R.ok();
    }

    private String getCurrentUserId() {
        return "1";
    }

    @Generated
    public OaTaskMiniController(OaTaskMiniService taskMiniService) {
        this.taskMiniService = taskMiniService;
    }
}
