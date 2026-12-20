package org.flowengine.asset.domain.model.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 资产域通用列。20261219-chenweihua：显式 revision 与 del_flag，
 * 不交给 @TableLogic/@Version 隐式处理，避免更新条件在领域层不可见。
 */
@Data
public abstract class AssetBaseEntity {

    private Long id;
    private String tenantId;
    private String delFlag = "0";
    private Integer revision = 0;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
