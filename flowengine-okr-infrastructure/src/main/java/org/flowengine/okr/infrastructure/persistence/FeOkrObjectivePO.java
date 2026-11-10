package org.flowengine.okr.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 20261010-chenweihua
 * OKR 目标 O持久化对象（fe_okr_objective）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 POJO。
 *
 * <p>规范 §5.7：主键用雪花 ID（@TableId(type = IdType.ASSIGN_ID)）；
 * 条件查询全走 LambdaQueryWrapper，零 XML、零裸 SQL。
 */
@Data
@Accessors(chain = true)
@TableName("fe_okr_objective")
public class FeOkrObjectivePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long cycleId;

    private Long parentId;

    private String objectiveNo;

    private String title;

    /**
     * 目标说明：服务层是无条件覆盖（{@code exist.setDescription(objective.getDescription())}），
     * 但全局 updateStrategy=NOT_NULL 会让 updateById 跳过 null 列，
     * 于是「把说明框删空再保存」清不掉旧值。按列声明 ALWAYS（3.5.17 里等价于早先的 IGNORED）
     * 让覆盖语义落到实处（口径同 FeOkrPlanPO / FeOkrKeyResultPO，20261110-chenweihua）。
     */
    @TableField(value = "description", updateStrategy = FieldStrategy.ALWAYS)
    private String description;

    private Integer level;

    private Long ownerId;

    private Long deptId;

    private BigDecimal weight;

    private Integer progress;

    private String status;

    private String objectiveType;

    private Long projectId;

    private String projectNo;

    private String isPublic;

    /**
     * 可见性档位（20261110-chenweihua 新增，需求 8）。
     * 列名 visibility，与领域实体同名同义，取值见 ObjectiveVisibilityEnum。
     */
    private String visibility;

    /** 目标附件 JSON 数组，列名 attach_json（20261107-chenweihua 新增） */
    @TableField("attach_json")
    private String attachJson;

    /** 参与人 JSON 数组，列名 participant_json（20261107-chenweihua 新增） */
    @TableField("participant_json")
    private String participantJson;

    /** 抄送人 JSON 数组，列名 cc_json（20261107-chenweihua 新增） */
    @TableField("cc_json")
    private String ccJson;

    private String abandonReason;

    private Integer sortOrder;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
