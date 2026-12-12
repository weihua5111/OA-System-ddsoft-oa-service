package org.flowengine.crm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * CRM 工作报告持久化对象（fe_crm_work_report）。
 * 规范 §1.1：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 POJO。
 *
 * <p>规范 §1.7：主键用雪花 ID（@TableId(type = IdType.ASSIGN_ID)）；
 * 条件查询全走 LambdaQueryWrapper，零 XML、零裸 SQL。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_work_report", autoResultMap = true)
public class FeCrmWorkReportPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String reportNo;

    private String reportType;

    private String title;

    private String content;

    private String workSummary;

    private String workPlan;

    private Long submitterId;

    private String submitterName;

    private Long deptId;

    /** 接收人 id（BP-13：报告统计「提交给我的」这一档要按它过滤） */
    private Long recipientId;

    /** 接收人姓名 */
    private String recipientName;

    private LocalDateTime submitTime;

    private LocalDate periodStart;

    private LocalDate periodEnd;

    private String status;

    private String remark;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    private Long updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
