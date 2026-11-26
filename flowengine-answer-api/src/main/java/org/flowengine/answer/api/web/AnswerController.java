package org.flowengine.answer.api.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.answer.api.vo.PageResultVO;
import org.flowengine.answer.application.dto.AnswerPublishCmd;
import org.flowengine.answer.application.dto.AnswerVO;
import org.flowengine.answer.application.service.AnswerApplicationService;
import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 问答回答接口（Task 10，设计书 §4.3）。
 * 20261126-chenweihua：Controller 零业务——只接收→转发→组装；校验/事务/积分转移全在应用服务。
 * 接口层只依赖 application 服务（ArchUnit R5），不直连 infrastructure。
 *
 * <p>权限口径（控制器裁决）：仅 publish 挂 @SaCheckPermission("answer:answer:publish")（菜单已种子）；
 * 其余交互端点靠 Sa-Token 全局登录校验。路径参数一律 String 经 AnswerIds.parse；
 * 新增返回 R&lt;String&gt;（双参 ok，避开 R.ok(String) 把 ID 放进 msg 的重载坑）。
 */
@RestController("answerAnswerController")
@RequestMapping("/answer/answer")
@RequiredArgsConstructor
public class AnswerController {

    private final AnswerApplicationService answerApplicationService;

    /** 详情页回答分页（采纳置顶 + 点赞排序在仓储） */
    @GetMapping("/question/{qid}")
    public R<PageResultVO<AnswerVO>> pageByQuestion(@PathVariable String qid,
                                                    @RequestParam(defaultValue = "1") Integer pageNum,
                                                    @RequestParam(defaultValue = "10") Integer pageSize) {
        PageResult<AnswerVO> p = answerApplicationService.pageByQuestion(
                AnswerIds.parse(qid), pageNum, pageSize, LoginHelper.getUserId());
        return R.ok(PageResultVO.of(p.getRows(), p.getTotal(), p.getPageNum(), p.getPageSize()));
    }

    /** 发布回答（+5 积分、通知提问者），返回雪花 ID 字符串 */
    @SaCheckPermission("answer:answer:publish")
    @PostMapping("/publish")
    public R<String> publish(@RequestBody AnswerPublishCmd cmd) {
        Long id = answerApplicationService.publish(cmd, LoginHelper.getUserId(), LoginHelper.getUsername());
        return R.ok("操作成功", String.valueOf(id));
    }

    /** 编辑回答（仅作者；不允许挪问题） */
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable String id, @RequestBody AnswerPublishCmd cmd) {
        answerApplicationService.update(AnswerIds.parse(id), cmd, LoginHelper.getUserId());
        return R.ok();
    }

    /** 删除回答（软删，仅作者；级联评论，被采纳时扣回积分防双发） */
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        answerApplicationService.delete(AnswerIds.parse(id), LoginHelper.getUserId());
        return R.ok();
    }

    /** 点赞（幂等，不计积分） */
    @PostMapping("/{id}/like")
    public R<Void> like(@PathVariable String id) {
        answerApplicationService.like(AnswerIds.parse(id), LoginHelper.getUserId());
        return R.ok();
    }

    /** 取消点赞（幂等） */
    @DeleteMapping("/{id}/like")
    public R<Void> unlike(@PathVariable String id) {
        answerApplicationService.unlike(AnswerIds.parse(id), LoginHelper.getUserId());
        return R.ok();
    }

    /** 采纳/更换采纳（仅提问者；积分转移单事务，重复采纳幂等） */
    @PostMapping("/question/{qid}/accept/{aid}")
    public R<Void> accept(@PathVariable String qid, @PathVariable String aid) {
        answerApplicationService.accept(AnswerIds.parse(qid), AnswerIds.parse(aid),
                LoginHelper.getUserId(), LoginHelper.getUsername());
        return R.ok();
    }
}
