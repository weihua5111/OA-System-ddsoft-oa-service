package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 合同关联状态（契约附录 A.9，中文枚举逐字来自前端类型）。
 * 20261115-chenweihua：contractRel.status 取值收敛到此枚举（履行中 / 已到期 / 待签署），
 * 后端不得另立同义值或改成英文代码。
 */
@Getter
public enum PartnerContractStatusEnum {

    PERFORMING("履行中", "履行中"),
    EXPIRED("已到期", "已到期"),
    PENDING_SIGN("待签署", "待签署");

    private final String code;
    private final String label;

    PartnerContractStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerContractStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerContractStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }
}
