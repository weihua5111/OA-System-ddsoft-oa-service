package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** D3-05-02 Studio AI 生成/编辑/发布/代码导出 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_d3_studio_ai_gen")
public class D3StudioAiGen extends D3SliceEntity {
}
