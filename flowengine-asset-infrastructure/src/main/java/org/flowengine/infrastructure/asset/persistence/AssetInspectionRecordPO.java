package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_inspection_record")
public class AssetInspectionRecordPO extends AssetBasePO {

    private Long taskId;
    private String taskNo;
    private Long assetId;
    private Long operatorId;
    private String operatorName;
    private LocalDateTime recordTime;
    private String latitude;
    private String longitude;
    private String photoFileIds;
    private String readings;
    private String result;
    private String abnormalDesc;
    private String workOrderNo;
    private String remark;
}