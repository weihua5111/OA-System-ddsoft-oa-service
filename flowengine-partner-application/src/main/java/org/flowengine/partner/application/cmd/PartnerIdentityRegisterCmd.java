package org.flowengine.partner.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

/**
 * 门户注册申请入参（契约 05 卷 §5.6 POST /partner/identity/register，RegisterInput）。
 * 20261116-chenweihua：真源 demo/identity.ts RegisterInput。
 * unifiedCode/contact 收入参但不落库（demo submitRegister 忽略，Party 创建属 06 卷）。
 */
@Data
@Accessors(chain = true)
public class PartnerIdentityRegisterCmd {

    /** 门户身份角色 portal_role */
    private String role;

    /** 企业/机构名称（注册必填） */
    private String partyName;

    /** 统一社会信用代码（05 卷不落库，Party 创建属 06 卷） */
    private String unifiedCode;

    /** 联系方式（05 卷不落库，Party 创建属 06 卷） */
    private String contact;

    /** 注册附件文件名列表 */
    private List<String> attachments;
}