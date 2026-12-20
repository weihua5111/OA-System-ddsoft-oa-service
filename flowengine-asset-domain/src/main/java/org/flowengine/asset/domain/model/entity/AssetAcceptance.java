package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

/** 验收单；一次验收可建多张卡片，生成的资产ID列表随单留痕；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetAcceptance extends AssetBaseEntity {

    private String acceptanceNo;
    private Long orderId;
    private String orderNo;
    private LocalDateTime acceptDate;
    private Long acceptorId;
    private String acceptorName;
    private Integer itemCount;
    private String createdAssetIds;
    private String status;
    private String remark;
}