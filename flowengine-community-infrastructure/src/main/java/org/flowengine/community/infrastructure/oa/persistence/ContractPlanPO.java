package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 合同收付/履约计划 PO（复用基线表 fe_oa_contract_plan，一期不新增列）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("fe_oa_contract_plan")
public class ContractPlanPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;

    @TableField("contract_id")
    private Long contractId;

    @TableField("plan_date")
    private LocalDateTime planDate;

    @TableField("plan_amount")
    private BigDecimal planAmount;

    @TableField("actual_amount")
    private BigDecimal actualAmount;

    /** receive 应收 / pay 应付 */
    @TableField("plan_type")
    private String planType;

    /** pending 未收/付 / done 已结清 / overdue 逾期 */
    @TableField("status")
    private String status;

    @TableField("remark")
    private String remark;

    @TableField("create_by")
    private String createBy;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_by")
    private String updateBy;

    @TableField("update_time")
    private LocalDateTime updateTime;

    @TableField("del_flag")
    private String delFlag;
}
