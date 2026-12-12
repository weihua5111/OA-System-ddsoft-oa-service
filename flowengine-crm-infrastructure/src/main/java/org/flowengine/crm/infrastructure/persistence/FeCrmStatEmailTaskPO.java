package org.flowengine.crm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * CRM 邮件群发统计投影（fe_crm_email_task）。
 *
 * <p>与短信群发投影同理由：只映射统计用到的列，与记录域的业务持久化对象解耦，
 * 避免统计链路被记录域的进度卡住。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_email_task", autoResultMap = true)
public class FeCrmStatEmailTaskPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 群发状态：draft / pending_audit / audit_failed / pending_send / sent */
    private String status;

    /** 已发送条数 */
    private Integer sentCount;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private String delFlag;

    /** 租户号 */
    private String tenantId;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
