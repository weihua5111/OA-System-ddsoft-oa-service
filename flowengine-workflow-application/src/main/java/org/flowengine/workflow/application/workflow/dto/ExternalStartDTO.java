package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.Map;

/**
 * 外部启动流程DTO
 */
@Data
@Schema(description = "外部启动流程")
public class ExternalStartDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 流程ID */
    @Schema(description = "流程ID")
    private String procId;

    /** 流程实例ID */
    @Schema(description = "流程实例ID")
    private String instId;

    /** 业务数据JSON */
    @Schema(description = "业务数据JSON")
    private String businessData;

    /** 表单数据JSON */
    @Schema(description = "表单数据JSON")
    private String formData;

    /** 启动人登录名 */
    @Schema(description = "启动人登录名")
    private String loginName;

    /** 业务键 */
    @Schema(description = "业务键")
    private String businessKey;

    /** 业务类型 */
    @Schema(description = "业务类型")
    private String businessType;

    /** 标题 */
    @Schema(description = "标题")
    private String title;

    /** API密钥 */
    @Schema(description = "API密钥")
    private String apiKey;

    /** 流程变量 */
    @Schema(description = "流程变量")
    private Map<String, Object> variables;

    /**
     * 20261102-新增：匿名发起页填的「申请人姓名」。
     * 只用于外部免登录发起（{@code /workflow/external/anon/start}）。
     * inst_info 表没有存放申请人姓名的列（starter 只能是固定游客账号），
     * 因此与 applicantPhone 一起写成两个**固定键**的流程变量，供表单/网关取值。
     */
    @Schema(description = "申请人姓名（匿名发起场景用）")
    private String applicantName;

    /**
     * 20261102-新增：匿名发起页填的「联系电话」。
     * 与 variables 的区别：variables 是任意键值（外部系统对接通道用，有 apiKey 鉴权），
     * 匿名通道会整体丢弃 variables，只认这两个固定字段，杜绝匿名注入任意流程变量
     * （Flowable 变量能左右网关分支与审批人解析，放开等于把审批流交给外部访客）。
     */
    @Schema(description = "申请人联系电话（匿名发起场景用）")
    private String applicantPhone;
}
