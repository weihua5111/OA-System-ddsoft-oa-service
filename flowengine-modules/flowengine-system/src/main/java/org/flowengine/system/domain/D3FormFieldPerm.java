package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** D3-02-02 表单权限/生命周期/报表/导入导出 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_d3_form_field_perm")
public class D3FormFieldPerm extends D3SliceEntity {
}
