package org.flowengine.okr.domain.enums;

/**
 * 变更动作类型。
 * 20261010-chenweihua：方案 §4 M7「自动留痕、原因必填」。
 *
 * <p>动作类型单独成枚举而非自由文本：留痕表要支持「查某周期所有放弃类操作」这类检索，
 * 自由文本下同一个动作会有「放弃」「作废」「不做了」三种写法，检索必然漏。
 */
public enum ChangeActionEnum {

    /** 新建 */
    CREATE("create", "新建"),
    /** 修改 */
    UPDATE("update", "修改"),
    /** 删除 */
    DELETE("delete", "删除"),
    /** 放弃（目标） */
    ABANDON("abandon", "放弃"),
    /** 状态流转 */
    STATUS_CHANGE("status_change", "状态变更"),
    /** 评分锁定 */
    LOCK("lock", "锁定"),
    /** 任务挂载 */
    LINK("link", "挂载"),
    /** 任务解绑 */
    UNLINK("unlink", "解绑");

    private final String code;
    private final String label;

    ChangeActionEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /**
     * 按 code 取枚举，<b>取不到返回 null</b>。
     *
     * <p>20261106-chenweihua：原来兜底返回 UPDATE。留痕的动作是「这条记录属于哪一类」的
     * 检索依据，把拼错的动作静默写成「修改」，复盘时按「放弃」筛就永远筛不到，
     * 而且没人会发现——错误数据比缺失数据更难纠正。交由调用方在边界上明确拒绝。
     */
    public static ChangeActionEnum ofCode(String code) {
        for (ChangeActionEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
