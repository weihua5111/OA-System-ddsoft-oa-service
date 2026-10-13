package org.flowengine.form.application.formdata;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.form.application.formdata.dto.TableSyncStatusVO;
import org.flowengine.form.infrastructure.mapper.FrmTableSyncStatusMapper;
import org.flowengine.form.infrastructure.persistence.po.FrmTableSyncStatusPO;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261013-chenweihua: 物理表同步状态服务
 *
 * <p><b>存在的理由</b>：建表是异步的，原实现 {@code ensurePhysicalTableAsync}
 * 失败只打 {@code log.warn}，用户点了保存看到「成功」但表可能根本没建起来。
 * 本服务把状态写进 {@code fe_frm_table_sync_status}，供前端轮询。</p>
 *
 * <p><b>🔴 事务边界的核心设计</b>：全部方法标
 * {@code propagation = REQUIRES_NEW}。原因：状态写入发生在异步线程里，
 * 而 DDL 执行不在事务内。若用默认 REQUIRED，异步线程会加入调用方事务，
 * 事务回滚时状态也会回滚 ⇒ 用户永远看到「正在新建」，永远等不到终态。
 * REQUIRES_NEW 让状态独立提交，<b>无论建表成功失败，状态都必须落库</b>
 * —— 这正是观测设施的基本要求：观测设施自己不能跟着业务一起挂。</p>
 *
 * @author chenweihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FormTableSyncStatusService {

    private final FrmTableSyncStatusMapper syncStatusMapper;
    private final JdbcTemplate jdbcTemplate;

    /**
     * 失败文案模板
     *
     * <p>🔴 <b>不要简化这段文案。</b>「表单内容已保存成功，不受影响」
     * 是用户最需要知道的信息 —— 没有这句，用户看到红色报错会以为
     * 表单没保存、要去重新填一遍。</p>
     *
     * <p>同理「已存数据会自动降级存入兜底列，不会丢失」对应 B0 保留的
     * {@code f_ext} JSONB 兜底列（方案 §4.2 D6）。</p>
     */
    private static final String FAILURE_TEMPLATE =
            "物理表同步失败：%s。表单内容已保存成功，不受影响。已存数据会自动降级存入兜底列，不会丢失。";

    /**
     * 标记 PENDING（保存接口刚返回时的初始态）
     *
     * <p>必须在<b>提交异步任务之前</b>同步调用：前端保存后立即轮询，
     * 若此时状态表里还没有记录，前端会拿到 null 并误判为「不需要建表」。</p>
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markPending(String formKey, Integer formVersion) {
        try {
            FrmTableSyncStatusPO po = new FrmTableSyncStatusPO();
            po.setFormKey(formKey);
            po.setFormVersion(formVersion);
            po.setStatus(PhysicalTableStatus.PENDING.name());
            po.setRetryCount(0);
            syncStatusMapper.upsert(po);
        } catch (Exception e) {
            // 🔴 状态写入失败不能影响保存流程 —— 它是观测设施，不是业务主链路
            log.warn("[FormSyncStatus] 写 PENDING 失败 formKey={} version={}: {}",
                    formKey, formVersion, e.getMessage());
        }
    }

    /**
     * 标记 SYNCING（异步线程已开始）
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markSyncing(String formKey, Integer formVersion, String tableName) {
        safeUpdateStatus(formKey, formVersion, PhysicalTableStatus.SYNCING, tableName, null);
    }

    /**
     * 标记 SUCCESS 并回填统计信息
     *
     * @param totalFields  schema 字段总数（由调用方给出，schema 就在手上）
     * @param addedFields  本次新增列数
     * @param retiredFields 本次退役列数（保留列不删，只标记）
     * @param totalColumns 物理表总列数（含历史退役列）
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markSuccess(String formKey, Integer formVersion, String tableName,
                            Integer totalFields, Integer addedFields, Integer retiredFields,
                            Integer totalColumns) {
        try {
            syncStatusMapper.markSuccess(formKey, formVersion, tableName,
                    totalFields, addedFields, retiredFields, totalColumns,
                    countRecords(tableName));
        } catch (Exception e) {
            log.warn("[FormSyncStatus] 写 SUCCESS 失败 formKey={} version={}: {}",
                    formKey, formVersion, e.getMessage());
        }
    }

    /**
     * 标记 SUCCESS —— <b>统计值全部由本方法实测得出</b>（推荐入口）
     *
     * <p>🔴 <b>为什么不接受调用方传入 addedFields/retiredFields</b>：
     * 调用方（FormDesignApplicationService）只知道 schema 字段总数，
     * 并不知道 DDL 实际新增了几列。若让它传，传的必然是 0 或猜测值，
     * 而前端提示「新增 0 列」会让用户困惑「我明明加了 3 个字段」。
     * 与其传假数据，不如在这里查一次数据库拿真实值。</p>
     *
     * <p>🔴 <b>addedFields 必须靠 DDL 前后快照差，不能靠「字段数减列数」</b>：
     * 增量加列场景下，DDL 执行完时 {@code schema 字段数 == 物理列数}，
     * 差值恒为 0，前端会显示「新增 0 列」，而用户明明刚加了两列 ——
     * 实测 fd_6 加 2 列后前端就显示「新增 0 列」。
     * 正确口径：{@code addedFields = after - before}，
     * 其中 {@code before} 由调用方<b>在执行 DDL 之前</b>调 {@link #countBusinessColumns} 取到。</p>
     *
     * @param tableName         物理表名
     * @param schemaFieldsCount schema 字段总数
     * @param beforeColumns     DDL 执行<b>前</b>的业务列数；-1 表示未取到（表当时不存在），
     *                         此时退化为「本次全部字段均为新增」
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markSuccessWithMeasuredStats(String formKey, Integer formVersion,
                                            String tableName, int schemaFieldsCount,
                                            int beforeColumns) {
        try {
            int afterColumns = countBusinessColumns(tableName);
            // before = -1 ⇒ 表刚创建 ⇒ 本次新增列数 = schema 字段数
            int baseline = beforeColumns < 0 ? 0 : beforeColumns;
            int addedFields = Math.max(0, afterColumns - baseline);
            // 退役列 = 建表时存在的列里，本次 schema 已不再包含的
            //（版本内只 ADD COLUMN 不 DROP，所以这里恒为 0，保留字段仅为口径完整）
            int retiredFields = Math.max(0, baseline - schemaFieldsCount);

            syncStatusMapper.markSuccess(formKey, formVersion, tableName,
                    schemaFieldsCount,
                    addedFields,
                    retiredFields,
                    afterColumns,
                    countRecords(tableName));
        } catch (Exception e) {
            log.warn("[FormSyncStatus] 写 SUCCESS 失败 formKey={} version={}: {}",
                    formKey, formVersion, e.getMessage());
        }
    }

    /**
     * 统计物理表的业务列数（DDL 前后快照都调它）
     *
     * <p>🔴 口径必须是「按 {@code f_} 前缀正向统计」，不能按系统列黑名单排除</p>
     *
     * <p>黑名单版本漏了 {@code proc_id / proc_key / step_key / form_id / form_key /
     * form_version / starter / dept_id / data_status / business_status / submit_time}
     * 共 11 个建表模板固定列。实测 {@code fe_frm_fd_6_v1}：真实 28 列中黑名单只命中 10 个，
     * 统计出 18，而业务列其实只有 7 —— 前端会显示「字段 7 个 / 退役 11 列」，两个数字都错。</p>
     *
     * <p>为什么前缀法更抗漂移：{@code FormTableManagerService} 里用户字段列名
     * 一律是 {@code COLUMN_PREFIX + fieldName}（即 {@code f_} 前缀），
     * 而 {@code SYSTEM_COLUMNS} 是<b>无前缀</b>的固定集合。
     * 前缀是建表的硬规则，系统列是可能随版本增删的清单 ——
     * 拿「硬规则」当判据，拿「易变清单」当判据才是本 bug 的根因。</p>
     *
     * <p>用 {@code left(column_name, 2) = 'f_'} 而非 {@code LIKE 'f\_%'}：
     * 避开 LIKE 下划线转义在不同客户端/方言下的差异。</p>
     *
     * @return 业务列数；表不存在或表名非法时返回 -1
     */
    public int countBusinessColumns(String tableName) {
        if (tableName == null || !tableName.matches("^[a-z_][a-z0-9_]{0,62}$")) {
            return -1;
        }
        String sql = """
                SELECT count(*) FROM information_schema.columns
                 WHERE table_schema = current_schema()
                   AND table_name = ?
                   AND left(column_name, 2) = 'f_'
                """;
        try {
            Integer cnt = jdbcTemplate.queryForObject(sql, Integer.class, tableName);
            return cnt == null ? -1 : cnt;
        } catch (Exception e) {
            log.debug("[FormSyncStatus] 统计列数失败 table={}: {}", tableName, e.getMessage());
            return -1;
        }
    }

    /**
     * 标记 NOT_REQUIRED（无字段定义的纯草稿）
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markNotRequired(String formKey, Integer formVersion) {
        safeUpdateStatus(formKey, formVersion, PhysicalTableStatus.NOT_REQUIRED, null, null);
    }

    /**
     * 标记 FAILED
     *
     * <p>🔴 {@code errorMessage} 会拼上数据安全说明后落库，
     * 前端直接展示即可，不需要自己拼。</p>
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(String formKey, Integer formVersion, String tableName, String rootCause) {
        String safeCause = sanitize(rootCause);
        String message = String.format(FAILURE_TEMPLATE, safeCause);
        // 表列宽 1000，超长会导致插入失败 —— 截断到 950 留出模板文案的余量
        if (message.length() > 1000) {
            message = message.substring(0, 950) + "…";
        }
        safeUpdateStatus(formKey, formVersion, PhysicalTableStatus.FAILED, tableName, message);
    }

    /**
     * 查询单个版本的状态
     *
     * @return 没记录时返回 null（前端应按「尚未开始」处理，不是错误）
     */
    @Transactional(readOnly = true)
    public TableSyncStatusVO getStatus(String formKey, Integer formVersion) {
        if (formKey == null || formKey.isBlank() || formVersion == null) {
            return null;
        }
        return toVO(syncStatusMapper.selectByKeyAndVersion(formKey, formVersion));
    }

    /**
     * 批量查询（前端表单列表页用）
     *
     * @return key 为 {@code formKey} 的 Map；无记录的 formKey 不会出现在结果里，
     *         前端需按 {@code getOrDefault} 处理
     */
    @Transactional(readOnly = true)
    public Map<String, TableSyncStatusVO> getStatusBatch(List<String> formKeys, Integer formVersion) {
        Map<String, TableSyncStatusVO> result = new HashMap<>();
        if (formKeys == null || formKeys.isEmpty() || formVersion == null) {
            return result;
        }
        List<FrmTableSyncStatusPO> list = syncStatusMapper.selectBatch(formKeys, formVersion);
        for (FrmTableSyncStatusPO po : list) {
            result.put(po.getFormKey(), toVO(po));
        }
        return result;
    }

    // ==================== 私有方法 ====================

    /**
     * 状态更新的统一异常兜底
     *
     * <p>状态写入失败只记 WARN，绝不抛出 —— 见 markPending 的注释。</p>
     */
    private void safeUpdateStatus(String formKey, Integer formVersion,
                                  PhysicalTableStatus status, String tableName, String errorMessage) {
        try {
            int rows = syncStatusMapper.updateStatus(formKey, formVersion,
                    status.name(), tableName, errorMessage);
            if (rows == 0) {
                // 记录不存在（极端情况：PENDING 写入也失败了）→ 补一次 upsert
                log.debug("[FormSyncStatus] 状态记录不存在，改走 upsert: {} v{}", formKey, formVersion);
                FrmTableSyncStatusPO po = new FrmTableSyncStatusPO();
                po.setFormKey(formKey);
                po.setFormVersion(formVersion);
                po.setStatus(status.name());
                po.setTableName(tableName);
                po.setErrorMessage(errorMessage);
                syncStatusMapper.upsert(po);
            }
        } catch (Exception e) {
            log.warn("[FormSyncStatus] 写 {} 失败 formKey={} version={}: {}",
                    status, formKey, formVersion, e.getMessage());
        }
    }

    /**
     * 统计物理表行数
     *
     * <p>🔴 表名必须先过白名单校验：这里拼的是动态 SQL，
     * 虽然表名来自内部生成而非用户输入，但「内部生成」不等于「一定安全」——
     * 一旦上游 sanitizeFormKey 有漏洞，这里就是注入点。</p>
     */
    private Long countRecords(String tableName) {
        if (tableName == null || !tableName.matches("^[a-z_][a-z0-9_]{0,62}$")) {
            return null;
        }
        try {
            Long cnt = jdbcTemplate.queryForObject(
                    "SELECT count(*) FROM \"" + tableName + "\"", Long.class);
            return cnt;
        } catch (Exception e) {
            // 表可能刚建还没提交，或已被人工删除 —— 不影响状态本身
            log.debug("[FormSyncStatus] 统计行数失败 table={}: {}", tableName, e.getMessage());
            return null;
        }
    }

    /**
     * 根因脱敏 + 截断
     *
     * <p>异常消息里可能含 SQL 片段、连接串等内部信息，直接给用户看不合适；
     * 但完全不给也不行（用户需要知道原因才能处理）。折中：
     * 取第一行、限长 300，交给上层再拼安全说明。</p>
     */
    private String sanitize(String rootCause) {
        if (rootCause == null || rootCause.isBlank()) {
            return "未知原因";
        }
        String firstLine = rootCause.split("\\r?\\n")[0].trim();
        return firstLine.length() > 300 ? firstLine.substring(0, 300) + "…" : firstLine;
    }

    /**
     * PO → VO
     */
    private TableSyncStatusVO toVO(FrmTableSyncStatusPO po) {
        if (po == null) {
            return null;
        }
        TableSyncStatusVO vo = new TableSyncStatusVO();
        vo.setFormKey(po.getFormKey());
        vo.setFormVersion(po.getFormVersion());
        vo.setTableName(po.getTableName());
        vo.setStatus(po.getStatus());
        vo.setErrorMessage(po.getErrorMessage());
        vo.setTotalFields(po.getTotalFields());
        vo.setAddedFields(po.getAddedFields());
        vo.setRetiredFields(po.getRetiredFields());
        vo.setTotalColumns(po.getTotalColumns());
        vo.setRecordCount(po.getRecordCount());
        vo.setUpdateTime(po.getUpdatedTime());
        return vo;
    }

    /**
     * 兼容方法：返回 VO 列表（供批量接口直接序列化）
     */
    public List<TableSyncStatusVO> toVOList(Map<String, TableSyncStatusVO> map) {
        return new ArrayList<>(map.values());
    }
}
