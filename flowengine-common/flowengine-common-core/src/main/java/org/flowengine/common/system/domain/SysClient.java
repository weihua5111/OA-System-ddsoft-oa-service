package org.flowengine.common.system.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.IdType;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

@Data
@EqualsAndHashCode(callSuper = false)
@TableName("sys_oauth_client")
public class SysClient extends BaseEntity {
    /**
     * 客户端ID
     */
    @TableId(value = "client_id", type = IdType.INPUT)
    private String clientId;
    private String clientSecret;
    private String clientName;
    private String grantTypes;
    private String tokenPrefix;
    private Integer accessTokenValidity;
    private Integer refreshTokenValidity;
    private String scopes;
    private String redirectUri;
    private String description;
    private String status;
}
