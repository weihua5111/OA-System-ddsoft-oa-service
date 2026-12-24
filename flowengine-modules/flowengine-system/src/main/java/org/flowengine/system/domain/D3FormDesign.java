package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** D3-02-01 表单设计/应用/数据/字段生命周期 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_d3_form_design")
public class D3FormDesign extends D3SliceEntity {
}
