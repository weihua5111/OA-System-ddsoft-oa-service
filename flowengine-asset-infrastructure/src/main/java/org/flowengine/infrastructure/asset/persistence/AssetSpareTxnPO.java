package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("fe_asset_spare_txn")
public class AssetSpareTxnPO {

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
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
