package org.flowengine.crm.domain.enums;

/**
 * 客户归属变更的操作方式。
 *
 * <p>20261103-chenweihua（BP-10）：客户详情「归属记录」页签有一列「操作方式」，
 * 落在这张表上的每一行都要标明「这次归属是怎么变的」。
 *
 * <p>不写成字符串常量散落在各处：归属记录是要给人看的历史，
 * 同一个动作出现两种写法（「领取」/「claim」/「take」），页面上就会出现两套词。
 */
public enum CrmOwnershipActionEnum {

    /** 新增：客户首次建档，归属人即创建人 */
    CREATE("create", "新增"),

    /** 领取：从公海或垃圾池把客户领到自己名下 */
    CLAIM("claim", "领取"),

    /** 转移：把客户转给另一个员工 */
    TRANSFER("transfer", "转移"),

    /** 移入公海：交回公海，归属人清空 */
    TO_PUBLIC("to_public", "移入公海"),

    /** 移入垃圾池：客户作废，进入垃圾客户池 */
    TRASH("trash", "移入垃圾池"),

    /** 移出垃圾池：从垃圾客户池取回（移回公海或被领取时也会写这条） */
    RESTORE("restore", "移出垃圾池"),

    /** 被合并：源客户被合并到目标客户，源客户随之逻辑删除 */
    MERGE("merge", "被合并");

    private final String code;

    private final String label;

    CrmOwnershipActionEnum(String code, String label) {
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
    public static CrmOwnershipActionEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (CrmOwnershipActionEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
