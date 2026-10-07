package org.flowengine.reservation.domain.enums;

/**
 * 申请人身份枚举。
 * 20261007-chenweihua：区分内部员工与外部人员，是「外部人员免登预约」这条链路的第一道分岔。
 *
 * <p>为什么用类型字段而不是看 applicant_user_id 是否为空来判断：
 * 员工账号可能被停用（user_id 存在但已不可登录），外部人员也可能被管理员补录成内部人，
 * 靠空值推断会在这些边界上判错，而判错的后果是给一个不该免登的人开了免登口子。
 */
public enum ApplicantTypeEnum {

    /** 内部员工，走 sys_user 登录态 */
    EMPLOYEE("employee", "内部员工"),
    /** 外部人员，走手机号 + 验证码免登 */
    EXTERNAL("external", "外部人员");

    private final String code;
    private final String label;

    ApplicantTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 未知值按内部员工处理：宁可要求登录，也不给外部人开免登口子 */
    public static ApplicantTypeEnum ofCode(String code) {
        for (ApplicantTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return EMPLOYEE;
    }
}
