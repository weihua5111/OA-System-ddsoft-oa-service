package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** D3-09-01 桌面端与 Web 核心一致 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_d3_desktop_sync")
public class D3DesktopSync extends D3SliceEntity {
}
