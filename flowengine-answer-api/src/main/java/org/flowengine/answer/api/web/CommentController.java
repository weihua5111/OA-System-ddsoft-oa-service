package org.flowengine.answer.api.web;

import lombok.RequiredArgsConstructor;
import org.flowengine.answer.api.vo.PageResultVO;
import org.flowengine.answer.application.dto.CommentPublishCmd;
import org.flowengine.answer.application.dto.CommentVO;
import org.flowengine.answer.application.service.CommentApplicationService;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 问答评论接口（Task 10，设计书 §4.3）——问题/回答通用追问。
 * Controller 零业务——只接收→转发→组装；白名单/关闭禁评/通知全在应用服务。
 * 接口层只依赖 application 服务（ArchUnit R5），不直连 infrastructure。
 *
 * <p>权限口径（控制器裁决）：评论属交互端点，不挂 @SaCheckPermission（菜单未种子评论权限），
 * 靠 Sa-Token 全局登录校验；删除的 isAdmin 取 LoginHelper.isSuperAdmin()（真实存在，已核实）。
 */
@RestController("answerCommentController")
@RequestMapping("/answer/comment")
@RequiredArgsConstructor
@SaCheckLogin
public class CommentController {

    private final CommentApplicationService commentApplicationService;

    /** 目标评论分页：targetType=question/answer + targetId */
    @GetMapping("/list")
    public R<PageResultVO<CommentVO>> list(@RequestParam String targetType,
                                           @RequestParam String targetId,
                                           @RequestParam(defaultValue = "1") Integer pageNum,
                                           @RequestParam(defaultValue = "10") Integer pageSize) {
        PageResult<CommentVO> p = commentApplicationService.pageComments(
                targetType, AnswerIds.parse(targetId), pageNum, pageSize);
        return R.ok(PageResultVO.of(p.getRows(), p.getTotal(), p.getPageNum(), p.getPageSize()));
    }

    /** 发布评论（≤1000 字，通知被评论者），返回雪花 ID 字符串 */
    @PostMapping("/publish")
    public R<String> publish(@RequestBody CommentPublishCmd cmd) {
        Long id = commentApplicationService.publishComment(cmd, LoginHelper.getUserId(), LoginHelper.getUsername());
        return R.ok("操作成功", String.valueOf(id));
    }

    /** 删除评论（软删，作者或超管） */
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        commentApplicationService.deleteComment(AnswerIds.parse(id), LoginHelper.getUserId(), LoginHelper.isSuperAdmin());
        return R.ok();
    }
}
