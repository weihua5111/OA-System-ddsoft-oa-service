package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 风控案例库实体
 *
 * <p>20261106-chenweihua 全局案例表（不挂合同），供风险识别与人工录入时参考同类案件的处置
 * 过程与教训；use_count 记录被引用次数，用于案例热度排序（辅助识别，非主流程）。</p>
 */
@Data
@Accessors(chain = true)
@TableName("sys_contract_risk_case")
public class SysContractRiskCase implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String caseNo;
    private String title;

    /** amount|deadline|compliance|performance|credit */
    private String category;

    /** low|medium|high|extreme */
    private String level;

    private String description;
    private String handling;
    private String lesson;
    private Integer useCount;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    private String remark;
}