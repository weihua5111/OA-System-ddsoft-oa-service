package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.ProcessInstanceDraft;

import java.util.List;

/**
 * 流程实例草稿仓储端口（AD-002 第十二批）。
 * <p>
 * 等价替换 AutomationRouteService / FormDataApplicationService 对
 * ProcessInstanceDraftMapper.selectList(QueryWrapper eq business_key) 的直连。
 * <b>刻意在端口名与实现中保留「跳租户过滤」语义</b>：草稿表由表单模块以原生 JDBC 写入
 * （tenant_id 落列默认值 '0'），与登录租户不一致，读取必须与 FormDataSaveService.saveDraftRow
 * 写入口径对齐，否则自动化条件与表单取值恒为空。普通带租户过滤的草稿查询如需引入，
 * 应另立方法而非改写本方法语义。
 */
public interface ProcessInstanceDraftRepository {

    /**
     * 按业务键（instId）查询实例全部草稿行，忽略租户过滤。
     * <p>
     * 等价转发 MyBatis-Plus {@code selectList(Wrappers.lambdaQuery().eq("business_key", ?))}，
     * 外层套 {@code TenantHelper.ignore}，与迁移前调用点逐字一致；无行返回空列表。
     *
     * @param businessKey 业务键（流程实例 ID）
     * @return 草稿行列表（领域模型 formData 为扁平 {fieldId:value} JSON 字符串）
     */
    List<ProcessInstanceDraft> findByBusinessKeyIgnoreTenant(String businessKey);
}
