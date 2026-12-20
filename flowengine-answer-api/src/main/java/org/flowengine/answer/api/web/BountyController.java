package org.flowengine.answer.api.web;

import lombok.RequiredArgsConstructor;
import org.flowengine.answer.application.service.BountyApplicationService;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 问答悬赏接口（Task 10，设计书 §4.3/§4.4）。
 * Controller 零业务——只接收→转发→组装；作者校验/一题一赏/冻结全在应用服务。
 * 接口层只依赖 application 服务（ArchUnit R5），不直连 infrastructure。
 *
 * <p>权限口径（控制器裁决）：悬赏属交互端点，不挂 @SaCheckPermission，靠 Sa-Token 全局登录校验。
 * deadline 以字符串 yyyy-MM-dd HH:mm:ss 传输，本层解析（需求说明钉死）——格式错抛 ServiceException，
 * 不让 DateTimeParseException 裸奔成 500。
 */
@RestController("answerBountyController")
@RequestMapping("/answer/bounty")
@RequiredArgsConstructor
@SaCheckLogin
public class BountyController {

    private final BountyApplicationService bountyApplicationService;

    private static final DateTimeFormatter DEADLINE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 设置悬赏（设置即冻结提问者积分；仅作者、仅 open、一题一赏） */
    @PostMapping("/question/{qid}")
    public R<Void> setBounty(@PathVariable String qid,
                             @RequestParam Integer points,
                             @RequestParam String deadline) {
        if (points == null) {
            throw new ServiceException("悬赏积分不能为空");
        }
        LocalDateTime deadlineTime;
        try {
            deadlineTime = LocalDateTime.parse(deadline, DEADLINE_FORMAT);
        } catch (DateTimeParseException | NullPointerException e) {
            throw new ServiceException("悬赏截止时间格式不正确，应为 yyyy-MM-dd HH:mm:ss");
        }
        bountyApplicationService.setBounty(AnswerIds.parse(qid), points, deadlineTime,
                LoginHelper.getUserId(), LoginHelper.getUsername());
        return R.ok();
    }
}
