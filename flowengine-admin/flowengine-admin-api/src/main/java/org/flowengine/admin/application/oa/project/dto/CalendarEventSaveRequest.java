package org.flowengine.admin.application.oa.project.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 20261106-chenweihua-个人日历保存请求
 *
 * <p>创建与编辑共用：编辑时 id 由路径传入，请求体不重复携带。
 * 时间统一使用本地时间字符串（yyyy-MM-dd HH:mm:ss），不引入时区换算。</p>
 */
@Data
@Schema(description = "个人日历保存请求")
public class CalendarEventSaveRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "事件标题")
    private String title;

    @Schema(description = "开始时间 yyyy-MM-dd HH:mm:ss")
    private String startTime;

    @Schema(description = "结束时间 yyyy-MM-dd HH:mm:ss；为空表示瞬时事件")
    private String endTime;

    @Schema(description = "是否全天事件")
    private Boolean allDay;

    @Schema(description = "事件类型 personal/meeting/task/birthday/holiday")
    private String eventType;

    @Schema(description = "地点")
    private String location;

    @Schema(description = "颜色（#RRGGBB）")
    private String color;

    @Schema(description = "提前提醒分钟数")
    private Integer remindMinutes;

    @Schema(description = "重复规则 NONE/DAILY/WEEKLY/MONTHLY/YEARLY")
    private String recurrenceRule;

    @Schema(description = "事件描述")
    private String content;

    /**
     * 20261107 新增：协同人（日程参与人）。
     *
     * <p>全量覆盖语义：每次保存以本列表为最终名单，null / 空数组 = 清空协同人
     * （与前端编辑器的「添加协同人 → 保存」交互一致）。</p>
     */
    @Schema(description = "协同人列表（全量覆盖）")
    private List<CalendarCollaboratorRef> collaborators;

    /** 20261107 新增：日程内容（富文本 HTML） */
    @Schema(description = "日程内容（富文本HTML）")
    private String richContent;

    /** 20261107 新增：日程附件（走通用 OSS 上传后的三要素） */
    @Schema(description = "日程附件列表")
    private List<CalendarAttachmentDTO> attachments;

    /**
     * 20261107 新增：重复明细。
     *
     * <p>类型与前端 payload 一致（对象而非字符串）；落库时由应用服务序列化成 JSON 文本。
     * 数字口径见 {@link CalendarRecurrenceDetailDTO}。</p>
     */
    @Schema(description = "重复明细（每周星期/每月按日或第几周周几/每年按月日、周几、季度日）")
    private CalendarRecurrenceDetailDTO recurrenceDetail;
}
