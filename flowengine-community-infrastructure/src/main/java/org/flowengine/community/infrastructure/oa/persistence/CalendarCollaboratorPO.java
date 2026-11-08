package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * 20261107-chenweihua-日程协同人PO（fe_oa_calendar_collaborator）
 *
 * <p>规范 §1.1：表映射注解只出现在 infrastructure 侧 PO，领域实体保持纯 POJO。</p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_calendar_collaborator")
public class CalendarCollaboratorPO extends OaBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 日程序列主记录 id */
    @TableField("event_id")
    private Long eventId;

    @TableField("user_id")
    private Long userId;

    /** 姓名快照，展示不回查用户表 */
    @TableField("user_name")
    private String userName;

    @TableField("avatar")
    private String avatar;
}
