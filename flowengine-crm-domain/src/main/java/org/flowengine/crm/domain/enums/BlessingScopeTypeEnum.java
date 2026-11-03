package org.flowengine.crm.domain.enums;

/**
 * 自动祝福的客户范围（BP-07）。
 *
 * <p>20261102-chenweihua：原型《自动祝福功能设置》的「客户范围」只有两档 ——
 * 全部客户 / 指定客户。
 *
 * <p>原型的范围说明写的是「设置仅对自己名下的客户（即客户所有者为自己）有效」，
 * 那是**归属口径**的说明，不是范围取值本身；范围仍只有这两档，
 * 真正的「只看自己名下客户」由自动祝福任务执行时按登录人过滤，属通道侧（BP-06）职责。
 */
public enum BlessingScopeTypeEnum {

    /** 全部客户 */
    ALL("all", "全部客户"),
    /** 指定客户（按客户属性条件筛） */
    SPECIFIED("specified", "指定客户");

    private final String code;
    private final String label;

    BlessingScopeTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按 code 取枚举，未知 code 返回 null（由调用方决定是报错还是忽略） */
    public static BlessingScopeTypeEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (BlessingScopeTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
