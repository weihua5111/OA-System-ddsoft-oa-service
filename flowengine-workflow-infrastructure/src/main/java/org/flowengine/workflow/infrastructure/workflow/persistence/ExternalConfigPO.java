package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 外部系统配置PO - 高性能设计
 * 用于外部系统对接时的配置管理
 */
@Data
@TableName("oa_external_config")
public class ExternalConfigPO implements Serializable {

    @TableId(type = IdType.INPUT)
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
