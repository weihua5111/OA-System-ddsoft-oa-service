package org.flowengine.workflow.application.workflow.service;

/**
 * 流程版本号解析工具。
 *
 * <p>20261016-chenweihua：<code>fe_wf_inst_info.proc_id</code> 存的是 Flowable 的流程定义 ID，
 * 格式固定为 <code>{modelKey}:{version}:{deploymentId}</code>，业务版本号取中间那段，
 * 与 <code>fe_wf_step_setting_legacy.proc_version</code> 对齐。</p>
 *
 * <p><b>为什么抽成工具类</b>：这个解析在项目里被抄了多份——详情页取配置、启动步骤初始化、
 * 提交后处理解析下一步审批人、抄送人解析，各写一遍。其中至少两处把 <code>proc_id</code>
 * 整串当成 modelId 传给 <code>loadUserConfigJson</code>，而该列实际存的是
 * <code>fe_wf_model.id</code> 的数字雪花 ID，查不到任何行 → 必然抛 STEP_HAS_NO_APPROVER。
 * 多一份拷贝就多一处可能走偏的口径，这里收敛成一处。</p>
 *
 * <p><b>权威性</b>：<code>proc_id</code> 与 <code>act_re_procdef.version_</code> 同步，是第一权威。
 * <code>fe_wf_inst_info.proc_version</code> 是发起那一刻的业务版本号快照；
 * 两者不一致时以 <code>proc_id</code> 为准（调用方负责记录 WARN）。</p>
 */
public final class ProcIdVersionResolver {

    private ProcIdVersionResolver() {
        // 工具类不允许实例化
    }

    /**
     * 从 proc_id 解析业务版本号。
     *
     * @param procId 形如 {@code model_xxx:8:15004} 的流程定义 ID
     * @return 版本号；格式不符或段数不足返回 null（由调用方决定报错还是回退，不在此处猜）
     */
    public static Integer parseFromProcId(String procId) {
        if (procId == null || procId.isBlank()) {
            return null;
        }
        String[] parts = procId.split(":");
        if (parts.length < 2) {
            return null;
        }
        try {
            int version = Integer.parseInt(parts[1].trim());
            return version >= 1 ? version : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 解析本次应使用的版本号：优先取实例表已记录的 proc_version，缺失时回退解析 proc_id。
     *
     * <p>为什么要有回退：<code>proc_version</code> 的生产写入方是 20261016 才补上的
     * （见 WorkflowStartStepApplicationService.updateInstInfoCurrentStep），
     * 此之前发起的实例该列为 NULL。只认列会让历史实例全部取不到配置。</p>
     *
     * @param recordedVersion 实例表 proc_version 列值，可为 null
     * @param procId           实例表 proc_id 列值
     * @return 版本号；两个来源都取不到返回 null
     */
    public static Integer resolve(Integer recordedVersion, String procId) {
        if (recordedVersion != null && recordedVersion >= 1) {
            return recordedVersion;
        }
        return parseFromProcId(procId);
    }
}
