package org.flowengine.okr.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * OKR 计划持久化对象（fe_okr_plan）。
 * 开发时间：2026-11-10 作者：chenweihua
 *
 * <p>规范 §5.3：表映射注解只出现在 infrastructure 侧 PO，领域实体保持纯 POJO；
 * 规范 §5.7：主键雪花 ID，条件查询全走 LambdaQueryWrapper，零 XML、零裸 SQL。
 */
@Data
@Accessors(chain = true)
@TableName("fe_okr_plan")
public class FeOkrPlanPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long krId;

    private Long objectiveId;

    private Long cycleId;

    private String title;

    private String description;

    /** 计划附件 JSON 数组，列名 attach_json（20261110-chenweihua 新增，与目标同构） */
    @TableField("attach_json")
    private String attachJson;

    private LocalDate startDate;

    private LocalDate endDate;

    private Long ownerId;

    private Long deptId;

    private Integer sortOrder;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
