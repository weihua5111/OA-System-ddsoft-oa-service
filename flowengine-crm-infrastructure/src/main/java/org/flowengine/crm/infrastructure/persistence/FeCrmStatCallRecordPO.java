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
 * CRM 通话记录统计投影（fe_crm_call_record）。
 *
 * <p>与短信 / 邮件群发投影同理由：统计只需要条数与删除标记，
 * 不与记录域的业务持久化对象耦合。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_call_record", autoResultMap = true)
public class FeCrmStatCallRecordPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private String delFlag;

    /** 租户号 */
    private String tenantId;

    /** 通话时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime callTime;
}
