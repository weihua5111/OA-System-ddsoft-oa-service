package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.CrmDocDetailVO;
import org.flowengine.crm.api.vo.PageResultVO;
import org.flowengine.crm.application.cmd.TaskAttachmentCmd;
import org.flowengine.crm.application.cmd.TaskCmd;
import org.flowengine.crm.application.cmd.TaskCommentCmd;
import org.flowengine.crm.application.cmd.TaskFinishCmd;
import org.flowengine.crm.application.service.TaskApplicationService;
import org.flowengine.crm.application.service.TaskCommentApplicationService;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmTask;
import org.flowengine.crm.domain.entity.FeCrmTaskComment;
import org.flowengine.crm.domain.query.TaskQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 任务接口（契约 §4.5）。
 * 20261026-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 §1.1）。
 *
 * <p>20261026-chenweihua：显式指定 bean 名 —— 项目里已存在同名 TaskController，
 * 用默认 bean 名会在同一 Spring 上下文里撞名导致启动失败。
 */
@Slf4j
@RestController("crmTaskController")
@RequestMapping("/crm/task")
@RequiredArgsConstructor
public class TaskController {

    private final TaskApplicationService taskService;

    /** 20261123-chenweihua：任务评论（两级回复，免审核，参照信息平台文章评论） */
    private final TaskCommentApplicationService commentService;

    /** 任务分页列表 */
    @SaCheckPermission("crm:task:list")
    @GetMapping("/page")
    public R<PageResultVO<FeCrmTask>> page(@RequestParam(defaultValue = "1") int pageNum,
                                            @RequestParam(defaultValue = "10") int pageSize,
                                            TaskQuery query) {
        PageResult<FeCrmTask> result = taskService.page(pageNum, pageSize, query);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 任务列表（下拉选择用） */
    @SaCheckPermission("crm:task:list")
    @GetMapping("/list")
    public R<List<FeCrmTask>> list(TaskQuery query) {
        return R.ok(taskService.list(query));
    }

    /** 任务详情 */
    @SaCheckPermission("crm:task:query")
    @GetMapping("/{id}")
    public R<FeCrmTask> detail(@PathVariable Long id) {
        return R.ok(taskService.detail(id));
    }

    /**
     * 单据详情（BP-04）：任务主体 + 当前状态 + 可执行动作 + 操作轨迹。
     *
     * <p>20261104-chenweihua：任务没有审批单，轨迹段是操作流水（完成 / 未完成 / 取消）。
     */
    @SaCheckPermission("crm:task:query")
    @GetMapping("/{id}/detail")
    public R<CrmDocDetailVO> docDetail(@PathVariable Long id) {
        return R.ok(taskService.docDetail(id));
    }

    /** 新建任务 */
    @SaCheckPermission("crm:task:add")
    @PostMapping
    public R<String> create(@RequestBody TaskCmd cmd) {
        // 必须用 R.ok("操作成功", String.valueOf(id))，不能 R.ok(String.valueOf(id))：
        // 后者会命中 R.ok(String msg) 重载，把 ID 塞进 msg、data 仍是 null。
        return R.ok("操作成功", String.valueOf(taskService.create(cmd)));
    }

    /** 修改任务 */
    @SaCheckPermission("crm:task:edit")
    @PostMapping("/update")
    public R<Void> update(@RequestBody TaskCmd cmd) {
        taskService.update(cmd);
        return R.ok();
    }

    /** 完成任务 */
    @SaCheckPermission("crm:task:edit")
    @PostMapping("/{id}/finish")
    public R<Void> finish(@PathVariable Long id, @RequestBody TaskFinishCmd cmd) {
        taskService.finish(id, cmd);
        return R.ok();
    }

    /** 取消任务 */
    @SaCheckPermission("crm:task:edit")
    @PostMapping("/{id}/cancel")
    public R<Void> cancel(@PathVariable Long id) {
        taskService.cancel(id);
        return R.ok();
    }

    /**
     * 开始处理任务。
     *
     * <p>20261104-chenweihua（BP-04）：状态机里 not_started → doing 是唯一一条正路，
     * 此前后端没有这条路径的端点 —— 「未开始」的任务只能取消或删除，
     * 永远进不了「进行中」。
     */
    @SaCheckPermission("crm:task:edit")
    @PostMapping("/{id}/start")
    public R<Void> start(@PathVariable Long id) {
        taskService.start(id);
        return R.ok();
    }

    /**
     * 标记任务未完成。
     *
     * <p>20261104-chenweihua（BP-04）：独立端点，不复用 finish ——
     * finish 只会把状态写成 finished，页面上的「未能完成」此前调的就是它，
     * 于是用户点「未能完成」、页面提示「已标记为未完成」，库里记的却是**已完成**。
     */
    @SaCheckPermission("crm:task:edit")
    @PostMapping("/{id}/unfinish")
    public R<Void> unfinish(@PathVariable Long id, @RequestBody TaskFinishCmd cmd) {
        taskService.unfinish(id, cmd);
        return R.ok();
    }

    /** 删除任务 */
    @SaCheckPermission("crm:task:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        taskService.remove(id);
        return R.ok();
    }

    /**
     * 登记任务附件。
     * 20261123-chenweihua：文件本体先走统一上传（/admin/file_upload/direct，crm 目录），
     * 这里只登记元数据；附件列表随任务详情（GET /{id} 或 /{id}/detail）的 attachments 字段下发。
     */
    @SaCheckPermission("crm:task:edit")
    @PostMapping("/{id}/attachment")
    public R<Void> addAttachment(@PathVariable Long id, @RequestBody TaskAttachmentCmd cmd) {
        taskService.addAttachment(id, cmd);
        return R.ok();
    }

    /** 移除任务附件（按附件 id，只删登记不删磁盘文件） */
    @SaCheckPermission("crm:task:edit")
    @PostMapping("/{id}/attachment/{attachmentId}/remove")
    public R<Void> removeAttachment(@PathVariable Long id, @PathVariable String attachmentId) {
        taskService.removeAttachment(id, attachmentId);
        return R.ok();
    }

    /* ---------------- 评论记录（20261123，两级回复，免审核） ---------------- */

    /** 评论分页：一级评论 + 子回复 + 点赞数 / 已赞态（服务端批量装配） */
    @SaCheckPermission("crm:task:query")
    @GetMapping("/{id}/comment/page")
    public R<PageResultVO<FeCrmTaskComment>> commentPage(@PathVariable Long id,
                                                         @RequestParam(defaultValue = "1") int pageNum,
                                                         @RequestParam(defaultValue = "20") int pageSize) {
        PageResult<FeCrmTaskComment> result = commentService.page(id, pageNum, pageSize);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 发表评论 / 回复（免审核直接可见），返回评论 ID */
    @SaCheckPermission("crm:task:query")
    @PostMapping("/{id}/comment")
    public R<String> addComment(@PathVariable Long id, @RequestBody TaskCommentCmd cmd) {
        return R.ok("操作成功", String.valueOf(commentService.add(id, cmd)));
    }

    /** 删除评论（本人或管理员，一级评论级联删子回复） */
    @SaCheckPermission("crm:task:query")
    @PostMapping("/comment/{commentId}/remove")
    public R<Void> removeComment(@PathVariable Long commentId) {
        commentService.remove(commentId);
        return R.ok();
    }

    /** 点赞 / 取消点赞（幂等切换），返回 1=已赞 0=已取消 */
    @SaCheckPermission("crm:task:query")
    @PostMapping("/comment/{commentId}/like")
    public R<Integer> likeComment(@PathVariable Long commentId) {
        return R.ok(commentService.like(commentId));
    }

    /** 置顶 / 取消置顶（管理员） */
    @SaCheckPermission("crm:task:edit")
    @PostMapping("/comment/{commentId}/top")
    public R<Void> topComment(@PathVariable Long commentId, @RequestParam String flag) {
        commentService.top(commentId, flag);
        return R.ok();
    }

    /** 加精 / 取消加精（管理员） */
    @SaCheckPermission("crm:task:edit")
    @PostMapping("/comment/{commentId}/elite")
    public R<Void> eliteComment(@PathVariable Long commentId, @RequestParam String flag) {
        commentService.elite(commentId, flag);
        return R.ok();
    }

    /** 采纳 / 取消采纳（任务创建人或管理员） */
    @SaCheckPermission("crm:task:query")
    @PostMapping("/comment/{commentId}/accept")
    public R<Void> acceptComment(@PathVariable Long commentId, @RequestParam String flag) {
        commentService.accept(commentId, flag);
        return R.ok();
    }
}
