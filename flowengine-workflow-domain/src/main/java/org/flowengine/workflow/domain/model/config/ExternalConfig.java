package org.flowengine.workflow.domain.model.config;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 外部系统配置领域模型（对应 oa_external_config 表）。
 * <p>
 * 字段与 {@code ExternalConfigPO} 逐字同名同序（15 字段平移），
 * 供 ExternalUseService 的鉴权/开关/读取路径消费，落库转换由
 * {@code ExternalConfigRepositoryAdapter} 面向本模型完成。
 * 与 {@link ExternalConfigSaveData}（保存入参视图）刻意分立：
 * 后者是 api DTO 面向适配器的单向写入契约，本模型承载读侧全字段。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExternalConfig {

    /** 配置主键（字符串 UUID，IdType.INPUT） */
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