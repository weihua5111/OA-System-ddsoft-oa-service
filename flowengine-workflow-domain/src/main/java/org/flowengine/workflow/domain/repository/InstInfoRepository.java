package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.InstInfo;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 流程实例信息仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_inst_info 表的查询操作，
 * 应用层通过此接口访问实例数据，不直接依赖 Mapper/PO。
 *
 * @author 陈伟华
 * @date 2026-09-04
 * @update 2026-09-05 扩展业务字段查询方法
 * @update 20261013-A0-2 新增 searchByKeyword：把原 GlobalSearchApplicationService 里的
 *         LambdaQueryWrapper 条件收进 infrastructure，application 层不再出现 MP 的 Wrapper 类型
 */
public interface InstInfoRepository {

    /**
     * 按 instId 查询单条实例（含快照字段）
     *
     * @param instId 实例 ID
     * @return 实例信息，不存在时返回空
     */
    Optional<InstInfo> findByInstId(String instId);

    /**
     * 按一组 instId 批量查询实例
     * <p>
     * 过滤条件与单查版本 {@link #findByInstId(String)} 一致：{@code del_flag = 0 OR del_flag IS NULL}。
     * <p>
     * <b>调用方契约</b>：{@code IN} 列表长度随业务数据增长，一次性下发会撑爆数据库的绑定变量上限，
     * 因此<b>调用方必须自行分批</b>后再调用本方法（见 application 层 BatchQueryUtil）。
     * 本方法只负责"按给定的一批 id 查询"，不分批、不吞异常。
     *
     * @param instIds 实例 ID 列表，允许为 null 或空（此时返回空列表，不下发 SQL）
     * @return 命中的实例列表，未命中时返回空列表
     */
    List<InstInfo> findByInstIds(List<String> instIds);

    /**
     * 按 taskid 查询流程实例
     *
     * @param taskid 任务 ID
     * @return 实例信息，不存在时返回空
     */
    Optional<InstInfo> findByTaskid(String taskid);

    /**
     * 按 procKey 查询流程实例列表
     *
     * @param procKey 流程键
     * @return 实例列表
     */
    List<InstInfo> findByProcKey(String procKey);

    /**
     * 按 businessKey 查询流程实例
     *
     * @param businessKey 业务键
     * @return 实例信息，不存在时返回空
     */
    Optional<InstInfo> findByBusinessKey(String businessKey);

    /**
     * 按 formId 查询流程实例列表
     *
     * @param formId 表单 ID
     * @return 实例列表
     */
    List<InstInfo> findByFormId(String formId);

    /**
     * 统计未删除的流程实例总数
     *
     * @return 实例数量
     */
    long countNotDeleted();

    /**
     * 按发起人分组统计"我的申请"分类角标数量
     * <p>
     * 关联 fe_wf_process_definition 按 category_id 聚合，
     * 只统计运行中（status NOT IN (3,9,99)）且未删除的实例。
     *
     * @param userId 当前用户 ID
     * @return 每行 {categoryId: String, cnt: Long}
     */
    List<Map<String, Object>> countActiveByStarterGroupedByCategory(String userId);

    /**
     * 按关键词模糊搜索流程实例（全局搜索用）
     * <p>
     * 20261013-A0-2：等价替换原 application 层的 Wrapper 条件——
     * {@code del_flag = 0 AND delete_status = 0 AND (name LIKE ? OR sn LIKE ? OR proc_key LIKE ?)}，
     * 按 {@code create_time DESC} 排序，取前 limit 条。
     * 具体 SQL 口径由 infrastructure 侧实现，端口只描述"要什么"。
     *
     * @param keyword 搜索关键词（已 trim，不做模糊符包装）
     * @param limit   返回条数上限
     * @return 命中的流程实例列表
     */
    List<InstInfo> searchByKeyword(String keyword, int limit);
}
