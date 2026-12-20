package org.flowengine.answer.api.web;

import lombok.RequiredArgsConstructor;
import org.flowengine.answer.api.vo.PageResultVO;
import org.flowengine.answer.application.dto.InviteCmd;
import org.flowengine.answer.application.dto.InviteVO;
import org.flowengine.answer.application.service.InviteApplicationService;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 问答邀请接口（Task 10，设计书 §4.3）。
 * Controller 零业务——只接收→转发→组装；≤20/去重/幂等/通知全在应用服务。
 * 接口层只依赖 application 服务（ArchUnit R5），不直连 infrastructure。
 *
 * <p>权限口径（控制器裁决）：邀请属交互端点，不挂 @SaCheckPermission，靠 Sa-Token 全局登录校验。
 * body userIds 以 String 列表承载（雪花 id 防精度丢失），经 AnswerIds.parseList 还原 Long。
 */
@RestController("answerInviteController")
@RequestMapping("/answer/invite")
@RequiredArgsConstructor
@SaCheckLogin
public class InviteController {

    private final InviteApplicationService inviteApplicationService;

    /** 批量邀请回答（≤20，仅 open 问题；已邀幂等跳过） */
    @PostMapping("/question/{qid}")
    public R<Void> invite(@PathVariable String qid, @RequestBody InviteCmd cmd) {
        inviteApplicationService.invite(AnswerIds.parse(qid),
                AnswerIds.parseList(cmd == null ? null : cmd.getUserIds()),
                LoginHelper.getUserId(), LoginHelper.getUsername());
        return R.ok();
    }

    /** 我收到的邀请分页 */
    @GetMapping("/my")
    public R<PageResultVO<InviteVO>> my(@RequestParam(defaultValue = "1") Integer pageNum,
                                        @RequestParam(defaultValue = "10") Integer pageSize) {
        PageResult<InviteVO> p = inviteApplicationService.myInvites(LoginHelper.getUserId(), pageNum, pageSize);
        return R.ok(PageResultVO.of(p.getRows(), p.getTotal(), p.getPageNum(), p.getPageSize()));
    }
}
