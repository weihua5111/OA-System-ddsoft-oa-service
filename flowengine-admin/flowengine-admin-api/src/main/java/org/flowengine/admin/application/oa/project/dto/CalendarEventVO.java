package org.flowengine.admin.application.oa.project.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 20261106-chenweihua-个人日历事件视图
 *
 * <p>重复事件在查询时按窗口展开，同一个序列会返回多条：{@code seriesId} 指向序列主记录，
 * {@code recurring=true}，前端把它当作「同一条日程的多次发生」展示与编辑
 * （编辑/删除作用于整个序列，与移动端日历的常见口径一致）。</p>
 */
@Data
@Schema(description = "个人日历事件")
public class CalendarEventVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "事件ID（重复事件为序列主记录ID）")
    private String id;

    @Schema(description = "事件标题")
    private String title;

    @Schema(description = "事件描述")
    private String content;

    @Schema(description = "本次发生的开始时间 yyyy-MM-dd HH:mm:ss")
    private String startTime;

    @Schema(description = "本次发生的结束时间 yyyy-MM-dd HH:mm:ss")
    private String endTime;

    @Schema(description = "是否全天事件")
    private Boolean allDay;

    @Schema(description = "事件类型 personal/meeting/task/birthday/holiday")
    private String eventType;

    @Schema(description = "事件类型名称")
    private String eventTypeName;

    @Schema(description = "地点")
    private String location;

    @Schema(description = "颜色")
    private String color;

    @Schema(description = "提前提醒分钟数")
    private Integer remindMinutes;

    @Schema(description = "重复规则 NONE/DAILY/WEEKLY/MONTHLY/YEARLY")
    private String recurrenceRule;

    @Schema(description = "是否为重复事件的一次发生")
    private Boolean recurring;

    @Schema(description = "重复序列主记录ID；非重复事件与 id 相同")
    private String seriesId;

    @Schema(description = "重复序列主记录的开始时间（编辑序列时的锚点）；非重复事件与 startTime 相同")
    private String seriesStartTime;

    @Schema(description = "重复序列主记录的结束时间；非重复事件与 endTime 相同")
    private String seriesEndTime;

    @Schema(description = "创建人ID")
    private String createBy;

    @Schema(description = "创建时间")
    private String createTime;

    @Schema(description = "更新时间")
    private String updateTime;

    /** 20261107 新增：协同人（重复事件的每一次发生都会带同一份名单，前端按序列展示） */
    @Schema(description = "协同人列表")
    private List<CalendarCollaboratorRef> collaborators;

    /** 20261107 新增：日程内容（富文本 HTML） */
    @Schema(description = "日程内容（富文本HTML）")
    private String richContent;

    /** 20261107 新增：日程附件 */
    @Schema(description = "日程附件列表")
    private List<CalendarAttachmentDTO> attachments;

    /** 20261107 新增：重复明细（对象结构，前端直接渲染联动项） */
    @Schema(description = "重复明细")
    private CalendarRecurrenceDetailDTO recurrenceDetail;
}
