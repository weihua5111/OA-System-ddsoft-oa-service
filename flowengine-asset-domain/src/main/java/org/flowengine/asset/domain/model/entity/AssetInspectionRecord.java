package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

/** 点检执行记录；定位与照片留痕，异常结果可追溯；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AssetInspectionRecord extends AssetBaseEntity {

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