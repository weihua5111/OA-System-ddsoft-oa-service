package org.flowengine.avue.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.avue.application.AvueMetaService;
import org.flowengine.avue.application.dto.AvueFieldVO;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 20261003-chenweihua：Avue 字段来源解析（R2-1 / R2-2 的配置期接口）
 * <p>
 * 只读：不写任何业务表，也不参与流程流转。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/avue/meta")
public class AvueMetaController {

    private final AvueMetaService metaService;

    /**
     * 字段候选列表
     *
     * @param source      form=常规表单 flow_step=流程步骤表单
     * @param formKey     表单 key（source=form 必填）
     * @param formVersion 表单版本（可空，取最新）
     * @param flowId      流程定义 ID（source=flow_step 必填）
     * @param stepKey     步骤 key（source=flow_step 必填）
     * @param draft       1=表单未发布，直接解析设计态 JSON
     */
    @SaCheckPermission("avue:config:query")
    @GetMapping("/fields")
    public R<List<AvueFieldVO>> fields(@RequestParam(defaultValue = "form") String source,
                                       @RequestParam(required = false) String formKey,
                                       @RequestParam(required = false) Integer formVersion,
                                       @RequestParam(required = false) String flowId,
                                       @RequestParam(required = false) String stepKey,
                                       @RequestParam(defaultValue = "0") String draft) {
        List<AvueFieldVO> fields = metaService.resolveFields(source, formKey, formVersion,
                flowId, stepKey, "1".equals(draft));
        return R.ok(fields);
    }

    /**
     * 流程的步骤下拉，供绑定面板"流程 → 步骤"级联
     */
    @SaCheckPermission("avue:config:query")
    @GetMapping("/steps")
    public R<List<Map<String, Object>>> steps(@RequestParam String flowId) {
        return R.ok(metaService.listSteps(flowId));
    }

    /**
     * 实例列候选（流程状态/当前处理人等）
     */
    @SaCheckPermission("avue:config:query")
    @GetMapping("/instance-columns")
    public R<List<AvueFieldVO>> instanceColumns() {
        return R.ok(metaService.instanceColumns());
    }
}
