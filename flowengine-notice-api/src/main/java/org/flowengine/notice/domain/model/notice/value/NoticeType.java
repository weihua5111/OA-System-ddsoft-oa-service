package org.flowengine.notice.domain.model.notice.value;

/**
 * 公告类型值对象（1通知 2公告）
 */
public final class NoticeType {

    private final String code;
    private final String desc;

    private NoticeType(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static final NoticeType NOTICE = new NoticeType("1", "通知");
    public static final NoticeType ANNOUNCEMENT = new NoticeType("2", "公告");

    public static NoticeType fromCode(String code) {
        if ("1".equals(code)) return NOTICE;
        if ("2".equals(code)) return ANNOUNCEMENT;
        return new NoticeType(code, "未知");
    }

    public String getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    @Override
    public String toString() {
        return this.code;
    }
}

