package org.flowengine.workflow.application.workflow.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 外部系统配置保存入参（wfapi1 M3 api 层瘦身，op1 口径）。
 *
 * <p><b>为什么存在</b>：{@code ExternalUseController.saveConfig} 的 @RequestBody
 * 原直绑 infrastructure 的 {@code ExternalConfigPO}，是 M3 workflow 的同域反向边。
 * 本 DTO 字段名/类型/声明顺序与 PO 逐字一致、零 Jackson 注解、零校验注解
 * （PO 亦无校验注解，@Validated 在两侧均为空操作），JSON 绑定语义等价由
 * {@code ExternalConfigPoDtoJsonEquivalenceTest} 双 Jackson 锁定。
 *
 * <p><b>刻意不复用既有 {@link ExternalConfigDTO}</b>：该 DTO 字段集不同
 * （缺 authType/allowedProcIds/createBy/updateBy，多 id），且带 @NotBlank 校验、
 * 对应的 saveConfig(ExternalConfigDTO) 重载语义不同（强制 enabled=1、status 缺省 1），
 * 换绑会改变行为，违反功能不变红线。
 *
 * <p>落库转换收进 infrastructure 适配器 {@code ExternalConfigSaveRepositoryAdapter}（本 DTO 实现领域接口 ExternalConfigSaveData）：
 * 适配器面向领域接口全字段显式拷贝为 PO，insert/update 分支与时间回填口径零变化。
 */
@Data
public class ExternalConfigSaveDTO implements org.flowengine.workflow.domain.model.config.ExternalConfigSaveData {

    private String configId;

    /** 外部系统标识 */
    private String externalSystem;

    /** API密钥 */
    private String apiKey;

    /** 密钥 */
    private String secretKey;

    /** 回调URL */
    private String callbackUrl;

    /** 授权类型: api_key, oauth2, jwt */
    private String authType;

    /** 允许的流程ID列表(JSON数组) */
    private String allowedProcIds;

    /** 是否启用: 0-禁用, 1-启用 */
    private Integer enabled;

    /** 状态 */
    private Integer status;

    /** 描述 */
    private String description;

    /** 删除标志: 0-正常, 1-删除 */
    private Integer delFlag;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 创建人 */
    private String createBy;

    /** 更新人 */
    private String updateBy;
}