package org.flowengine.studio.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Studio AI 供应商配置实体。
 * <p>
 * 对应 studio_ai_provider。apiKeyCipher 只在仓储边界解密，DTO/摘要禁止携带明文。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
@Data
@Accessors(chain = true)
@TableName("studio_ai_provider")
public class StudioAiProvider implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 租户 ID；缺省 000000 */
    private String tenantId;

    private String name;

    /** OPENAI_COMPATIBLE / ANTHROPIC */
    private String providerType;

    private String baseUrl;

    private String model;

    /** API Key 密文 */
    private String apiKeyCipher;

    /** 1 启用 0 停用 */
    private String enabled;

    private Integer timeoutSeconds;

    private Integer maxOutputTokens;

    private Integer maxConcurrent;

    private Integer sortNo;

    private Integer revision;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String delFlag;
}
