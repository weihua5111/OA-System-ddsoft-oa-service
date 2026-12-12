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
 * CRM 日程持久化对象（fe_crm_schedule）。
 * 规范 §1.1：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 POJO。
 *
 * <p>规范 §1.7：主键用雪花 ID（@TableId(type = IdType.ASSIGN_ID)）；
 * 条件查询全走 LambdaQueryWrapper，零 XML、零裸 SQL。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_schedule", autoResultMap = true)
public class FeCrmSchedulePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String title;

    private String scheduleType;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private String status;

    private String location;

    private String content;

    private String remindType;

    private Long creatorId;

    private String creatorName;

    private Long ownerId;

    private String ownerName;

    private Long deptId;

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
