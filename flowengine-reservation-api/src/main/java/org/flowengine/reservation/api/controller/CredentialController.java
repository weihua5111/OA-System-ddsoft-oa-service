package org.flowengine.reservation.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.api.vo.CredentialVO;
import org.flowengine.reservation.api.vo.QrRefreshVO;
import org.flowengine.reservation.application.cmd.CredentialIssueCmd;
import org.flowengine.reservation.application.service.CredentialApplicationService;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 数字凭证接口。
 * 20261007-chenweihua：P0 §1.4 冻结路径——
 * GET /reservation/credential/{orderId}、POST /reservation/qr/refresh/{orderId}。
 * 签发/撤销走内部编排（A3 订单流转调用应用服务），不在此暴露写接口，
 * 避免「绕过订单状态直接发证」的口子。
 */
@Slf4j
@RestController
@RequestMapping("/reservation/credential")
@RequiredArgsConstructor
public class CredentialController {

    private final CredentialApplicationService credentialService;

    /** 按订单取在用凭证（订单详情/凭证页） */
    @GetMapping("/{orderId}")
    public R<CredentialVO> getByOrder(@PathVariable String orderId) {
        return R.ok(credentialService.getByOrder(parseId(orderId)));
    }

    /** 手动补发凭证（管理端，改约/补卡场景）：复用受理/审批管理权限，登录用户不得自行补发 */
    @SaCheckPermission("reservation:order:approval")
    @PostMapping("/{orderId}")
    public R<CredentialVO> reissue(@PathVariable String orderId, @RequestBody(required = false) CredentialIssueCmd cmd) {
        if (cmd == null) {
            cmd = new CredentialIssueCmd();
        }
        cmd.setOrderId(parseId(orderId));
        if (cmd.getIssuerId() == null) {
            cmd.setIssuerId(LoginHelper.getUserId());
        }
        return R.ok(credentialService.issue(cmd));
    }

    private static Long parseId(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ServiceException("ID 不能为空");
        }
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            throw new ServiceException("ID 格式错误：" + raw);
        }
    }
}
