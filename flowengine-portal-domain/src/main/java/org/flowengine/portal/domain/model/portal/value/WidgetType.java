package org.flowengine.portal.domain.model.portal.value;

import java.util.Objects;

/**
 * 组件类型枚举值对象
 * 定义门户组件的类型分类
 *
 * @author 陈伟华 Team
 */
public enum WidgetType {

    CAROUSEL("carousel", "轮播组件"),
    NEWS("news", "新闻组件"),
    NOTICE("notice", "通知公告组件"),
    QUICK_LINKS("quick_links", "快捷链接组件"),
    STATISTICS("statistics", "统计图表组件"),
    WORKFLOW("workflow", "流程组件"),
    TASK("task", "待办任务组件"),
    WEATHER("weather", "天气组件"),
    CALENDAR("calendar", "日历组件"),
    CUSTOM("custom", "自定义组件"),
    IFRAME("iframe", "iframe嵌入组件"),
    MARQUEE("marquee", "跑马灯组件"),
    IMAGE_GRID("image_grid", "图片网格组件"),
    VIDEO("video", "视频组件"),
    DOCUMENT("document", "文档组件");

    private final String code;
    private final String description;

    WidgetType(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String code() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public static WidgetType fromCode(String code) {
        if (code == null) {
            return CUSTOM;
        }
        for (WidgetType type : values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        return CUSTOM;
    }

    public boolean isDataWidget() {
        return "news".equals(this.code) || "notice".equals(this.code)
            || "workflow".equals(this.code) || "task".equals(this.code);
    }

    public boolean isMediaWidget() {
        return "carousel".equals(this.code) || "video".equals(this.code)
            || "image_grid".equals(this.code);
    }

    public boolean isExternalWidget() {
        return "iframe".equals(this.code);
    }

    @Override
    public String toString() {
        return "WidgetType{" +
                "code='" + code + '\'' +
                ", description='" + description + '\'' +
                '}';
    }
}
