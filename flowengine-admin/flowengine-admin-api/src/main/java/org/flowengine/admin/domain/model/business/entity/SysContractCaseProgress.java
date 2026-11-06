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
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 纠纷案件进展实体
 *
 * <p>20261106-chenweihua 纠纷处理时间轴：一案多进度，按 progress_date 正序渲染。
 * operator_id/operator_name 取登录态，不采信前端传值。</p>
 */
@Data
@Accessors(chain = true)
@TableName("sys_contract_case_progress")
public class SysContractCaseProgress implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long disputeId;

    /** 冗余合同ID：删合同时按它级联清理 */
    private Long contractId;

    /** 进度阶段（立案/开庭/判决/执行/结案等，自由文本，与纠纷主行 current_stage 不强制一致） */
    private String stage;

    private LocalDate progressDate;
    private String progressContent;
    private String progressResult;
    private String nextStep;
    private Long operatorId;
    private String operatorName;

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