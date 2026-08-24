package org.flowengine.oaproject.controller.task;

import cn.dev33.satoken.annotation.SaCheckPermission;
import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.im.IWecomSender;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 企业微信集成Controller（B-P4-04：消息适配）
 *
 * <p>登录态集成涉及企微应用授权，按业务指示暂缓；此处提供消息发送适配的探测与入口。
 * 未启用企微发送器时 {@code /wecom/status} 返回未启用，发送接口返回不支持提示。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RestController
@RequestMapping("/oa/task/wecom")
@Validated
public class OaTaskWecomController {

    private final IWecomSender wecomSender;

    public OaTaskWecomController(IWecomSender wecomSender) {
        this.wecomSender = wecomSender;
    }

    /**
     * 企微发送能力状态。
     */
    @GetMapping("/status")
    public R<Map<String, Object>> status() {
        return R.ok(Map.of("enabled", wecomSender.isEnabled()));
    }

    /**
     * 发送一条企微消息（未启用返回失败提示）。
     */
    @PostMapping("/send")
    @SaCheckPermission("task:wecom:send")
    public R<Boolean> send(@RequestParam String userKey, @RequestBody(required = false) String content) {
        if (!wecomSender.isEnabled()) {
            return R.ok(Boolean.FALSE);
        }
        return R.ok(wecomSender.sendToUser(userKey, content == null ? "" : content));
    }
}