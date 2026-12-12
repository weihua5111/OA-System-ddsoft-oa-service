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
 * CRM 短信群发统计投影（fe_crm_sms_task）。
 *
 * <p><b>为什么单独建一个投影而不复用业务侧的持久化对象</b>：
 * 统计只读三列（状态 / 已发送条数 / 删除标记），而记录域的持久化对象由另一条线在写。
 * 统计是只读聚合，等记录域的文件到位再联调会让整条统计链路等在别人的进度上；
 * 这张投影只映射统计真正用到的列，改动面小到不会与记录域互相踩。
 *
 * <p>同一个物理表被两个实体映射是允许的：映射关系按实体类缓存，彼此独立。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_sms_task", autoResultMap = true)
public class FeCrmStatSmsTaskPO {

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
