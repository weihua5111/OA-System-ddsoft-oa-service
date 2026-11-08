package org.flowengine.community.domain.model.oa.calendar;

import java.time.LocalDateTime;

/**
 * 20261107-chenweihua-日程工作情况回复（详情页时间轴，类似评论）
 *
 * <p>字段与前端 CalendarWorkComment 一一对应：内容、进行中/已完成状态、
 * 附件 JSON、被 @ 人员 JSON。附件与 @ 名单以 JSON 文本列存库（与 OKR 目标回复同口径），
 * 序列化/反序列化在基础设施层完成，领域模型只透传文本。</p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class CalendarReply {

    private Long id;
    /** 日程序列主记录 id */
    private Long eventId;
    private String content;
    /** ongoing 进行中 / done 已完成 */
    private String workStatus;
    /** 附件 JSON：[{"ossId":"..","name":"..","url":".."}] */
    private String attachJson;
    /** 被@人员 JSON：[{"id":"..","name":".."}] */
    private String mentionJson;
    /** 回复人 id（create_by 存的是操作人字符串，这里给业务侧一个数值口径） */
    private String createBy;
    /** 回复人昵称快照 */
    private String createByName;
    private LocalDateTime createTime;

    public CalendarReply() {
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getEventId() { return eventId; }
    public void setEventId(Long eventId) { this.eventId = eventId; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getWorkStatus() { return workStatus; }
    public void setWorkStatus(String workStatus) { this.workStatus = workStatus; }
    public String getAttachJson() { return attachJson; }
    public void setAttachJson(String attachJson) { this.attachJson = attachJson; }
    public String getMentionJson() { return mentionJson; }
    public void setMentionJson(String mentionJson) { this.mentionJson = mentionJson; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public String getCreateByName() { return createByName; }
    public void setCreateByName(String createByName) { this.createByName = createByName; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
}
