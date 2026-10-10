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
 * 20261010-chenweihua
 * OKR 阻塞项持久化对象（fe_okr_blocker）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 POJO。
 *
 * <p>规范 §5.7：主键用雪花 ID（@TableId(type = IdType.ASSIGN_ID)）；
 * 条件查询全走 LambdaQueryWrapper，零 XML、零裸 SQL。
 */
@Data
@Accessors(chain = true)
@TableName("fe_okr_blocker")
public class FeOkrBlockerPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long keyResultId;

    private Long objectiveId;

    private Long cycleId;

    private String title;

    private String description;

    private String blockerType;

    private String severity;

    private String status;

    private String escalated;

    private Long escalateTo;

    private LocalDateTime escalateTime;

    private String resolveDesc;

    private Long ownerId;

    private Long deptId;

    private LocalDate dueDate;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
