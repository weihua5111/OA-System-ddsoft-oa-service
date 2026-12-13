package org.flowengine.infrastructure.studio.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** studio_ai_provider 持久化对象（M4 studio B2 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("studio_ai_provider")
public class StudioAiProviderPO {

    @TableId(type = IdType.ASSIGN_ID)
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
