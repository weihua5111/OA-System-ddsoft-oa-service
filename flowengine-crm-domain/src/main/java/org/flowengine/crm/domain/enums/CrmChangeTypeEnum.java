package org.flowengine.crm.domain.enums;

/**
 * 业务变更流水的变更类型。
 *
 * <p>20261030-chenweihua（BP-09）：订单转移、客户归属变更、客户资料修改、
 * 写跟进这几类动作都要在业务对象上留一条「什么时候、谁、改了什么」的流水 ——
 * 它们落在同一张 fe_crm_biz_change_log 表上，靠这个枚举区分类型。
 *
 * <p>不写成字符串常量散落在各处：流水是要给人看的（「归属记录」「操作日志」两个页签），
 * 类型取值必须收敛，否则「转移」会同时出现 transfer / changeOwner / move 三种写法。
 */
public enum CrmChangeTypeEnum {

    /** 转移：业务对象整体转给另一个人（订单转移 / 商机转移 / 线索转移） */
    TRANSFER("transfer", "转移"),

    /** 归属变更：归属人或归属部门发生变化 */
    OWNER_CHANGE("owner_change", "归属变更"),

    /** 资料变更：业务字段被修改 */
    FIELD_CHANGE("field_change", "资料变更"),

    /** 跟进：写了一条跟进记录 */
    FOLLOWUP("followup", "跟进"),

    /**
     * 转客户：线索主体迁移到客户表（20261102-chenweihua，BP-12）。
     *
     * <p>与「资料变更」分开：转客户不是改了一个字段，而是主体换了 ——
     * 操作日志上要能一眼看出「这条线索已经变成客户了」。
     */
    CONVERT("convert", "转客户"),

    /**
     * 移入垃圾池：客户作废进入垃圾客户池（20261103-chenweihua，BP-10）。
     *
     * <p>与「归属变更」分开：垃圾池是客户的一个**池状态**，
     * 跟归属人是谁没关系，混进归属变更里页面上就看不出「这个客户被作废了」。
     */
    TRASH("trash", "移入垃圾池"),

    /** 创建：业务对象新建 */
    CREATE("create", "新建"),

    /** 其它：无法归入上述分类的变更 */
    OTHER("other", "其它变更");

    private final String code;
    private final String label;

    CrmChangeTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按 code 取枚举，取不到返回 null（不抛异常：脏数据不该把整个列表页拖挂） */
    public static CrmChangeTypeEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (CrmChangeTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
