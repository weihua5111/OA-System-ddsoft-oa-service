package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** D3-04-01 AVUE 配置/绑定/数据/字段迁移/自由流/元数据 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_d3_avue_config")
public class D3AvueConfig extends D3SliceEntity {
}
