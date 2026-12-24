package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** D3-08-01 OA Office/OnlyOffice 文档/表格/演示/版本 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_d3_office_doc")
public class D3OfficeDocument extends D3SliceEntity {
}
