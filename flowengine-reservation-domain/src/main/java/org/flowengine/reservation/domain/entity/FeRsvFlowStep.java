package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 流程步骤。
 * 20261007-chenweihua：对应 fe_rsv_flow_step。
 * step_key 决定对应 need_* 开关（如 accept→need_accept、dispatch→need_dispatch）；
 * auto_skip=1 时该步骤自动跳过，不做人工确认。
 * 本表无 del_flag：步骤的生命周期完全跟随模板，模板删除时级联物理删除。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_flow_step")
public class FeRsvFlowStep implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属流程模板主键 fe_rsv_flow_template.id */
    private Long templateId;

    /** 步骤序号，同一模板内唯一（uk_rsv_flow_step） */
    private Integer stepNo;

    /** 步骤语义键：accept/dispatch/provider_confirm/applicant_confirm/service_form/start/finish/result_confirm/review */
    private String stepKey;

    /** 1 启用 / 0 停用 */
    private String enabled;

    /** 1 自动跳过 / 0 需人工操作 */
    private String autoSkip;

    /** 执行人类型：applicant 申请人 / provider 服务方 / admin 管理员 / auto 系统 */
    private String executorType;

    /** 步骤超时分钟数，0 表示不设超时 */
    private Integer timeoutMinutes;

    /** 排序号，同模板内升序 */
    private Integer sort;
}