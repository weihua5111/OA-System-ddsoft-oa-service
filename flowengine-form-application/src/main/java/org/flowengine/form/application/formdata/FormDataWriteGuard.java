package org.flowengine.form.application.formdata;

/**
 * 表单数据写入策略钩子（由流程模块实现）。
 *
 * <p>20261016-chenweihua：产品要求「流程结束后唯一能更新的是流程日志」。
 * 表单数据落 {@code fe_frm_*} 物理表，而该写入逻辑在 {@code flowengine-form-application} 模块，
 * 流程实例状态（{@code fe_wf_inst_info.status}）却归 workflow 模块管——
 * 两个模块<b>互不依赖</b>（form 不依赖 workflow，反向加依赖会形成分层倒置）。</p>
 *
 * <p><b>为什么不直接在本模块查 fe_wf_inst_info</b>：那是跨域直连别的聚合根的表，
 * 表名一改这里就编译不过，而且绕过了 workflow 侧的任何判定逻辑，
 * 将来 workflow 加了「冻结」之外的新规则（例如临时授权）这里根本不知道。</p>
 *
 * <p><b>为什么用 {@code ObjectProvider} 而不是直接注入</b>：本模块不依赖 workflow，
 * 接口实现由 workflow 模块以 Bean 形式提供。用可选注入，
 * 万一某个部署形态没装 workflow 模块，表单保存仍按原逻辑工作，
 * 不会因为找不到实现而启动失败或运行时报空指针。</p>
 *
 * <p><b>契约</b>：实现方在实例不允许写入时应抛异常阻断保存；
 * 本模块不捕获、不降级——静默忽略等于冻结失效。</p>
 */
public interface FormDataWriteGuard {

    /**
     * 断言该流程实例当前允许写入表单数据。
     *
     * @param instId 流程实例ID；为空时实现方应直接放行（由调用方的参数校验负责报错）
     */
    void assertWritable(String instId);
}
