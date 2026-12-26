package org.flowengine.system.service;
import java.util.List; import java.util.Map;
public interface PromptSkillActionPort {
    Map<String,Object> register(Map<String,Object> body);
    /** @deprecated 不再接受调用方自报分数；必须改用 submitEval(code,version,evalRunId) 提交真实评测运行。 */
    @Deprecated Map<String,Object> submitEval(String code,String version,Double score);
    /** 提交真实评测运行 ID，分数与结论只从评测运行回填。 */
    Map<String,Object> submitEval(String code,String version,Long evalRunId);
    Map<String,Object> approve(String code,String version); Map<String,Object> gray(String code,String version,Integer percent);
    Map<String,Object> rollback(String code,String toVersion); Map<String,Object> resolve(String code,String bucketKey);
    /**
     * 运行时内部解析入口（供 PromptResolvePort 适配器调用）：不依赖调用者具备配置管理权限，
     * 显式传入租户；无已发布版本或解析失败返回 null，由调用方回落默认提示词。
     */
    Map<String,Object> resolveForRuntime(String tenantId,String code,String bucketKey);
    List<Map<String,Object>> versions(String code);
}
