package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.ProcessOperateLog;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 流程操作日志仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_operate_log 表的读写操作，应用层通过此接口访问操作日志数据，
 * 不直接依赖 Mapper/PO。查询条件（LambdaQueryWrapper 里的 eq/like/ge/le/orderBy）全部
 * 下沉到 infrastructure 侧的适配器，端口只描述"要什么"。
 *
 */
public interface ProcessOperateLogRepository {

    /**
     * 写入一条操作日志。
     * <p>
     * 等价替换原 {@code ProcessOperateLogMapper.insert} —— MyBatis-Plus BaseMapper 语义原样转发
     * （id 由 ASSIGN_ID 生成、仅插入非 null 字段），不追加任何默认值加工。
     *
     * @param log 待写入的操作日志（id 允许为 null，由存储端生成）
     * @return 受影响行数
     */
    int insert(ProcessOperateLog log);

    /**
     * 监控操作日志分页查询（按创建时间过滤、创建时间倒序）。
     * <p>
     * 等价替换原 ProcessOperateLogService.getFlowLogList 的 Wrapper + selectPage：
     * processInstanceId / stepInstanceId 精确匹配，operator / comment 模糊匹配，
     * startDate / endDate 按创建时间区间过滤（内部拼 {@code " 00:00:00"} / {@code " 23:59:59"}）。
     *
     * @param instId    流程实例ID（可空）
     * @param stepId    步骤实例ID（可空）
     * @param operator  操作人账号（模糊，可空）
     * @param comment   操作内容（模糊，可空）
     * @param startDate 开始日期 yyyy-MM-dd（可空）
     * @param endDate   结束日期 yyyy-MM-dd（可空）
     * @param pageNo    页码
     * @param pageSize  每页数量
     * @return 命中的操作日志列表，未命中时返回空列表
     */
    List<ProcessOperateLog> findFlowLogPage(String instId, String stepId, String operator, String comment,
                                            String startDate, String endDate, int pageNo, int pageSize);

    /**
     * 统计监控操作日志总数（条件口径与 {@link #findFlowLogPage} 一致，不含分页与排序）。
     *
     * @param instId    流程实例ID（可空）
     * @param stepId    步骤实例ID（可空）
     * @param operator  操作人账号（模糊，可空）
     * @param comment   操作内容（模糊，可空）
     * @param startDate 开始日期 yyyy-MM-dd（可空）
     * @param endDate   结束日期 yyyy-MM-dd（可空）
     * @return 命中数量
     */
    long countFlowLog(String instId, String stepId, String operator, String comment,
                      String startDate, String endDate);

    /**
     * 按流程实例ID + 步骤实例ID 查询操作日志（按操作时间倒序）。
     * <p>
     * 等价替换原 ProcessOperateLogService.getOperateLogListMap 的 Wrapper + selectList。
     *
     * @param instId 流程实例ID
     * @param stepId 步骤实例ID（可空）
     * @return 命中的操作日志列表，未命中时返回空列表
     */
    List<ProcessOperateLog> findByInstIdAndStepIdOrderByOperateTimeDesc(String instId, String stepId);

    /**
     * 流程日志分页查询（按操作时间过滤、操作时间倒序）。
     * <p>
     * 等价替换原 ProcessOperateLogService.getFlowLogListPage 的 Wrapper + selectPage：
     * operator / comment 模糊匹配，start / end 按操作时间区间过滤（null 表示不过滤）。
     *
     * @param operator 操作人账号（模糊，可空）
     * @param comment  操作内容（模糊，可空）
     * @param start    操作时间下界（可空）
     * @param end      操作时间上界（可空）
     * @param pageNo   页码
     * @param pageSize 每页数量
     * @return 命中的操作日志列表，未命中时返回空列表
     */
    List<ProcessOperateLog> findFlowLogPageByOperateTime(String operator, String comment,
                                                         LocalDateTime start, LocalDateTime end,
                                                         int pageNo, int pageSize);

    /**
     * 统计流程日志总数（条件口径与 {@link #findFlowLogPageByOperateTime} 一致，不含分页与排序）。
     *
     * @param operator 操作人账号（模糊，可空）
     * @param comment  操作内容（模糊，可空）
     * @param start    操作时间下界（可空）
     * @param end      操作时间上界（可空）
     * @return 命中数量
     */
    long countFlowLogByOperateTime(String operator, String comment, LocalDateTime start, LocalDateTime end);

    /**
     * 按流程实例ID 查询操作日志（按创建时间倒序）。
     * <p>
     * 等价替换原 ProcessOperateLogService.getOperateLogList 的 Wrapper + selectList。
     *
     * @param instId 流程实例ID
     * @return 命中的操作日志列表，未命中时返回空列表
     */
    List<ProcessOperateLog> findByInstIdOrderByCreateTimeDesc(String instId);

    /**
     * 分页查询操作日志（按操作时间过滤、操作时间倒序）。
     * <p>
     * 等价替换原 ProcessOperateLogService.queryPage 的 Wrapper + selectPage：
     * instId / stepId / taskId / action 精确匹配，operator 模糊匹配，startTime / endTime 区间过滤。
     *
     * @param instId    流程实例ID（可空）
     * @param stepId    步骤实例ID（可空）
     * @param taskId    任务ID（可空）
     * @param operator  操作人账号（模糊，可空）
     * @param action    操作类型（可空）
     * @param startTime 操作时间下界（可空）
     * @param endTime   操作时间上界（可空）
     * @param pageNum   页码
     * @param pageSize  每页数量
     * @return 命中的操作日志列表，未命中时返回空列表
     */
    List<ProcessOperateLog> queryPage(String instId, String stepId, String taskId, String operator, String action,
                                      LocalDateTime startTime, LocalDateTime endTime, int pageNum, int pageSize);

    /**
     * 统计操作日志总数（条件口径与 {@link #queryPage} 一致，不含分页与排序）。
     *
     * @param instId    流程实例ID（可空）
     * @param stepId    步骤实例ID（可空）
     * @param taskId    任务ID（可空）
     * @param operator  操作人账号（模糊，可空）
     * @param action    操作类型（可空）
     * @param startTime 操作时间下界（可空）
     * @param endTime   操作时间上界（可空）
     * @return 命中数量
     */
    long countQueryPage(String instId, String stepId, String taskId, String operator, String action,
                        LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 按流程实例ID + 步骤实例ID + 操作人 查询操作日志（无排序）。
     * <p>
     * 2 第 6 批：等价替换原 ProcessMonitorApplicationService.getInstStepDealInfo 里的
     * {@code LambdaQueryWrapper + selectList} 直连——三个条件均为「非空白才追加」的可选等值条件，
     * 不追加排序、不追加 del_flag 过滤（迁移前 {@code delFlag} 是非持久化字段，未参与查询）。
     * 与 {@link #findByInstIdAndStepIdOrderByOperateTimeDesc(String, String)}（按 operate_time 倒序、
     * 无 operator 条件）不是同一口径，故分立方法。
     *
     * @param instId   流程实例ID（可空）
     * @param stepId   步骤实例ID（可空）
     * @param operator 操作人账号（可空）
     * @return 命中的操作日志列表，未命中时返回空列表
     */
    List<ProcessOperateLog> findByInstIdAndStepIdAndOperator(String instId, String stepId, String operator);

    /**
     * 按流程实例ID + 步骤实例ID + 操作人 统计操作日志数量（条件口径与
     * {@link #findByInstIdAndStepIdAndOperator(String, String, String)} 一致，不含分页与排序）。
     * <p>
     * 2 第 6 批：等价替换原 ProcessMonitorApplicationService.countInstStepDealNum 里的
     * {@code LambdaQueryWrapper + selectCount} 直连。
     *
     * @param instId   流程实例ID（可空）
     * @param stepId   步骤实例ID（可空）
     * @param operator 操作人账号（可空）
     * @return 命中数量
     */
    long countByInstIdAndStepIdAndOperator(String instId, String stepId, String operator);

    /**
     * 按流程实例ID 查询操作日志条数。
     * <p>
     * 2 第 6 批：等价替换原 SubmitSnapshotService.captureSnapshot 里
     * {@code processOperateLogMapper.selectByProcessInstanceId(...).size()} 的取数动作——
     * 自定义 SQL 原样转发（含 {@code ORDER BY create_time DESC}）后取 size，
     * 保证条数口径与迁移前完全一致。
     *
     * @param processInstanceId 流程实例ID
     * @return 命中的操作日志条数
     */
    long countByProcessInstanceId(String processInstanceId);

    /**
     * 按「流程定义 + 操作时间区间」统计各步骤的办理次数。
     *
     * <p>：为 {@code ProcessMonitorController#countInstStepDealNum}
     * 补齐查询能力。原有的 {@link #countByInstIdAndStepIdAndOperator} 是「按实例+步骤+人」，
     * {@link #countByProcessInstanceId} 是「按实例」，两者都表达不了监控看板要的
     * 「某流程在日期区间内每个节点各办了多少件」。
     *
     * <p>实现上是一条 JOIN + GROUP BY，而不是按实例逐个查 —— 后者是典型 N+1。
     *
     * @param procKey  流程定义 key
     * @param timeFrom 区间起（含），可空表示不限下界
     * @param timeTo   区间止（含），可空表示不限上界
     * @return 每行 {@code {stepId, stepInstanceId, count}}，按 count 降序
     */
    List<Map<String, Object>> countGroupByStepIdForProcKey(String procKey, String timeFrom, String timeTo);

    /**
     * 安全插入操作日志（null 容忍版本，显式列集）。
     *
     * <p>AD-002 第二批（TaskExecutionService 注入端口化）新增：驳回链路的
     * 操作日志旁路写入，口径逐字沿用 {@code ProcessOperateLogMapper#insertSafe}：
     * 显式列集（id / process_instance_id / step_instance_id / task_id / operator /
     * action / comment / before_status / after_status / ip_address / user_agent /
     * extra_data / create_by），operator 空串兜底 'unknown'、action 空串兜底 'UNKNOWN'。
     * <b>与 {@link #insert} 不是同一口径</b>：insert 走 BaseMapper.insert（null 列省略、
     * 全字段映射），insertSafe 的列集不含 log_id / operate_type / approval_result /
     * operate_time / del_flag（这些字段即便赋值也不落库），两者不可互换。
     *
     * @param log 操作日志
     * @return 影响行数
     */
    int insertSafe(ProcessOperateLog log);
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /**
     * 按流程 key 删除操作日志（自定义 SQL 原样转发，供模型彻底删除级联）。
     * <p>第八批：等价替换 ModelApplicationService.authenticDeleteModel 的
     * {@code processOperateLogMapper.deleteByProcKey} 直连。
     */
    int deleteByProcKey(String procKey);
}
