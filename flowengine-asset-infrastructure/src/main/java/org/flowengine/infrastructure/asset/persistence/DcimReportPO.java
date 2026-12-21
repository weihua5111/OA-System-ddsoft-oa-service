package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_dcim_report")
public class DcimReportPO extends AssetBasePO {
    private String reportType;
    private String name;
    private LocalDateTime generatedAt;
    private String summary;
}
