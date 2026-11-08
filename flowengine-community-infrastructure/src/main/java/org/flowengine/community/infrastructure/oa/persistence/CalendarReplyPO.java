package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * 20261107-chenweihua-日程工作情况回复PO（fe_oa_calendar_reply）
 *
 * <p>attach_json / mention_json 是 TEXT 列存 JSON 文本，PO 用 String 原样读写；
 * 不挂 JsonbTypeHandler —— 那是 jsonb 列专用，TEXT 列挂它反而改变落库语义。</p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_calendar_reply")
public class CalendarReplyPO extends OaBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 日程序列主记录 id */
    @TableField("event_id")
    private Long eventId;

    @TableField("content")
    private String content;

    /** ongoing 进行中 / done 已完成 */
    @TableField("work_status")
    private String workStatus;

    /** 附件 JSON 文本：[{"ossId","name","url"}] */
    @TableField("attach_json")
    private String attachJson;

    /** 被@人员 JSON 文本：[{"id","name"}] */
    @TableField("mention_json")
    private String mentionJson;

    /** 回复人昵称快照 */
    @TableField("create_by_name")
    private String createByName;
}
