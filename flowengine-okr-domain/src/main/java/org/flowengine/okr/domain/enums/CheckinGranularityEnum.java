package org.flowengine.okr.domain.enums;

/**
 * 打卡粒度。
 * <p>周打卡是「本周汇报」，一周一条并归属某个 cycle_week；日打卡是「每日检查记录」，
 * 一天一条、同一周可有多条，且不归属任何周次格子。两者同表存放，靠这一列区分去重口径：
 * 不区分的话第一张日卡会把该周的周卡名额占掉，周卡再也打不进去。
 * <p>库里存小写 code 字符串（与 blocker_status/confidence 等枚举列同一套约定，便于 SQL 直读）。
 * <p>20261110-chenweihua：新增，配合 fe_okr_checkin.granularity。
 */
public enum CheckinGranularityEnum {

    WEEK("week", "周打卡"),
    DAY("day", "日打卡");

    private final String code;
    private final String label;

    CheckinGranularityEnum(String code, String label) {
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
     * 按 code 找枚举，未知 code 兜底返回 {@link #WEEK}，不抛异常。
     * 兜底而不是抛异常，是为了「库里的历史脏值 / 前端漏传」不让整个读链路 500；
     * 写入侧的合法性校验走 {@link #contains(String)}，由应用服务抛业务异常给出中文提示。
     */
    public static CheckinGranularityEnum ofCode(String code) {
        for (CheckinGranularityEnum e : values()) {
            if (e.code.equalsIgnoreCase(code)) {
                return e;
            }
        }
        return WEEK;
    }

    /** 写入校验用：code 是否是受支持的粒度（大小写不敏感，方便前端传错 casing 时给出可读提示）。 */
    public static boolean contains(String code) {
        for (CheckinGranularityEnum e : values()) {
            if (e.code.equalsIgnoreCase(code)) {
                return true;
            }
        }
        return false;
    }
}
