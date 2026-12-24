package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** D3-06-01 Teable/低代码/超级业务/应用管理 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_d3_teable_app")
public class D3TeableApp extends D3SliceEntity {
}
