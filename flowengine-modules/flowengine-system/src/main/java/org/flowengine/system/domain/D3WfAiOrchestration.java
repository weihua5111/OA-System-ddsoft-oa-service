package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** D3-01-03 流程 AI 节点、自然语言编排与仿真 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_d3_wf_ai_orch")
public class D3WfAiOrchestration extends D3SliceEntity {
}
