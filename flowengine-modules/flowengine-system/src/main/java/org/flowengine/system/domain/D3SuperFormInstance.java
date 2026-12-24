package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** D3-03-01 SuperForm 配置/实例/协作/记录/表格 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_d3_superform_inst")
public class D3SuperFormInstance extends D3SliceEntity {
}
