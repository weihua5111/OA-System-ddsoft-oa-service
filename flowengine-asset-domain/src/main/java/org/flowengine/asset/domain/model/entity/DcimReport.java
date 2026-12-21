package org.flowengine.asset.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

/** DCIM 报表与大屏；报表只存汇总快照口径，明细复用各模块数据，不重复采集；纯领域对象，无框架注解。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DcimReport extends AssetBaseEntity {
    private String reportType;
    private String name;
    private LocalDateTime generatedAt;
    private String summary;
}
