package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.form.application.formdata.FormDataWriteGuard;
import org.springframework.stereotype.Component;

/**
 * 表单写入冻结钩子的流程侧实现。
 *
 * <p>20261016-chenweihua：见 {@code FormDataWriteGuard} 的接口注释——
 * 表单数据落 {@code fe_frm_*}（form 模块），实例状态归 workflow 模块管，
 * 两模块互不依赖，用「接口在 form 模块、实现Bean 在 workflow 模块」的方式打通。</p>
 */
@Component
@RequiredArgsConstructor
public class WorkflowFormDataWriteGuard implements FormDataWriteGuard {

    private final ProcessInstanceAccessGuard accessGuard;

    @Override
    public void assertWritable(String instId) {
        accessGuard.assertWritable(instId);
    }
}
