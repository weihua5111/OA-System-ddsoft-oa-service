package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 生态认证续期入参（契约 05 卷 §5.2 POST /partner/opportunity/cert/{id}/renew）。
 *
 * <p>20261116-chenweihua：兼容契约 newValidTo 与 demo validTo 两套命名（别名分立字段，
 * 服务择取，PartnerQcCmd 先例）；新有效期必须晚于今天且晚于原有效期，续期不是改期；
 * 续期成功置 status=active。</p>
 */
@Data
public class PartnerCertRenewCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 认证 id（路径传入，控制器回填） */
    private Long id;
    /** 新有效期 yyyy-MM-dd（demo 命名） */
    private String validTo;
    /** 新有效期 yyyy-MM-dd（契约命名） */
    private String newValidTo;
}