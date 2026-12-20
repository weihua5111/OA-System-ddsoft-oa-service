package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import java.time.LocalDateTime;

/** 库存流水 Append-only；没有 revision 字段，结构上不给 UPDATE 留入口。 */
@Data
public class AssetSpareTxn {

    private Long id;
    private String tenantId;
    private String delFlag = "0";
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;

    private String partCode;
    private String partName;
    private String txnType;
    private Integer quantity;
    private String location;
    private String batchNo;
    private String refNo;
    private Long operatorId;
    private String operatorName;
    private LocalDateTime txnTime;
}
