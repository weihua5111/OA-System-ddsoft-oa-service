package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 流程实例Mapper - 对应 oa_instinfo 表
 */
@Mapper
public interface InstInfoMapper extends BaseMapper<InstInfoPO> {

    // ==================== 显式列清单（ 收敛为单一事实来源）====================

    /**
     * 小列集合：{@code fe_wf_inst_info} 除 7 个大文本列以外的<b>全部</b>被 PO 映射的列。
     *
     * <p><b>为什么要有这个常量</b>：本表所有查询原来各自手抄一份列清单，7 处清单彼此分叉，
     * 与 {@code InstInfoPO} 的 42 个映射字段长期不一致。漏抄的列 MyBatis 填不进 PO，
     * 而 {@code InstInfoRepositoryAdapter#toDomain} / {@code WorkflowPOConverter} 是
     * 逐字段映射，于是领域对象/VO 里对应字段<b>恒为 null</b>——不报错、不告警，
     * 只在页面上表现为「数据莫名缺失」。这类 bug 已实际发生三起：
     * <ol>
     *   <li>漏 {@code modelid}/{@code proc_version} ⇒ 详情页拿 modelKey 去查
     *       {@code fe_wf_step_setting_legacy.model_id}（存的是数字模型 ID）恒 0 行；</li>
     *   <li>漏 {@code form_id}/{@code frm_ver} ⇒ {@code ProcessInstanceRepositoryAdapter#convertToDomain}
     *       读出的表单信息恒 null；</li>
     *   <li>漏 {@code snapshot_step_settings} ⇒ {@code TaskNextStepService} 声称的
     *       「唯一数据源＝实例启动快照」分支永远拿不到内容而静默降级。</li>
     * </ol>
     * 清单集中一处后，加列只需要改这一行，不会再出现「某个 query 单独漏一列」。</p>
     *
     * <p><b>20261029 相对原 28 列新增（全部为 varchar/int8，成本可忽略）</b>：
     * {@code modelid}、{@code proc_version}（原 selectByInstId 已补，这里推广到所有查询）、
     * {@code urgency_name}、{@code form_id}、{@code frm_ver}、
     * {@code proc_definition_db_id}、{@code snapshot_hash}。
     * 后两列虽只有审计/详情场景直接读，但都是定长小字段，
     * 一并带上可让「任意查询转出的领域对象字段齐平」，避免再次出现分叉。</p>
     *
     * <p><b>不含的大列</b>（见 {@link #COLS_DETAIL}）：{@code bpmn_xml_snapshot} 与
     * 6 个 {@code snapshot_*}（step_settings / form_config / button_config /
     * participant_rules / timing_rules / guide_config）。列表/分页/批量路径不取，
     * 一页 500 行时省掉的是 500 份整图 XML 与整份步骤配置 JSON。</p>
     */
    String COLS_BASE =
            "id, inst_id, name, sn, start_time, starter, urgency, num, work_name_expression, " +
            "step_form_info, process_name, status, hold_up_status, time_out_status, delete_status, " +
            "excel_total_address, excel_month_address, proc_id, proc_key, current_step_id, " +
            "current_step_name, taskid, business_key, business_type, tenant_id, create_time, " +
            "update_time, del_flag, " +
            "modelid, proc_version, urgency_name, form_id, frm_ver, proc_definition_db_id, snapshot_hash";

    /**
     * 明细列集合 = {@link #COLS_BASE} + 7 个大文本列，等于 {@code InstInfoPO} 的全部映射字段。
     *
     * <p>只给「单条取实例」的执行/详情链路用（{@link #selectByInstId(String)}）：
     * 这些链路真的读大列——{@code TaskNextStepService} 读 {@code snapshot_step_settings}
     * 决定下一步、{@code ProcessInstanceSnapshotService} 读 {@code snapshot_*}
     * 做「启动快照只写一次」保护、{@code ProcessInstanceConfigService} 读
     * {@code bpmn_xml_snapshot} 渲染流程图。</p>
     *
     * <p>因为字段齐平，用本清单与 {@code SELECT *} 的取数结果等价
     * （{@code SELECT *} 多的 {@code bpmn_xml_snapshot_hash} 在 PO 上无映射字段，MyBatis 忽略），
     * 所以 {@link #selectAll} 与 {@link #selectByModelKeyAndVersion} 保留 {@code SELECT *} 不动，
     * 避免零收益的改动。</p>
     */
    String COLS_DETAIL = COLS_BASE +
            ", bpmn_xml_snapshot, snapshot_step_settings, snapshot_form_config, " +
            "snapshot_button_config, snapshot_participant_rules, snapshot_timing_rules, snapshot_guide_config";

    /**
     * 按实例 ID 单条查询（流程详情页 / 各业务链路取实例的主入口）。
     *
     * <p><b>：列清单补上 {@code modelid} 与 {@code proc_version}。</b></p>
     *
     * <p>为什么必须补：这两列此前被显式列清单整个漏掉，MyBatis 填不进 PO，
     * {@code InstInfoRepositoryAdapter#toDomain} 又逐字映射 {@code po.getModelid()} /
     * {@code po.getProcVersion()}，于是领域对象里这两个字段<b>恒为 null</b>。后果是链式的：</p>
     * <ol>
     *   <li>{@code ProcessInstanceConfigService#resolveModelId} 的口径是
     *       「优先 {@code instInfo.modelid}，取不到才从 {@code proc_id} 拆前缀」；
     *       modelid 恒 null ⇒ 永远走兜底，返回的是 {@code proc_id} 冒号前的 <b>modelKey</b>
     *       （形如 {@code model_1ae5c15f6d494001}）。</li>
     *   <li>而 {@code fe_wf_step_setting_legacy.model_id} 存的是<b>业务模型数字 ID</b>
     *       （形如 {@code 2082744405316296706}），两者语义不同、值也不同，
     *       拿 modelKey 去查必然 0 行 ⇒ 详情页抛「该版本没有任何步骤配置行」，
     *       而配置其实好好躺在库里 —— 页面表现为「配了也打不开」。</li>
     *   <li>{@code proc_version} 同源漏失：{@code enrichProfileLayoutConfig} 里
     *       「proc_id 解析版本 vs 实例 proc_version 交叉校验」那段因 recordedVersion 恒 null
     *       而从未生效，脏数据无声存在。</li>
     * </ol>
     *
     * <p><b>：列清单由手写改为引用 {@link #COLS_DETAIL}</b>，
     * 单条与批量共用同一定义，杜绝再次分叉。本方法是「取回一个实例去执行/渲染详情」的入口，
     * 下游确实读大列（{@code snapshot_step_settings} 定下一步、{@code snapshot_*} 做
     * 启动快照写一次保护、{@code bpmn_xml_snapshot} 渲染流程图），所以这里用含大列的
     * DETAIL 清单；即便如此也不写 {@code SELECT *}——列清单是显式契约，
     * 日后给表加大字段时不会自动把成本摊到这条主链路上。</p>
     */
    @Select("SELECT " + COLS_DETAIL + " FROM fe_wf_inst_info " +
            "WHERE inst_id = #{instId} AND (del_flag = 0 OR del_flag IS NULL)")
    InstInfoPO selectByInstId(@Param("instId") String instId);

    /**
     * 按实例 ID 批量查询。列表接口原本逐个 selectByInstId 会产生 N+1，这里一次取回。
     * IN 项全部走 #{id} 预编译；调用方需自行把入参分批，避免 IN 列表过长撑爆 SQL。
     *
     * <p>消费方（全部已逐个核对，只读小列）：待办列表补全 {@code TaskQueryService}、
     * 任务兼容列表 {@code TaskFrontendCompatQueryService#batchInstInfo}、
     * 收藏列表 {@code WorkflowFavoriteApplicationService} / {@code InstFavoriteApplicationService}
     * （转 {@code InstInfoVO}，该 VO 本身没有 bpmn/快照字段）、
     * 孤儿实例巡检 {@code OrphanInstanceCleanupJob}。</p>
     *
     * <p><b>：与 {@link #selectByInstId(String)} 有意不同一清单，
     * 这里用 {@link #COLS_BASE}（不含大列）。</b>原因分两面：
     * <ul>
     *   <li><b>必须补</b>：小列里的 {@code modelid}/{@code proc_version}/{@code form_id}/
     *       {@code frm_ver} 此前同样缺失，列表页「按实例跳转详情」依赖的 modelid、
     *       列表行要展示的表单版本（{@code vo.setFrmVer(inst.getFrmVer())}）恒为 null；</li>
     *   <li><b>必须减</b>：本方法原先带着 {@code bpmn_xml_snapshot}，一页 500 个实例
     *       就是把 500 份整图 BPMN XML 搬进堆内存再逐行转对象，而上面四个消费方
     *       没有一个读它。批量路径按页放大，是这张表最该收口大列的地方。</li>
     * </ul>
     * 因此「列集合一致」这条约束只对小列成立；大列的取舍按取数粒度决定，
     * 两者都由常量集中定义，不再各抄一份。</p>
     */
    @Select("<script>" +
            "SELECT " + COLS_BASE + " " +
            "FROM fe_wf_inst_info WHERE inst_id IN " +
            "<foreach collection='instIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> " +
            "AND (del_flag = 0 OR del_flag IS NULL) " +
            // 20261130-chenweihua：软删除实例不得进入审批/我的流程/工作台的列表补全
            "AND (delete_status = 0 OR delete_status IS NULL)" +
            "</script>")
    List<InstInfoPO> selectByInstIds(@Param("instIds") List<String> instIds);

    // 改用 COLS_BASE（原手写清单漏 modelid/proc_version/form_id/frm_ver 等，
    // 转出对象恒缺这些字段）；按 proc_key 取单条属查找类，不取大列
    @Select("SELECT " + COLS_BASE + " FROM fe_wf_inst_info " +
            "WHERE proc_key = #{procKey} AND (del_flag = 0 OR del_flag IS NULL)")
    InstInfoPO selectByProcKey(@Param("procKey") String procKey);

    List<InstInfoPO> selectByStarterAndStatus(@Param("starter") String starter,
                                            @Param("status") Integer status,
                                            @Param("offset") int offset,
                                            @Param("limit") int limit);

    List<InstInfoPO> selectByStarter(@Param("starter") String starter,
                                     @Param("offset") int offset,
                                     @Param("limit") int limit);

    int updateByInstId(InstInfoPO instInfo);

    /**
     * 统计发起人发起的全部有效流程实例数量（未删除）。
     * 与 {@link #countByStarterAndStatus} 区分：本方法不限定 status，
     * 用于"我的申请"tab 总数 / 高级统计的 total 分母。
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_info " +
            "WHERE starter = #{starter} AND (del_flag = 0 OR del_flag IS NULL) " +
            "AND (delete_status = 0 OR delete_status IS NULL)")
    long countByStarter(@Param("starter") String starter);

    /**
     * 根据发起人+关键字+流水号查询（SQL级别过滤）
     *
     * <p>：改用 {@link #COLS_BASE}。分页列表只读标题/流水号/发起人/状态等小列，
     * 原手写清单还漏了 {@code modelid} 与 {@code form_id}/{@code frm_ver}，这里一并归口。</p>
     */
    @Select("<script>" +
            "SELECT " + COLS_BASE + " FROM fe_wf_inst_info " +
            "WHERE starter = #{starter} AND (del_flag = 0 OR del_flag IS NULL) " +
            "AND (delete_status = 0 OR delete_status IS NULL) " +
            "<if test='keyword != null and keyword != \"\"'>" +
            " AND (process_name LIKE CONCAT('%', #{keyword}, '%') OR name LIKE CONCAT('%', #{keyword}, '%'))" +
            "</if>" +
            "<if test='sn != null and sn != \"\"'>" +
            " AND sn LIKE CONCAT('%', #{sn}, '%')" +
            "</if>" +
            " ORDER BY create_time DESC LIMIT #{limit} OFFSET #{offset}" +
            "</script>")
    List<InstInfoPO> selectByStarterWithFilter(@Param("starter") String starter,
                                               @Param("keyword") String keyword,
                                               @Param("sn") String sn,
                                               @Param("offset") int offset,
                                               @Param("limit") int limit);

    /**
     * 统计发起人的流程数量（SQL级别过滤）
     */
    @Select("<script>" +
            "SELECT COUNT(*) FROM fe_wf_inst_info " +
            "WHERE starter = #{starter} AND (del_flag = 0 OR del_flag IS NULL) " +
            "AND (delete_status = 0 OR delete_status IS NULL) " +
            "<if test='keyword != null and keyword != \"\"'>" +
            " AND (process_name LIKE CONCAT('%', #{keyword}, '%') OR name LIKE CONCAT('%', #{keyword}, '%'))" +
            "</if>" +
            "<if test='sn != null and sn != \"\"'>" +
            " AND sn LIKE CONCAT('%', #{sn}, '%')" +
            "</if>" +
            "</script>")
    long countByStarterWithFilter(@Param("starter") String starter,
                                  @Param("keyword") String keyword,
                                  @Param("sn") String sn);

    @Select("SELECT COUNT(*) FROM fe_wf_inst_info WHERE starter = #{starter} AND del_flag = 0 AND status = #{status}")
    long countByStarterAndStatus(@Param("starter") String starter, @Param("status") Integer status);

    @Select("SELECT COUNT(*) FROM fe_wf_inst_info WHERE starter = #{starter} AND delete_status = 1 "
            + "AND (del_flag = 0 OR del_flag IS NULL)")
    long countDeletedByStarter(@Param("starter") String starter);

    // ==================== 待补充功能 ====================

    /**
     * 根据流程ID分页查询实例
     *
     * <p>：改用 {@link #COLS_BASE}（分页列表不取大列，同 {@code selectByStatus}）。</p>
     */
    @Select("SELECT " + COLS_BASE + " FROM fe_wf_inst_info " +
            // 20261130-chenweihua：外部系统按流程定义查实例列表时同样不能返回软删除实例
            "WHERE proc_id = #{procId} AND (delete_status = 0 OR delete_status IS NULL) " +
            "AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC LIMIT #{limit} OFFSET #{offset}")
    List<InstInfoPO> selectByProcIdWithPage(@Param("procId") String procId, @Param("offset") int offset, @Param("limit") int limit);

    /**
     * 更新流程实例状态
     *
     * <p>：返回值由 {@code void} 改为 {@code int}，并补 {@code del_flag} 前置条件。
     * 为什么：
     * <ol>
     *   <li>原签名返回 void，调用方无法区分「实例不存在」「已被逻辑删除」与「更新成功」，
     *       例如 {@code SubmitPostProcessService.markInstStatusIfEnded} 只能先在 Java 侧
     *       SELECT 再 UPDATE（TOCTOU），两个线程可以同时通过检查。</li>
     *   <li>UPDATE 不带 del_flag 条件会把逻辑删除的实例重新写回有效状态，
     *       而查询全部带 {@code del_flag = 0} 过滤 → 该行成为查不到、删不掉的幽灵数据。</li>
     * </ol>
     *
     * @return 影响行数，0 表示实例不存在或已被逻辑删除
     */
    @Update("UPDATE fe_wf_inst_info SET status = #{status}, update_time = CURRENT_TIMESTAMP " +
            "WHERE inst_id = #{instId} AND (del_flag = 0 OR del_flag IS NULL)")
    int updateStatus(@Param("instId") String instId, @Param("status") Integer status);

    /**
     * 只更新挂起状态字段。
     *
     * <p>为什么不用 {@code updateById(整行快照)}：先行 SELECT 拿到整行再整行写回，期间若其他事务
     * 改了 {@code status} / {@code current_step_id}（例如流程办结），写回时会用旧值覆盖，
     * 已办结的实例被复活成"执行中"。定点更新把写集收敛到单个字段，是这类场景的最小化写法。
     *
     * @return 影响行数，0 表示实例不存在或已被逻辑删除
     */
    @Update("UPDATE fe_wf_inst_info SET hold_up_status = #{holdUpStatus}, " +
            "update_time = CURRENT_TIMESTAMP " +
            "WHERE inst_id = #{instId} AND (del_flag = 0 OR del_flag IS NULL)")
    int updateHoldUpStatus(@Param("instId") String instId, @Param("holdUpStatus") Integer holdUpStatus);

    /**
     * 根据业务键查询流程实例
     *
     * <p>：改用 {@link #COLS_BASE}。本方法是
     * {@code ProcessInstanceRepositoryAdapter#findByBusinessKey} 的取数入口，
     * 而 {@code convertToDomain} 会读 {@code po.getFormId()} / {@code po.getFrmVer()}——
     * 原清单两列都没取，转出的领域对象表单信息恒 null，这里归口后一次补齐。</p>
     */
    @Select("SELECT " + COLS_BASE + " FROM fe_wf_inst_info " +
            "WHERE business_key = #{businessKey} AND del_flag = 0")
    InstInfoPO selectByBusinessKey(@Param("businessKey") String businessKey);

    /**
     * 根据任务ID查询流程实例
     * 开发时间：2026-09-05
     *
     * <p>：改用 {@link #COLS_BASE}，同 {@link #selectByBusinessKey(String)}：
     * 本方法是 {@code ProcessInstanceRepositoryAdapter#findByTaskId} 的取数入口，
     * 补齐原先缺失的 {@code form_id}/{@code frm_ver}/{@code modelid} 等小列。</p>
     */
    @Select("SELECT " + COLS_BASE + " FROM fe_wf_inst_info " +
            "WHERE taskid = #{taskId} AND (del_flag = 0 OR del_flag IS NULL)")
    InstInfoPO selectByTaskId(@Param("taskId") String taskId);

    @Select("SELECT COUNT(*) FROM fe_wf_inst_info WHERE proc_id = #{procId} AND (del_flag = 0 OR del_flag IS NULL)")
    long countByProcId(@Param("procId") String procId);

    /**
     * 按流程定义统计实例数量（分组）。
     *
     * 意图：统计每个流程的发起数时若在循环中调用 {@link #countByProcId}，
     * 流程数为 N 就要扫 N 次表；这里一次分组聚合取回全部。过滤条件与单查版本一致以保等价。
     * 注意：此处必须用 proc_id，表中另有 proc_key 列，两者取值并不相同。
     *
     * 别名加双引号是因为 PostgreSQL 会把未加引号的别名折叠为小写，
     * 不加引号 MyBatis 返回 Map 的 key 会是 procid，Java 侧按 procId 取值会落空。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    @Select("SELECT proc_id AS \"procId\", COUNT(*) AS \"count\" FROM fe_wf_inst_info "
            + "WHERE (del_flag = 0 OR del_flag IS NULL) GROUP BY proc_id")
    List<Map<String, Object>> countGroupByProcId();

    @Select("SELECT COUNT(*) FROM fe_wf_inst_info WHERE (del_flag = 0 OR del_flag IS NULL)")
    long countAllInst();

    /**
     * 统计所有流程实例数量
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_info WHERE del_flag = 0 OR del_flag IS NULL")
    long countAll();

    /**
     * 根据状态统计流程实例数量
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_info WHERE status = #{status} AND (del_flag = 0 OR del_flag IS NULL)")
    long countByStatus(@Param("status") Integer status);

    /**
     * 根据挂起状态统计流程实例数量
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_info WHERE hold_up_status = #{holdUpStatus} AND (del_flag = 0 OR del_flag IS NULL)")
    long countByHoldUpStatus(@Param("holdUpStatus") Integer holdUpStatus);

    /**
     * 物理删除流程实例（不可恢复）
     */
    @Delete("DELETE FROM fe_wf_inst_info WHERE inst_id = #{instId}")
    int physicalDeleteByInstId(@Param("instId") String instId);

    /**
     * 批量物理删除（按日期范围）
     */
    @Delete("<script>" +
            "DELETE FROM fe_wf_inst_info WHERE inst_id IN " +
            "(SELECT inst_id FROM fe_wf_inst_info WHERE delete_status = 1 AND create_time &lt; #{beforeDate})" +
            "</script>")
    int physicalDeleteByDateRange(@Param("beforeDate") java.time.LocalDateTime beforeDate);

    /**
     * 更新紧急程度
     */
    int updateUrgency(@Param("instId") String instId, @Param("urgency") String urgency);

    /**
     * 更新工作名称
     */
    int updateWorkName(@Param("instId") String instId, @Param("workName") String workName);

    /**
     * 根据procId和时间范围查询实例ID列表
     */
    @Select("SELECT inst_id FROM fe_wf_inst_info WHERE proc_id = #{procId} " +
            "AND create_time >= #{startDate} AND create_time <= #{endDate} " +
            "AND del_flag = 0 ORDER BY create_time DESC")
    List<String> selectInstIdsByProcIdAndDateRange(@Param("procId") String procId,
                                                   @Param("startDate") java.time.LocalDateTime startDate,
                                                   @Param("endDate") java.time.LocalDateTime endDate);

    /**
     * 根据时间范围查询实例ID列表
     */
    @Select("SELECT inst_id FROM fe_wf_inst_info " +
            "WHERE create_time >= #{startDate} AND create_time <= #{endDate} " +
            "AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC")
    List<String> selectInstIdsByDateRange(@Param("startDate") LocalDateTime startDate,
                                          @Param("endDate") LocalDateTime endDate);

    /**
     * 按流程统计实例数量（分组）
     */
    @Select("SELECT proc_key as procKey, COUNT(*) as count FROM fe_wf_inst_info " +
            "WHERE (del_flag = 0 OR del_flag IS NULL) GROUP BY proc_key ORDER BY count DESC")
    List<Map<String, Object>> countGroupByProcKey();

    /**
     * 按状态统计实例数量（分组）
     */
    @Select("SELECT status, COUNT(*) as count FROM fe_wf_inst_info " +
            "WHERE (del_flag = 0 OR del_flag IS NULL) GROUP BY status ORDER BY status")
    List<Map<String, Object>> countGroupByStatus();

    /**
     * 按部门统计实例数量（分组）
     */
    @Select("SELECT starter as userId, COUNT(*) as count FROM fe_wf_inst_info " +
            "WHERE (del_flag = 0 OR del_flag IS NULL) GROUP BY starter ORDER BY count DESC")
    List<Map<String, Object>> countGroupByStarter();

    /**
     * 按小时统计实例数量（分组）
     */
    @Select("SELECT TO_CHAR(create_time, 'HH24:00') as hour, COUNT(*) as count FROM fe_wf_inst_info " +
            "WHERE create_time >= CURRENT_DATE AND create_time < CURRENT_DATE + INTERVAL '1 day' AND (del_flag = 0 OR del_flag IS NULL) " +
            "GROUP BY TO_CHAR(create_time, 'HH24:00') ORDER BY hour")
    List<Map<String, Object>> countGroupByHour();

    /**
     * 查询所有流程实例（分页）
     */
    @Select("SELECT * FROM fe_wf_inst_info WHERE (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC LIMIT #{limit} OFFSET #{offset}")
    List<InstInfoPO> selectAll(@Param("offset") int offset, @Param("limit") int limit);

    /**
     * 按导出数据范围分页查询实例（ P1-05）。
     *
     * <p>：把「流程 + 发起人范围 + 发起时间区间 + 分页」一次性下推 SQL。
     * 为什么不能留在应用层过滤：发起人白名单是导出接口的数据权限边界，
     * 边界必须在数据库侧生效；日期区间同理，留在内存过滤意味着先加载上万条再丢弃。
     *
     * <p>：日期条件落在 {@code create_time} 上，与被替换掉的
     * {@code DocumentProcessingService.filterByDateRange} 保持同一列，避免下推 SQL
     * 时顺手改变导出结果的筛选口径（该口径与 DTO 字段名 startDate/endDate 的字面含义
     * 并不一致，属于既有行为，本次只做下推不改语义，差异已在审计报告中记录）。
     *
     * <p>约定：{@code starterIds} 为 null 或空集合时<b>不</b>拼 starter 条件（即不限发起人），
     * 与仓储端口契约保持一致；调用方要表达"什么都导不到"必须显式传非空的不可命中集合。
     *
     * <p>用 {@code <script>} 动态拼装：MyBatis 的 {@code <foreach>} 在注解式 {@code @Select} 下
     * 必须显式声明 script 包裹，否则 {@code <} 会被当成 XML 起始标签解析失败。
     *
     * <p><b> 自审修正：这里只取导出真正用到的 8 列，不用 {@code SELECT *}。</b>
     * fe_wf_inst_info 上有 9 个 text 列，其中 {@code bpmn_xml_snapshot} 存的是<b>整份 BPMN XML</b>，
     * 另有 7 个 snapshot_* 步骤/表单/按钮/参与人/定时/引导 JSON。导出单页 LIMIT 10000，
     * 用 {@code SELECT *} 会把上万份 BPMN XML 与 JSON 快照搬进堆内存再逐行转领域对象，
     * 而 Excel 最终只写 instId / name / sn / starter / createTime / status /
     * currentStepName / urgency 八列。被替换掉的 findByProcIdWithPage 也是显式列清单。
     */
    @Select("<script>" +
            "SELECT inst_id, name, sn, starter, create_time, status, current_step_name, urgency " +
            "FROM fe_wf_inst_info WHERE (del_flag = 0 OR del_flag IS NULL) " +
            "<if test='procId != null and procId != \"\"'> AND proc_id = #{procId} </if>" +
            "<if test='starterIds != null and starterIds.size() > 0'>" +
            " AND starter IN " +
            "<foreach collection='starterIds' item='sid' open='(' separator=',' close=')'>#{sid}</foreach>" +
            "</if>" +
            "<if test='startTime != null'> AND create_time &gt;= #{startTime} </if>" +
            "<if test='endTime != null'> AND create_time &lt;= #{endTime} </if>" +
            " ORDER BY create_time DESC LIMIT #{limit} OFFSET #{offset}" +
            "</script>")
    List<InstInfoPO> selectForExport(@Param("procId") String procId,
                                     @Param("starterIds") java.util.Collection<String> starterIds,
                                     @Param("startTime") java.time.LocalDateTime startTime,
                                     @Param("endTime") java.time.LocalDateTime endTime,
                                     @Param("offset") int offset,
                                     @Param("limit") int limit);

    /**
     * 根据状态查询流程实例（分页）
     */
    // 原 SELECT * 会把 bpmn_xml_snapshot 等大文本列一并取回，
    // 改为与 selectByProcIdWithPage 一致的显式列清单（分页列表不需要快照大字段）
    // 两份各自手写的清单归口到 COLS_BASE，同时补上原清单漏掉的小列
    @Select("SELECT " + COLS_BASE + " FROM fe_wf_inst_info " +
            "WHERE status = #{status} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC LIMIT #{limit} OFFSET #{offset}")
    List<InstInfoPO> selectByStatus(@Param("status") Integer status, @Param("offset") int offset, @Param("limit") int limit);

    /**
     * 根据部门/分组统计流程实例
     */
    @Select("SELECT starter as userId, COUNT(*) as count FROM fe_wf_inst_info " +
            "WHERE (del_flag = 0 OR del_flag IS NULL) GROUP BY starter ORDER BY count DESC")
    List<Map<String, Object>> countGroupByDept();

    /**
     * 批量查询用户发起的流程实例数
     */
    List<Map<String, Object>> countBatchByStarters(@Param("starters") List<String> starters);

    /**
     * 查询用户的待办实例数
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_info " +
            "WHERE starter = #{starter} AND status IN (1, 2) AND delete_status = 0 " +
            "AND (del_flag = 0 OR del_flag IS NULL)")
    long countTodoByStarter(@Param("starter") String starter);

    /**
     * 我发起的、对应流程 status===1（进行中）的实例数。
     * 等价于 /task/my-launch（/task/my-apply）列表里 status===1 的行数。
     * <p>与 countTodoByStarter 的差别：后者含挂起（status=2），本方法精确 status=1。
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_info " +
            "WHERE starter = #{starter} AND status = 1 AND delete_status = 0 " +
            "AND (del_flag = 0 OR del_flag IS NULL)")
    long countTodoByStarterStatus1(@Param("starter") String starter);

    /**
     * 个人"全部"tab 列表里 status===1（进行中）的实例数。
     * 等价于 /task/all 列表里 status===1 的行数（即"五路并集去重后 status=1"）。
     * <p>实现思路：用 UNION ALL 把 5 路源合并成统一 inst_id 列表，外层 DISTINCT 保证同一流程只算一次。
     * 5 路源：
     * <ol>
     *   <li>我的待办（fe_wf_step_sign_user.deal_status=0）—— 待办本身即 status=1</li>
     *   <li>我的已办（fe_wf_step_sign_user.deal_status=1，去重同人双写）</li>
     *   <li>我的申请（fe_wf_inst_info.starter=me）</li>
     *   <li>抄送我的（fe_wf_inst_cc.cc_to_user_id=me）</li>
     *   <li>我抄送的（fe_wf_inst_cc.cc_form_user_id=me）</li>
     * </ol>
     * 全部走 LEFT JOIN fe_wf_inst_info，每路在内部就过滤 status=1，外层只做去重计数。
     * <p>性能：5 路各带索引字段 + 外层 DISTINCT，单用户通常 < 100 ms。
     */
    @Select("SELECT COUNT(*) FROM (" +
            "  SELECT DISTINCT inst_id FROM (" +
            "    SELECT s.inst_id AS inst_id FROM fe_wf_step_sign_user s " +
            "      JOIN fe_wf_inst_info i ON i.inst_id = s.inst_id " +
            "      WHERE s.user_id = #{userId} AND s.deal_status = 0 " +
            "        AND (s.del_flag = 0 OR s.del_flag IS NULL) " +
            "        AND (i.del_flag = 0 OR i.del_flag IS NULL) " +
            "        AND (i.delete_status = 0 OR i.delete_status IS NULL) " +
            "        AND i.status = 1 " +
            "    UNION ALL " +
            "    SELECT s.inst_id AS inst_id FROM fe_wf_step_sign_user s " +
            "      JOIN fe_wf_inst_info i ON i.inst_id = s.inst_id " +
            "      WHERE s.user_id = #{userId} AND s.deal_status = 1 " +
            "        AND (s.del_flag = 0 OR s.del_flag IS NULL) " +
            "        AND (i.del_flag = 0 OR i.del_flag IS NULL) " +
            "        AND (i.delete_status = 0 OR i.delete_status IS NULL) " +
            "        AND i.status = 1 " +
            "    UNION ALL " +
            "    SELECT i.inst_id AS inst_id FROM fe_wf_inst_info i " +
            "      WHERE i.starter = #{userId} AND i.status = 1 " +
            "        AND i.delete_status = 0 " +
            "        AND (i.del_flag = 0 OR i.del_flag IS NULL) " +
            "    UNION ALL " +
            "    SELECT c.inst_id AS inst_id FROM fe_wf_inst_cc c " +
            "      JOIN fe_wf_inst_info i ON i.inst_id = c.inst_id " +
            "      WHERE c.cc_to_user_id = #{userId} " +
            "        AND (c.del_flag = 0 OR c.del_flag IS NULL) " +
            "        AND (i.del_flag = 0 OR i.del_flag IS NULL) " +
            "        AND (i.delete_status = 0 OR i.delete_status IS NULL) " +
            "        AND i.status = 1 " +
            "    UNION ALL " +
            "    SELECT c.inst_id AS inst_id FROM fe_wf_inst_cc c " +
            "      JOIN fe_wf_inst_info i ON i.inst_id = c.inst_id " +
            "      WHERE c.cc_form_user_id = #{userId} " +
            "        AND (c.del_flag = 0 OR c.del_flag IS NULL) " +
            "        AND (i.del_flag = 0 OR i.del_flag IS NULL) " +
            "        AND (i.delete_status = 0 OR i.delete_status IS NULL) " +
            "        AND i.status = 1 " +
            "  ) t WHERE t.inst_id IS NOT NULL " +
            ") u")
    long countAllRunningByUserId(@Param("userId") String userId);

    /**
     * 查询用户的已办实例数
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_info " +
            "WHERE starter = #{starter} AND status = 3 " +
            "AND (del_flag = 0 OR del_flag IS NULL) " +
            "AND (delete_status = 0 OR delete_status IS NULL)")
    long countDoneByStarter(@Param("starter") String starter);

    // ==================== 20260803 新增 ====================

    /**
     * 查询用户已处理过但流程还在运行的实例数量。
     * 用于【我已办理】tab 右上角显示"未完成"角标。
     * <p>查询逻辑：
     * - fe_wf_step_sign_user.deal_status = 1（用户已处理）
     * - 关联 fe_wf_inst_info.status NOT IN (3, 9, 99)（流程未结束）
     * - 去重统计（同一实例用户可能处理多次）
     */
    @Select("SELECT COUNT(DISTINCT s.inst_id) FROM fe_wf_step_sign_user s " +
            "JOIN fe_wf_inst_info i ON i.inst_id = s.inst_id " +
            "WHERE s.user_id = #{userId} " +
            "  AND s.deal_status = 1 " +
            "  AND (i.del_flag = 0 OR i.del_flag IS NULL) " +
            "  AND (i.delete_status = 0 OR i.delete_status IS NULL) " +
            "  AND i.status NOT IN (3, 9, 99)")
    long countDoneRunningByUserId(@Param("userId") String userId);

    // ==================== 20260804 新增：formId 维度运行中统计 ====================

    /**
     * 某表单下当前用户的待办数（待办本身即运行中）。
     * formId 路径下的"待我审批"角标。
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_info i " +
            "JOIN fe_wf_step_sign_user s ON s.inst_id = i.inst_id " +
            "WHERE i.form_id = #{formId} " +
            "  AND s.user_id = #{userId} " +
            "  AND s.deal_status = 0 " +
            "  AND (i.del_flag = 0 OR i.del_flag IS NULL) " +
            "  AND (s.del_flag = 0 OR s.del_flag IS NULL) " +
            "  AND (i.delete_status = 0 OR i.delete_status IS NULL)")
    long countTodoByFormIdAndUserId(@Param("formId") String formId,
                                    @Param("userId") String userId);

    /**
     * 某表单下我发起的"运行中"实例数。
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_info " +
            "WHERE form_id = #{formId} AND starter = #{userId} " +
            "  AND status IN (1, 2) AND delete_status = 0 " +
            "  AND (del_flag = 0 OR del_flag IS NULL)")
    long countMyApplyRunningByFormId(@Param("formId") String formId,
                                     @Param("userId") String userId);

    /**
     * 某表单下我已办理的"运行中"实例数。
     */
    @Select("SELECT COUNT(DISTINCT s.inst_id) FROM fe_wf_step_sign_user s " +
            "JOIN fe_wf_inst_info i ON i.inst_id = s.inst_id " +
            "WHERE i.form_id = #{formId} " +
            "  AND s.user_id = #{userId} " +
            "  AND s.deal_status = 1 " +
            "  AND (i.del_flag = 0 OR i.del_flag IS NULL) " +
            "  AND (s.del_flag = 0 OR s.del_flag IS NULL) " +
            "  AND (i.delete_status = 0 OR i.delete_status IS NULL) " +
            "  AND i.status NOT IN (3, 9, 99)")
    long countDoneRunningByFormIdAndUserId(@Param("formId") String formId,
                                           @Param("userId") String userId);

    /**
     * 某表单下抄送给我的"运行中"实例数。
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_cc c " +
            "JOIN fe_wf_inst_info i ON i.inst_id = c.inst_id " +
            "WHERE i.form_id = #{formId} " +
            "  AND c.cc_to_user_id = #{userId} " +
            "  AND (c.del_flag = 0 OR c.del_flag IS NULL) " +
            "  AND (i.del_flag = 0 OR i.del_flag IS NULL) " +
            "  AND (i.delete_status = 0 OR i.delete_status IS NULL) " +
            "  AND i.status NOT IN (3, 9, 99)")
    long countCcToUserRunningByFormId(@Param("formId") String formId,
                                      @Param("userId") String userId);

    /**
     * 某表单下我发起的抄送中"运行中"实例数。
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_cc c " +
            "JOIN fe_wf_inst_info i ON i.inst_id = c.inst_id " +
            "WHERE i.form_id = #{formId} " +
            "  AND c.cc_form_user_id = #{userId} " +
            "  AND (c.del_flag = 0 OR c.del_flag IS NULL) " +
            "  AND (i.del_flag = 0 OR i.del_flag IS NULL) " +
            "  AND (i.delete_status = 0 OR i.delete_status IS NULL) " +
            "  AND i.status NOT IN (3, 9, 99)")
    long countCcFromUserRunningByFormId(@Param("formId") String formId,
                                        @Param("userId") String userId);

    // ==================== 2.11 流程分类与统计方法 ====================

    /**
     * 柱状图: 按流程定义统计实例数量
     *
     * @param startDate 开始时间
     * @param endDate   结束时间
     * @param limit     返回条数限制
     * @return 统计结果列表
     */
    @Select("SELECT proc_key as procdefid, process_name as procdefname, COUNT(*) as count " +
            "FROM fe_wf_inst_info " +
            "WHERE create_time >= #{startDate} AND create_time <= #{endDate} " +
            "AND (del_flag = 0 OR del_flag IS NULL) " +
            "GROUP BY proc_key, process_name ORDER BY count DESC LIMIT #{limit}")
    List<Map<String, Object>> countGroupByProcDefForHistogram(
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,
            @Param("limit") Integer limit);

    /**
     * 饼图: 按状态统计实例占比（支持百分比计算）
     *
     * @param startDate 开始时间
     * @param endDate   结束时间
     * @return 统计结果列表
     */
    @Select("SELECT status, COUNT(*) as count, " +
            "ROUND(COUNT(*) * 100.0 / NULLIF((SELECT COUNT(*) FROM fe_wf_inst_info " +
            " WHERE create_time >= #{startDate} AND create_time <= #{endDate} " +
            " AND (del_flag = 0 OR del_flag IS NULL)), 0), 2) as percentage " +
            "FROM fe_wf_inst_info " +
            "WHERE create_time >= #{startDate} AND create_time <= #{endDate} " +
            "AND (del_flag = 0 OR del_flag IS NULL) " +
            "GROUP BY status ORDER BY status")
    List<Map<String, Object>> countGroupByStatusForPieChart(
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate);

    /**
     * 柱状图: 按月统计申请数量
     *
     * @param me 用户名
     * @return 每月申请数量
     */
    @Select("SELECT TO_CHAR(create_time, 'YYYY-MM') as month, COUNT(*) as started " +
            "FROM fe_wf_inst_info " +
            "WHERE starter = #{me} AND EXTRACT(YEAR FROM create_time) = EXTRACT(YEAR FROM CURRENT_DATE) " +
            "AND (del_flag = 0 OR del_flag IS NULL) " +
            "GROUP BY TO_CHAR(create_time, 'YYYY-MM') ORDER BY month")
    List<Map<String, Object>> countByMonthApplied(@Param("me") String me);

    /**
     * 柱状图: 按月统计办理数量
     *
     * @param me 用户名
     * @return 每月办理数量
     */
    @Select("SELECT TO_CHAR(create_time, 'YYYY-MM') as month, COUNT(*) as completed " +
            "FROM fe_wf_inst_info " +
            "WHERE starter = #{me} AND status = 3 " +
            "AND EXTRACT(YEAR FROM create_time) = EXTRACT(YEAR FROM CURRENT_DATE) " +
            "AND (del_flag = 0 OR del_flag IS NULL) " +
            "GROUP BY TO_CHAR(create_time, 'YYYY-MM') ORDER BY month")
    List<Map<String, Object>> countByMonthHandled(@Param("me") String me);

    /**
     * 饼图: 按状态统计实例占比（按用户）
     *
     * @param me 用户名
     * @return 统计结果列表
     */
    @Select("SELECT status, COUNT(*) as count, " +
            "ROUND(COUNT(*) * 100.0 / NULLIF((SELECT COUNT(*) FROM fe_wf_inst_info " +
            " WHERE starter = #{me} AND (del_flag = 0 OR del_flag IS NULL)), 0), 2) as percentage " +
            "FROM fe_wf_inst_info " +
            "WHERE starter = #{me} AND (del_flag = 0 OR del_flag IS NULL) " +
            "GROUP BY status ORDER BY status")
    List<Map<String, Object>> countByStatusForPieChart(@Param("me") String me);

    /**
     * 月度统计: 按月统计经办数量
     *
     * @param me 用户名
     * @return 每月经办数量
     */
    @Select("SELECT TO_CHAR(create_time, 'YYYY-MM') as month, COUNT(*) as handled " +
            "FROM fe_wf_inst_info " +
            "WHERE starter = #{me} AND status IN (1, 2) " +
            "AND EXTRACT(YEAR FROM create_time) = EXTRACT(YEAR FROM CURRENT_DATE) " +
            "AND (del_flag = 0 OR del_flag IS NULL) " +
            "GROUP BY TO_CHAR(create_time, 'YYYY-MM') ORDER BY month")
    List<Map<String, Object>> countByMonthJingban(@Param("me") String me);

    /**
     * 月度统计: 按月统计主办数量
     *
     * @param me 用户名
     * @return 每月主办数量
     */
    @Select("SELECT TO_CHAR(create_time, 'YYYY-MM') as month, COUNT(*) as completed " +
            "FROM fe_wf_inst_info " +
            "WHERE starter = #{me} AND status = 3 " +
            "AND EXTRACT(YEAR FROM create_time) = EXTRACT(YEAR FROM CURRENT_DATE) " +
            "AND (del_flag = 0 OR del_flag IS NULL) " +
            "GROUP BY TO_CHAR(create_time, 'YYYY-MM') ORDER BY month")
    List<Map<String, Object>> countByMonthZhuban(@Param("me") String me);

    /**
     * 月度统计: 按月统计工作数据
     *
     * @param startDate 开始时间
     * @param endDate   结束时间
     * @return 统计结果列表
     */
    @Select("SELECT TO_CHAR(create_time, 'YYYY-MM') as month, " +
            "COUNT(*) FILTER (WHERE status IN (1, 2)) as started, " +
            "COUNT(*) FILTER (WHERE status = 3) as completed " +
            "FROM fe_wf_inst_info " +
            "WHERE create_time >= #{startDate} AND create_time <= #{endDate} " +
            "AND (del_flag = 0 OR del_flag IS NULL) " +
            "GROUP BY TO_CHAR(create_time, 'YYYY-MM') ORDER BY month")
    List<Map<String, Object>> countMonthlyWorkData(
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate);

    /**
     * 月度统计: 按月统计已办理数量
     *
     * @param startDate 开始时间
     * @param endDate   结束时间
     * @return 统计结果列表
     */
    @Select("SELECT TO_CHAR(create_time, 'YYYY-MM') as month, COUNT(*) as handled " +
            "FROM fe_wf_inst_info " +
            "WHERE status = 3 AND create_time >= #{startDate} AND create_time <= #{endDate} " +
            "AND (del_flag = 0 OR del_flag IS NULL) " +
            "GROUP BY TO_CHAR(create_time, 'YYYY-MM') ORDER BY month")
    List<Map<String, Object>> countMonthlyHandledData(
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate);

    /**
     * 物理删除：根据 proc_key 删除该流程所有实例（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_inst_info WHERE proc_key = #{procKey}")
    int physicalDeleteByProcKey(@Param("procKey") String procKey);

    /**
     * 查询：根据 proc_key 查询所有实例ID列表（用于级联清理时收集 instId）
     */
    @Select("SELECT inst_id FROM fe_wf_inst_info WHERE proc_key = #{procKey}")
    List<String> selectInstIdsByProcKey(@Param("procKey") String procKey);

    /**
     * 查询：根据 procId 查询所有实例ID列表
     */
    @Select("SELECT inst_id FROM fe_wf_inst_info WHERE proc_id = #{procId}")
    List<String> selectInstIdsByProcId(@Param("procId") String procId);

    // ==================== 20260724 新增（ADR-0010 流程定义版本化快照）====================

    /**
     * 统计引用了指定 model_key 的运行中实例数（status IN (1,2)）。
     * <p>用于删除 model 时的运行实例校验。
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_info " +
            "WHERE proc_key = #{modelKey} " +
            "  AND status IN (1, 2) " +
            "  AND (del_flag = 0 OR del_flag IS NULL)")
    long countActiveByModelKey(@Param("modelKey") String modelKey);

    /**
     * 统计引用了指定 model_key 的所有历史实例数（任意 status）。
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_info " +
            "WHERE proc_key = #{modelKey} " +
            "  AND (del_flag = 0 OR del_flag IS NULL)")
    long countHistoricalByModelKey(@Param("modelKey") String modelKey);

    /**
     * 按 proc_key + version 查询所有实例（用于按版本审计/迁移）。
     */
    @Select("SELECT * FROM fe_wf_inst_info " +
            "WHERE proc_key = #{modelKey} " +
            "  AND proc_version = #{version} " +
            "  AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY create_time DESC")
    List<InstInfoPO> selectByModelKeyAndVersion(@Param("modelKey") String modelKey,
                                                 @Param("version") Integer version);

    /**
     * 按"发起人 + 流程定义分类"分组统计当前用户作为发起人的有效流程实例数量。
     * <p>用于左侧分类树角标（左树通常配合"我的申请"tab，按分类筛选）。
     * <p>统计口径：
     * <ul>
     *   <li>只统计 inst_info.starter = #{userId} 的实例（"我发起的"）</li>
     *   <li>只计 status NOT IN (3, 9, 99) （运行中 / 挂起 / 在途，不计已结束/已退回/已作废）</li>
     *   <li>del_flag = 0 且 delete_status = 0</li>
     *   <li>关联 fe_wf_process_definition.definition_key = inst_info.proc_key，
     *       按 pd.category_id 聚合（草稿/未定义分类的实例不计入）</li>
     * </ul>
     * <p>返回值：List&lt;Map&lt;String, Object&gt;&gt;，每行 {categoryId: String, cnt: Long}
     */
    @Select("SELECT pd.category_id AS category_id, COUNT(i.inst_id) AS cnt " +
            "FROM fe_wf_inst_info i " +
            "JOIN fe_wf_process_definition pd ON pd.definition_key = i.proc_key " +
            "  AND (pd.del_flag = 0 OR pd.del_flag IS NULL) " +
            "  AND pd.category_id IS NOT NULL AND pd.category_id <> '' " +
            "WHERE i.starter = #{userId} " +
            "  AND (i.del_flag = 0 OR i.del_flag IS NULL) " +
            "  AND i.delete_status = 0 " +
            "  AND (i.status NOT IN (3, 9, 99) OR i.status IS NULL) " +
            "GROUP BY pd.category_id")
    List<java.util.Map<String, Object>> countActiveByStarterGroupedByCategory(@Param("userId") String userId);
}
