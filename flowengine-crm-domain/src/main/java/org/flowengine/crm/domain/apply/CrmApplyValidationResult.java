package org.flowengine.crm.domain.apply;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 办公申请单表单校验结果（BP-03）。
 *
 * <p>20261103-chenweihua：此前 {@code ApprovalApplicationService.create} 对 form_data
 * 是**完全透传、零校验** —— 前端传什么就存什么。审批单是别人（审批人）要依据它做决定的凭据，
 * 字段缺失或取值非法时应该在提交那一刻就说清楚，而不是等审批人看到一张空表再去追问。
 *
 * <p><b>domain 层不抛异常</b>：本模块的 domain 层没有任何 throw（领域规则只描述事实，
 * 不做裁决），所以校验结果是「字段 + 错误清单」，
 * 由应用层把错误清单转成 ServiceException。
 */
@Data
public class CrmApplyValidationResult {

    /** 解析出来的申请单字段 */
    private CrmApplyFieldSet fields = CrmApplyFieldSet.empty();

    /** 中文错误清单（一条一句，直接给人看） */
    private List<String> errors = new ArrayList<>();

    /** 是否校验通过 */
    public boolean valid() {
        return errors.isEmpty();
    }

    /** 追加一条错误 */
    public void addError(String message) {
        errors.add(message);
    }
}
