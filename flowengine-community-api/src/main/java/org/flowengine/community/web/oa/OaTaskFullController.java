/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.dev33.satoken.stp.StpUtil
 *  cn.hutool.core.bean.BeanUtil
 *  com.baomidou.mybatisplus.core.metadata.IPage
 *  io.github.resilience4j.ratelimiter.annotation.RateLimiter
 *  jakarta.validation.Valid
 *  lombok.Generated
 *  org.flowengine.common.core.domain.R
 *  org.flowengine.community.application.oa.service.OaTaskFinishService
 *  org.flowengine.community.domain.dto.OaTaskFinishDTO
 *  org.slf4j.Logger
 *  org.slf4j.LoggerFactory
 *  org.springframework.validation.annotation.Validated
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

import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.oa.dto.OaTaskAttachmentDTO;
import org.flowengine.community.application.oa.dto.OaTaskCheckListDTO;
import org.flowengine.community.application.oa.dto.OaTaskCommentDTO;
import org.flowengine.community.application.oa.dto.OaTaskReportDTO;
import org.flowengine.community.application.oa.service.OaTaskAttachmentService;
import org.flowengine.community.application.oa.service.OaTaskCheckListService;
import org.flowengine.community.application.oa.service.OaTaskCommentService;
import org.flowengine.community.application.oa.service.OaTaskFinishService;
import org.flowengine.community.application.oa.service.OaTaskLogService;
import org.flowengine.community.application.oa.service.OaTaskReportService;
import org.flowengine.community.application.oa.service.OaTaskTeamWorkerService;
import org.flowengine.community.domain.dto.OaTaskFinishDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.validation.annotation.Validated;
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
@RequestMapping(value={"/fe/oa-c/task-full"})
@Validated
public class OaTaskFullController {
    private static final Logger log = LoggerFactory.getLogger(OaTaskFullController.class);
    private final OaTaskCommentService commentService;
    private final OaTaskAttachmentService attachmentService;
    private final OaTaskCheckListService checkListService;
    private final OaTaskReportService reportService;
    private final OaTaskFinishService finishService;
    private final OaTaskTeamWorkerService teamWorkerService;
    private final OaTaskLogService logService;

    @GetMapping(value={"/comment/list/{taskId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> getCommentList(@PathVariable String taskId) {
        long start = System.currentTimeMillis();
        List<Map<String, Object>> tree = this.commentService.findCommentTree(taskId);
        log.info("[Performance] TaskComment tree, taskId={}, cost={}ms", (Object)taskId, (Object)(System.currentTimeMillis() - start));
        return R.ok(tree);
    }

    @GetMapping(value={"/comment/page/{taskId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> getCommentPage(@PathVariable String taskId, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        IPage<Map<String, Object>> page = this.commentService.findCommentPage(taskId, pageNo, pageSize);
        return R.ok(page);
    }

    @PostMapping(value={"/comment/create"})
    @RateLimiter(name="rate:oa:task")
    public R<?> createComment(@RequestBody @Valid OaTaskCommentDTO dto) {
        long start = System.currentTimeMillis();
        String userId = this.getCurrentUserId();
        String userName = this.getCurrentUserName();
        String userPhoto = this.getCurrentUserPhoto();
        Map data = BeanUtil.beanToMap((Object)dto, (String[])new String[0]);
        data.put("taskId", dto.getTaskId());
        data.put("comment", dto.getComment());
        if (dto.getAtUserIds() != null) {
            data.put("atUserIds", String.join((CharSequence)",", dto.getAtUserIds()));
        }
        if (dto.getAtUserNames() != null) {
            data.put("atUserNames", String.join((CharSequence)",", dto.getAtUserNames()));
        }
        data.remove("id");
        String id = this.commentService.createComment(data, userId, userName, userPhoto);
        log.info("[Performance] Comment created, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)id);
    }

    @PostMapping(value={"/comment/reply"})
    @RateLimiter(name="rate:oa:task")
    public R<?> replyComment(@RequestBody @Valid OaTaskCommentDTO dto) {
        long start = System.currentTimeMillis();
        String userId = this.getCurrentUserId();
        String userName = this.getCurrentUserName();
        String userPhoto = this.getCurrentUserPhoto();
        Map data = BeanUtil.beanToMap((Object)dto, (String[])new String[0]);
        data.put("comment", dto.getComment());
        data.remove("id");
        String id = this.commentService.replyComment(data, userId, userName, userPhoto);
        log.info("[Performance] Comment replied, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)id);
    }

    @PutMapping(value={"/comment/update/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> updateComment(@PathVariable String id, @Validated @RequestBody OaTaskCommentDTO dto) {
        this.commentService.updateComment(id, dto.getComment(), this.getCurrentUserId());
        return R.ok();
    }

    @DeleteMapping(value={"/comment/delete/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> deleteComment(@PathVariable String id) {
        this.commentService.deleteComment(id, this.getCurrentUserId());
        return R.ok();
    }

    @PostMapping(value={"/comment/like/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> likeComment(@PathVariable String id) {
        this.commentService.likeComment(id);
        return R.ok();
    }

    @DeleteMapping(value={"/comment/unlike/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> unlikeComment(@PathVariable String id) {
        this.commentService.unlikeComment(id);
        return R.ok();
    }

    @GetMapping(value={"/attachment/list/{taskId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> getAttachmentList(@PathVariable String taskId) {
        List<Map<String, Object>> list = this.attachmentService.findAttachmentList(taskId);
        return R.ok(list);
    }

    @PostMapping(value={"/attachment/upload"})
    @RateLimiter(name="rate:oa:task")
    public R<?> uploadAttachment(@RequestBody @Valid OaTaskAttachmentDTO dto) {
        long start = System.currentTimeMillis();
        String userId = this.getCurrentUserId();
        String userName = this.getCurrentUserName();
        Map data = BeanUtil.beanToMap((Object)dto, (String[])new String[0]);
        data.remove("id");
        data.put("taskId", dto.getTaskId());
        data.put("fileName", dto.getFileName());
        data.put("filePath", dto.getFilePath());
        data.put("fileSize", dto.getFileSize());
        data.put("fileType", dto.getFileType());
        String id = this.attachmentService.uploadAttachment(data, userId, userName);
        log.info("[Performance] Attachment uploaded, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)id);
    }

    @DeleteMapping(value={"/attachment/delete/{taskId}/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> deleteAttachment(@PathVariable String taskId, @PathVariable String id) {
        this.attachmentService.deleteAttachment(id, taskId, this.getCurrentUserId());
        return R.ok();
    }

    @DeleteMapping(value={"/attachment/batch/{taskId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> batchDeleteAttachments(@PathVariable String taskId, @RequestBody List<String> ids) {
        this.attachmentService.batchDeleteAttachments(ids, taskId, this.getCurrentUserId());
        return R.ok();
    }

    @GetMapping(value={"/checklist/list/{taskId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> getCheckList(@PathVariable String taskId) {
        List<Map<String, Object>> list = this.checkListService.findCheckList(taskId);
        return R.ok(list);
    }

    @GetMapping(value={"/checklist/progress/{taskId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> getCheckProgress(@PathVariable String taskId) {
        Map<String, Object> progress = this.checkListService.countProgress(taskId);
        return R.ok(progress);
    }

    @PostMapping(value={"/checklist/add"})
    @RateLimiter(name="rate:oa:task")
    public R<?> addCheckItem(@RequestBody @Valid OaTaskCheckListDTO dto) {
        long start = System.currentTimeMillis();
        String userId = this.getCurrentUserId();
        HashMap<String, Object> data = new HashMap<String, Object>();
        data.put("taskId", dto.getTaskId());
        data.put("content", dto.getContent());
        data.put("sort", dto.getSort());
        String id = this.checkListService.addCheckItem(data, userId);
        log.info("[Performance] CheckItem added, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)id);
    }

    @PutMapping(value={"/checklist/update/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> updateCheckItem(@PathVariable String id, @Validated @RequestBody OaTaskCheckListDTO dto) {
        this.checkListService.updateCheckItem(id, dto.getContent(), this.getCurrentUserId());
        return R.ok();
    }

    @PutMapping(value={"/checklist/toggle/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> toggleCheckItem(@PathVariable String id, @RequestParam boolean isChecked) {
        String userId = this.getCurrentUserId();
        String userName = this.getCurrentUserName();
        this.checkListService.toggleCheckItem(id, isChecked, userId, userName);
        return R.ok();
    }

    @DeleteMapping(value={"/checklist/delete/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> deleteCheckItem(@PathVariable String id) {
        this.checkListService.deleteCheckItem(id, this.getCurrentUserId());
        return R.ok();
    }

    @PutMapping(value={"/checklist/reorder"})
    @RateLimiter(name="rate:oa:task")
    public R<?> reorderCheckItems(@Validated @RequestBody List<@Valid OaTaskCheckListDTO> items) {
        List<Map<String, Object>> list = items.stream().map(dto -> {
            Map<String, Object> map = new HashMap<String, Object>();
            map.put("id", dto.getId());
            map.put("taskId", dto.getTaskId());
            map.put("content", dto.getContent());
            map.put("sort", dto.getSort());
            return map;
        }).toList();
        this.checkListService.reorderCheckItems(list, this.getCurrentUserId());
        return R.ok();
    }

    @GetMapping(value={"/report/list/{taskId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> getReportList(@PathVariable String taskId) {
        List<Map<String, Object>> list = this.reportService.findReportList(taskId);
        return R.ok(list);
    }

    @GetMapping(value={"/report/page/{taskId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> getReportPage(@PathVariable String taskId, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        IPage<Map<String, Object>> page = this.reportService.findReportPage(taskId, pageNo, pageSize);
        return R.ok(page);
    }

    @GetMapping(value={"/report/detail/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> getReportDetail(@PathVariable String id) {
        Map<String, Object> report = this.reportService.findReportDetail(id);
        return R.ok(report);
    }

    @PostMapping(value={"/report/create"})
    @RateLimiter(name="rate:oa:task")
    public R<?> createReport(@RequestBody @Valid OaTaskReportDTO dto) {
        long start = System.currentTimeMillis();
        String userId = this.getCurrentUserId();
        String userName = this.getCurrentUserName();
        Map data = BeanUtil.beanToMap((Object)dto, (String[])new String[0]);
        data.put("taskId", dto.getTaskId());
        data.remove("id");
        String id = this.reportService.createReport(data, userId, userName);
        log.info("[Performance] Report created, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)id);
    }

    @PutMapping(value={"/report/update/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> updateReport(@PathVariable String id, @Validated @RequestBody OaTaskReportDTO dto) {
        Map data = BeanUtil.beanToMap((Object)dto, (String[])new String[0]);
        data.remove("id");
        data.remove("taskId");
        this.reportService.updateReport(id, data, this.getCurrentUserId());
        return R.ok();
    }

    @DeleteMapping(value={"/report/delete/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> deleteReport(@PathVariable String id) {
        this.reportService.deleteReport(id, this.getCurrentUserId());
        return R.ok();
    }

    @PostMapping(value={"/report/like/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> likeReport(@PathVariable String id) {
        this.reportService.likeReport(id);
        return R.ok();
    }

    @GetMapping(value={"/finish/list/{taskId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> getFinishList(@PathVariable String taskId) {
        return R.ok((Object)this.finishService.findFinishList(taskId));
    }

    @PostMapping(value={"/finish/submit"})
    @RateLimiter(name="rate:oa:task")
    public R<?> submitFinish(@RequestBody @Valid OaTaskFinishDTO dto) {
        long start = System.currentTimeMillis();
        String userId = this.getCurrentUserId();
        String userName = this.getCurrentUserName();
        String id = this.finishService.submitFinish(dto, userId, userName, null, null, null, null, null);
        log.info("[Performance] Finish submitted, id={}, cost={}ms", (Object)id, (Object)(System.currentTimeMillis() - start));
        return R.ok((Object)id);
    }

    @PutMapping(value={"/finish/audit/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> auditFinish(@PathVariable String id, @RequestBody OaTaskFinishDTO dto) {
        String userId = this.getCurrentUserId();
        String userName = this.getCurrentUserName();
        this.finishService.auditFinish(id, dto.getStatus(), dto.getAuditContent(), dto.getEffPoint(), dto.getQltyPoint(), dto.getTotalPoint(), userId, userName);
        return R.ok();
    }

    private String getCurrentUserId() {
        try {
            return StpUtil.getLoginIdAsString();
        }
        catch (Exception e) {
            return "1";
        }
    }

    private String getCurrentUserName() {
        try {
            return StpUtil.getLoginIdAsString();
        }
        catch (Exception e) {
            return "\u7cfb\u7edf\u7528\u6237";
        }
    }

    private String getCurrentUserPhoto() {
        return null;
    }

    @Generated
    public OaTaskFullController(OaTaskCommentService commentService, OaTaskAttachmentService attachmentService, OaTaskCheckListService checkListService, OaTaskReportService reportService, OaTaskFinishService finishService, OaTaskTeamWorkerService teamWorkerService, OaTaskLogService logService) {
        this.commentService = commentService;
        this.attachmentService = attachmentService;
        this.checkListService = checkListService;
        this.reportService = reportService;
        this.finishService = finishService;
        this.teamWorkerService = teamWorkerService;
        this.logService = logService;
    }
}
