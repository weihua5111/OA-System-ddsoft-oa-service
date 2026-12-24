package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** D3-05-01 Studio 项目/页面/画布/组件/模板/素材 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_d3_studio_project")
public class D3StudioProject extends D3SliceEntity {
}
