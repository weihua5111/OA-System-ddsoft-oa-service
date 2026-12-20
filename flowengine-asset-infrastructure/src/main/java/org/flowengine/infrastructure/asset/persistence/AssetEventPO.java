package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Append-only 流水。20261219-chenweihua：本 PO 没有 update_* 列，结构上不给 UPDATE 留字段。
 */
@Data
@TableName("fe_asset_event")
public class AssetEventPO {

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private Long assetId;
    private String assetNo;
    private String eventType;
    private String fromValue;
    private String toValue;
    private Long billId;
    private String billNo;
    private LocalDateTime eventTime;
    private Long deptId;
    private Long locationId;
    private Long operator;
    private String operatorName;
    private String remark;
    private String tenantId;
    private String delFlag;
    private Long createBy;
    private LocalDateTime createTime;
}
