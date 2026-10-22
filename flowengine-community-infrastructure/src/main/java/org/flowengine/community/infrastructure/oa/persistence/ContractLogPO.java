package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 合同操作日志 PO（复用基线表 fe_oa_contract_log）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("fe_oa_contract_log")
public class ContractLogPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;

    @TableField("contract_id")
    private Long contractId;

    @TableField("operate_type")
    private String operateType;

    @TableField("operate_content")
    private String operateContent;

    @TableField("operator")
    private String operator;

    @TableField("operate_time")
    private LocalDateTime operateTime;

    @TableField("del_flag")
    private String delFlag;
}
