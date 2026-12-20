package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_inventory_task")
public class AssetInventoryTaskPO extends AssetBasePO {

    private String taskNo;
    private String planNo;
    private String planName;
    private Long ownerId;
    private String ownerName;
    private String scopeText;
    private String assetIds;
    private String method;
    private String status;
    private LocalDate dueDate;
    private Integer checkCount;
    private Integer diffCount;
    private Integer locationAbnormalCount;
    private String remark;
    private String diffDetail;
}