package org.flowengine.superform.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 超级表单实例与业务记录的关联实体
 * <p>
 * 任务/目标/日程/信息文章都是各域的真实业务记录（collab_task / fe_okr_objective /
 * fe_oa_calendar_event / info_article），这些是存量表且跨四个域，
 * 不加实例外键列以免侵入既有表结构与查询。实例归属由本表表达：
 * 一行 = "某实例名下有某条某类型的业务记录"。
 *
 * 新增超级表单实例记录关联实体。
 */
@Data
@Accessors(chain = true)
@TableName("super_form_instance_record")
public class SuperFormInstanceRecord implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID（雪花ID，Jackson 序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 超级表单实例ID（super_form_instance.id） */
    private Long instanceId;

    /** 业务类型（task=任务 schedule=日程 goal=目标 info=信息文章） */
    private String bizType;

    /** 业务记录ID（各域业务表主键） */
    private String bizId;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 逻辑删除标志（0存在 1删除） */
    private String delFlag;

    /** 关联登记缺省：业务类型/记录ID trim，删除标志落 0（主键由应用层雪花生成后传入） */
    public SuperFormInstanceRecord initForCreate(Long id, Long instanceId, String bizType,
                                                 String bizId, String createBy) {
        return setId(id)
                .setInstanceId(instanceId)
                .setBizType(bizType.trim())
                .setBizId(bizId.trim())
                .setCreateBy(createBy)
                .setCreateTime(LocalDateTime.now())
                .setDelFlag("0");
    }
}
