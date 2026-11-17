package org.flowengine.partner.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 门户资质提交入参（契约 05 卷 §5.6 POST /partner/portal/qual）。
 * 20261116-chenweihua：真源 demo/portal.ts submitQual input；partnerId 显式传入并校验存在 + qualified 门户闸。
 */
@Data
@Accessors(chain = true)
public class PartnerPortalQualCmd {

    /** 伙伴主档 id（门户身份；准入须 qualified） */
    private Long partnerId;

    /** 资质名称 */
    private String name;

    /** 证照编号 */
    private String qualNo;

    /** 资质有效期 yyyy-MM-dd（须晚于今天） */
    private String validTo;

    /** 资质附件文件名 */
    private String fileName;
}