package org.flowengine.form.application.formdata;

import java.util.UUID;

/**
 * 20261013-chenweihua: 业务主键（biz_key）生成
 *
 * <p>为什么要 bizKey：原设计把 {@code (inst_id, step_id)} 当业务唯一键，导致数据必须挂在流程实例上，
 * 非流程场景（独立填报、数据收集）根本存不进去 —— {@code FormDataSaveService} 校验
 * {@code instId == null} 直接返回失败。用户需求是「以后不管什么地方用这个表单新建的数据
 * 都保存到这个表中」，所以唯一键必须换成<b>与流程无关</b>的 bizKey。</p>
 *
 * <p><b>为什么不给 bizKey 加 formKey 前缀</b>：物理表是「一表单一版本一张表」，
 * 表内已有 {@code form_key} 列且唯一约束是 {@code (form_key, biz_key)}，
 * 再把 formKey 拼进 bizKey 只会让键变长、且和存量回填格式 {@code fd_1:{inst_id}} 不一致。
 * 跨表单的唯一性由数据库约束保证，不需要在键里编码。</p>
 *
 * <p><b>跨版本稳定性</b>：bizKey 在同一表单的<b>不同版本</b>间必须一致，
 * 否则 v1 和 v2 的同一条业务数据对不上号。流程键 {@code {instId}:{stepId}} 天然满足 ——
 * 它只由流程上下文决定，与表单版本无关。反之 standalone 键每次生成都是新 UUID，
 * 跨版本无法自动对齐，若需要对齐应由调用方显式传入既有 bizKey。</p>
 */
public final class BizKeyGenerator {

    /** 独立场景键的前缀，便于按前缀识别/统计独立数据 */
    public static final String STANDALONE_PREFIX = "standalone:";

    /** 流程场景 stepId 缺省值（步骤键为空时使用，保证键结构稳定） */
    private static final String DEFAULT_STEP = "main";

    private BizKeyGenerator() {
    }

    /**
     * 流程场景：{@code {instId}:{stepId}}，跨版本稳定（方案 §6.3 残留问题 C）。
     *
     * <p>instId 为 null 时不抛异常，返回以冒号开头的 {@code ":{stepId}"} ——
     * 让调用方能看出「这里本该有流程实例但没有」，而不是被一个 NPE 打断整个保存流程。
     * 注意这种键<b>不适合</b>作为长期业务标识，应改走 {@link #standalone()}。</p>
     */
    public static String forProcess(String instId, String stepId) {
        String i = instId == null ? "" : instId.trim();
        String s = (stepId == null || stepId.isBlank()) ? DEFAULT_STEP : stepId.trim();
        return i + ":" + s;
    }

    /** 独立场景：{@code standalone:{uuid}}，全局唯一 */
    public static String standalone() {
        return STANDALONE_PREFIX + UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * 智能分流：instId 为空走 standalone，否则走流程键。
     *
     * <p>这是<b>唯一</b>推荐给调用方用的入口 —— 它把「有没有流程上下文」这个判断
     * 收在一处。调用方自己写 {@code if (instId != null)} 再挑方法，
     * 是把同一个判断散落到几十个调用点，早晚会有一处写反。</p>
     */
    public static String generate(String instId, String stepId) {
        return (instId == null || instId.isBlank()) ? standalone() : forProcess(instId, stepId);
    }
}
