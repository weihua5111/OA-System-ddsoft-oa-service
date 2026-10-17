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
import cn.dev33.satoken.annotation.SaCheckPermission;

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

    @SaCheckPermission(value = {"oa:taskFull:commentList"})
    @GetMapping(value={"/comment/list/{taskId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> getCommentList(@PathVariable String taskId) {
        long start = System.currentTimeMillis();
        List<Map<String, Object>> tree = this.commentService.findCommentTree(taskId);
        log.info("[Performance] TaskComment tree, taskId={}, cost={}ms", (Object)taskId, (Object)(System.currentTimeMillis() - start));
        return R.ok(tree);
    }

    @SaCheckPermission(value = {"oa:taskFull:commentQuery"})
    @GetMapping(value={"/comment/page/{taskId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> getCommentPage(@PathVariable String taskId, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        IPage<Map<String, Object>> page = this.commentService.findCommentPage(taskId, pageNo, pageSize);
        return R.ok(page);
    }

    @SaCheckPermission(value = {"oa:taskFull:commentAdd"})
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

    @SaCheckPermission(value = {"oa:taskFull:commentReply"})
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

    @SaCheckPermission(value = {"oa:taskFull:commentEdit"})
    @PutMapping(value={"/comment/update/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> updateComment(@PathVariable String id, @RequestBody OaTaskCommentDTO dto) {
        this.commentService.updateComment(id, dto.getComment(), this.getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:taskFull:commentRemove"})
    @DeleteMapping(value={"/comment/delete/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> deleteComment(@PathVariable String id) {
        this.commentService.deleteComment(id, this.getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:taskFull:commentLike"})
    @PostMapping(value={"/comment/like/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> likeComment(@PathVariable String id) {
        this.commentService.likeComment(id);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:taskFull:commentUnlike"})
    @DeleteMapping(value={"/comment/unlike/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> unlikeComment(@PathVariable String id) {
        this.commentService.unlikeComment(id);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:taskFull:attachmentList"})
    @GetMapping(value={"/attachment/list/{taskId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> getAttachmentList(@PathVariable String taskId) {
        List<Map<String, Object>> list = this.attachmentService.findAttachmentList(taskId);
        return R.ok(list);
    }

    @SaCheckPermission(value = {"oa:taskFull:attachmentAdd"})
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

    @SaCheckPermission(value = {"oa:taskFull:attachmentRemove"})
    @DeleteMapping(value={"/attachment/delete/{taskId}/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> deleteAttachment(@PathVariable String taskId, @PathVariable String id) {
        this.attachmentService.deleteAttachment(id, taskId, this.getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:taskFull:attachmentRemove"})
    @DeleteMapping(value={"/attachment/batch/{taskId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> batchDeleteAttachments(@PathVariable String taskId, @RequestBody List<String> ids) {
        this.attachmentService.batchDeleteAttachments(ids, taskId, this.getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:taskFull:checklistList"})
    @GetMapping(value={"/checklist/list/{taskId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> getCheckList(@PathVariable String taskId) {
        List<Map<String, Object>> list = this.checkListService.findCheckList(taskId);
        return R.ok(list);
    }

    @SaCheckPermission(value = {"oa:taskFull:checklistQuery"})
    @GetMapping(value={"/checklist/progress/{taskId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> getCheckProgress(@PathVariable String taskId) {
        Map<String, Object> progress = this.checkListService.countProgress(taskId);
        return R.ok(progress);
    }

    @SaCheckPermission(value = {"oa:taskFull:checklistAdd"})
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

    @SaCheckPermission(value = {"oa:taskFull:checklistEdit"})
    @PutMapping(value={"/checklist/update/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> updateCheckItem(@PathVariable String id, @RequestBody OaTaskCheckListDTO dto) {
        this.checkListService.updateCheckItem(id, dto.getContent(), this.getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:taskFull:checklistToggle"})
    @PutMapping(value={"/checklist/toggle/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> toggleCheckItem(@PathVariable String id, @RequestParam boolean isChecked) {
        String userId = this.getCurrentUserId();
        String userName = this.getCurrentUserName();
        this.checkListService.toggleCheckItem(id, isChecked, userId, userName);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:taskFull:checklistRemove"})
    @DeleteMapping(value={"/checklist/delete/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> deleteCheckItem(@PathVariable String id) {
        this.checkListService.deleteCheckItem(id, this.getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:taskFull:checklistReorder"})
    @PutMapping(value={"/checklist/reorder"})
    @RateLimiter(name="rate:oa:task")
    public R<?> reorderCheckItems(@RequestBody List<OaTaskCheckListDTO> items) {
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

    @SaCheckPermission(value = {"oa:taskFull:reportList"})
    @GetMapping(value={"/report/list/{taskId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> getReportList(@PathVariable String taskId) {
        List<Map<String, Object>> list = this.reportService.findReportList(taskId);
        return R.ok(list);
    }

    @SaCheckPermission(value = {"oa:taskFull:reportQuery"})
    @GetMapping(value={"/report/page/{taskId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> getReportPage(@PathVariable String taskId, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        IPage<Map<String, Object>> page = this.reportService.findReportPage(taskId, pageNo, pageSize);
        return R.ok(page);
    }

    @SaCheckPermission(value = {"oa:taskFull:reportQuery"})
    @GetMapping(value={"/report/detail/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> getReportDetail(@PathVariable String id) {
        Map<String, Object> report = this.reportService.findReportDetail(id);
        return R.ok(report);
    }

    @SaCheckPermission(value = {"oa:taskFull:reportAdd"})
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

    @SaCheckPermission(value = {"oa:taskFull:reportEdit"})
    @PutMapping(value={"/report/update/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> updateReport(@PathVariable String id, @RequestBody OaTaskReportDTO dto) {
        Map data = BeanUtil.beanToMap((Object)dto, (String[])new String[0]);
        data.remove("id");
        data.remove("taskId");
        this.reportService.updateReport(id, data, this.getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:taskFull:reportRemove"})
    @DeleteMapping(value={"/report/delete/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> deleteReport(@PathVariable String id) {
        this.reportService.deleteReport(id, this.getCurrentUserId());
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:taskFull:reportLike"})
    @PostMapping(value={"/report/like/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> likeReport(@PathVariable String id) {
        this.reportService.likeReport(id);
        return R.ok();
    }

    @SaCheckPermission(value = {"oa:taskFull:finishList"})
    @GetMapping(value={"/finish/list/{taskId}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> getFinishList(@PathVariable String taskId) {
        return R.ok((Object)this.finishService.findFinishList(taskId));
    }

    @SaCheckPermission(value = {"oa:taskFull:finishSubmit"})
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

    @SaCheckPermission(value = {"oa:taskFull:finishAudit"})
    @PutMapping(value={"/finish/audit/{id}"})
    @RateLimiter(name="rate:oa:task")
    public R<?> auditFinish(@PathVariable String id, @RequestBody OaTaskFinishDTO dto) {
        String userId = this.getCurrentUserId();
        String userName = this.getCurrentUserName();
        this.finishService.auditFinish(id, dto.getStatus(), dto.getAuditContent(), dto.getEffPoint(), dto.getQltyPoint(), dto.getTotalPoint(), userId, userName);
        return R.ok();
    }

    private String getCurrentUserId() {
        // 20261016-chenweihua-安全加固：原实现 catch 后兜底返回 "1"（租户管理员 userId），
        // 叠加 /fe/oa-c/** 的匿名放行，匿名请求能以管理员身份审核任务完成，且留痕全部记成 1 号用户。
        // 改为不吞异常：未登录时由 Sa-Token 抛 NotLoginException，统一按 401 处理。
        return StpUtil.getLoginIdAsString();
    }

    private String getCurrentUserName() {
        // 20261016-chenweihua-安全加固：同上，移除 "\u7cfb\u7edf\u7528\u6237"（系统用户）兜底。
        return StpUtil.getLoginIdAsString();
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
