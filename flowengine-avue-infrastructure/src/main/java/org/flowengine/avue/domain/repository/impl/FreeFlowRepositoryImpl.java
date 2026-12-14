package org.flowengine.avue.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.avue.domain.model.entity.FreeFlowCc;
import org.flowengine.avue.domain.model.entity.FreeFlowInst;
import org.flowengine.avue.domain.model.entity.FreeFlowTask;
import org.flowengine.avue.domain.repository.FreeFlowRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.avue.mapper.FreeFlowCcMapper;
import org.flowengine.infrastructure.avue.mapper.FreeFlowInstMapper;
import org.flowengine.infrastructure.avue.mapper.FreeFlowTaskMapper;
import org.flowengine.infrastructure.avue.persistence.FreeFlowCcPO;
import org.flowengine.infrastructure.avue.persistence.FreeFlowInstPO;
import org.flowengine.infrastructure.avue.persistence.FreeFlowTaskPO;
import org.flowengine.infrastructure.avue.persistence.converter.FreeFlowCcConverter;
import org.flowengine.infrastructure.avue.persistence.converter.FreeFlowInstConverter;
import org.flowengine.infrastructure.avue.persistence.converter.FreeFlowTaskConverter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 自由流仓储实现
 * 口径对齐同模块 AvueConfigRepositoryImpl——LambdaWrapper 全参数化、
 * 显式逻辑删除条件、列表查询排除大字段。待办过滤用固定子查询（inSql 常量子句，无注入面）：
 * 任务必须"pending 且恰好被实例 current_task_id 指向"才是可办待办，未来棒次不提前暴露。
 * resolveNames 走 JdbcTemplate 直查 sys_user（avue 模块不依赖 system 模块，取不到时
 * 返回空 Map 降级、名字列留空，绝不让展示层问题阻塞流转主流程）。
 * M4 avue 批：Mapper 参数改为 infra 侧 PO，实体↔PO 经转换器全字段转换，SQL 条件逐字不变；
 * saveInst 回写雪花 ID，pageMyTasks/pageMyCc 端口去 IPage 化改 PageResult。
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class FreeFlowRepositoryImpl implements FreeFlowRepository {

    private final FreeFlowInstMapper instMapper;
    private final FreeFlowTaskMapper taskMapper;
    private final FreeFlowCcMapper ccMapper;
    private final JdbcTemplate jdbcTemplate;

    /** 待办 = 我的 pending 任务 ∩ 所有 open 实例的当前指针（done/cancel 实例不在其中，
     *  被拒绝/终止的实例剩余棒次随之失效） */
    private static final String ACTIONABLE_SUBQUERY =
        "select current_task_id from fe_avue_freeflow_inst where status = 'open' and del_flag = 0";

    @Override
    public void saveInst(FreeFlowInst inst) {
        FreeFlowInstPO po = FreeFlowInstConverter.toPO(inst);
        instMapper.insert(po);
        // ASSIGN_ID 雪花写在 PO 上，回写实体：调用方随后要用 inst.getId() 挂任务/抄送
        inst.setId(po.getId());
    }

    /**
     * 任务批量插入：一次 batchUpdate 替代 N 次单条 insert（发起/转交各注入一批棒次）。
     * id 用 IdWorker 雪花生成，与 MyBatis-Plus ASSIGN_ID 策略一致；未显式赋值的字段
     * 显式兜底 DB 默认值（read_flag/urge_count/timeout_flag→0、timeout_hours→72、
     * create_time→now），保证与单条 insert 依赖 DEFAULT 的行为完全等价；
     * 失败抛异常由调用方 @Transactional 整批回滚，无脏半批。
     */
    private static final String TASK_INSERT_SQL =
        "INSERT INTO fe_avue_freeflow_task (id, inst_id, seq, handler_id, handler_name, action, opinion, "
        + "attach_json, read_flag, urge_count, urge_time, timeout_hours, timeout_flag, timeout_time, "
        + "create_time, finish_time) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    /** timeout_hours 兜底值：与迁移脚本 DDL DEFAULT 72 对齐（实体未赋值时视为 3 天守卫） */
    private static final int DEFAULT_TIMEOUT_HOURS = 72;

    @Override
    public void saveTasks(List<FreeFlowTask> tasks) {
        if (tasks == null || tasks.isEmpty()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        List<Object[]> batch = new ArrayList<>(tasks.size());
        for (FreeFlowTask t : tasks) {
            batch.add(new Object[]{
                t.getId() != null ? t.getId() : IdWorker.getId(),
                t.getInstId(),
                t.getSeq(),
                t.getHandlerId(),
                t.getHandlerName(),
                t.getAction() != null ? t.getAction() : "pending",
                t.getOpinion(),
                t.getAttachJson(),
                t.getReadFlag() != null ? t.getReadFlag() : 0,
                t.getUrgeCount() != null ? t.getUrgeCount() : 0,
                t.getUrgeTime(),
                t.getTimeoutHours() != null ? t.getTimeoutHours() : DEFAULT_TIMEOUT_HOURS,
                t.getTimeoutFlag() != null ? t.getTimeoutFlag() : 0,
                t.getTimeoutTime(),
                t.getCreateTime() != null ? t.getCreateTime() : now,
                t.getFinishTime()
            });
        }
        jdbcTemplate.batchUpdate(TASK_INSERT_SQL, batch);
    }

    /**
     * 抄送批量插入：一次 batchUpdate；null 字段兜底与 saveTasks 同款语义
     * （read_flag/del_flag→0、create_time→now、id 雪花生成）。
     */
    private static final String CC_INSERT_SQL =
        "INSERT INTO fe_avue_freeflow_cc (id, inst_id, task_id, user_id, user_name, read_flag, "
        + "create_time, del_flag) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

    @Override
    public void saveCcs(List<FreeFlowCc> ccs) {
        if (ccs == null || ccs.isEmpty()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        List<Object[]> batch = new ArrayList<>(ccs.size());
        for (FreeFlowCc c : ccs) {
            batch.add(new Object[]{
                c.getId() != null ? c.getId() : IdWorker.getId(),
                c.getInstId(),
                c.getTaskId(),
                c.getUserId(),
                c.getUserName(),
                c.getReadFlag() != null ? c.getReadFlag() : 0,
                c.getCreateTime() != null ? c.getCreateTime() : now,
                c.getDelFlag() != null ? c.getDelFlag() : 0
            });
        }
        jdbcTemplate.batchUpdate(CC_INSERT_SQL, batch);
    }

    @Override
    public FreeFlowInst getInst(Long id) {
        LambdaQueryWrapper<FreeFlowInstPO> w = new LambdaQueryWrapper<>();
        w.eq(FreeFlowInstPO::getId, id).eq(FreeFlowInstPO::getDelFlag, 0);
        return FreeFlowInstConverter.toDomain(instMapper.selectOne(w));
    }

    @Override
    public List<FreeFlowInst> getInstByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FreeFlowInstPO> w = new LambdaQueryWrapper<>();
        w.in(FreeFlowInstPO::getId, ids).eq(FreeFlowInstPO::getDelFlag, 0);
        return FreeFlowInstConverter.toDomainList(instMapper.selectList(w));
    }

    @Override
    public FreeFlowTask getTask(Long id) {
        return FreeFlowTaskConverter.toDomain(taskMapper.selectById(id));
    }

    @Override
    public List<FreeFlowTask> listTasksByInst(Long instId) {
        LambdaQueryWrapper<FreeFlowTaskPO> w = new LambdaQueryWrapper<>();
        w.eq(FreeFlowTaskPO::getInstId, instId).orderByAsc(FreeFlowTaskPO::getSeq, FreeFlowTaskPO::getId);
        return FreeFlowTaskConverter.toDomainList(taskMapper.selectList(w));
    }

    @Override
    public FreeFlowTask getNextPendingTask(Long instId, Integer currentSeq) {
        // 第一步：取 seq 严格大于 currentSeq 的最早 pending（同批转交继承人在前）
        LambdaQueryWrapper<FreeFlowTaskPO> w = new LambdaQueryWrapper<>();
        w.eq(FreeFlowTaskPO::getInstId, instId)
         .eq(FreeFlowTaskPO::getAction, "pending")
         .gt(FreeFlowTaskPO::getSeq, currentSeq)
         .orderByAsc(FreeFlowTaskPO::getSeq, FreeFlowTaskPO::getId);
        // 只取第一条且不数总数
        Page<FreeFlowTaskPO> p = new Page<>(1, 1);
        p.setSearchCount(false);
        List<FreeFlowTaskPO> rows = taskMapper.selectPage(p, w).getRecords();
        if (!rows.isEmpty()) {
            return FreeFlowTaskConverter.toDomain(rows.get(0));
        }
        // 第二步：无后继则回环取全局 seq 最小 pending（回到原队列剩余棒次）
        LambdaQueryWrapper<FreeFlowTaskPO> w2 = new LambdaQueryWrapper<>();
        w2.eq(FreeFlowTaskPO::getInstId, instId)
          .eq(FreeFlowTaskPO::getAction, "pending")
          .orderByAsc(FreeFlowTaskPO::getSeq, FreeFlowTaskPO::getId);
        Page<FreeFlowTaskPO> p2 = new Page<>(1, 1);
        p2.setSearchCount(false);
        List<FreeFlowTaskPO> rows2 = taskMapper.selectPage(p2, w2).getRecords();
        return rows2.isEmpty() ? null : FreeFlowTaskConverter.toDomain(rows2.get(0));
    }

    @Override
    public boolean finishTask(Long taskId, String action, String opinion, LocalDateTime finishTime) {
        LambdaUpdateWrapper<FreeFlowTaskPO> w = new LambdaUpdateWrapper<>();
        w.eq(FreeFlowTaskPO::getId, taskId)
         .eq(FreeFlowTaskPO::getAction, "pending")   // CAS：0 行 = 已被他人处理
         .set(FreeFlowTaskPO::getAction, action)
         .set(FreeFlowTaskPO::getOpinion, opinion)
         .set(FreeFlowTaskPO::getFinishTime, finishTime);
        return taskMapper.update(null, w) > 0;
    }

    @Override
    public boolean casAdvanceInstance(Long instId, Long expectTaskId, Long newTaskId, Integer newSeq,
                                      String status, LocalDateTime finishTime) {
        LambdaUpdateWrapper<FreeFlowInstPO> w = new LambdaUpdateWrapper<>();
        w.eq(FreeFlowInstPO::getId, instId);
        // 20261003 复核：MP 的 eq(col, null) 生成 "= NULL" 恒假条件，指针为空的谓词必须走 IS NULL
        if (expectTaskId == null) {
            w.isNull(FreeFlowInstPO::getCurrentTaskId);
        } else {
            w.eq(FreeFlowInstPO::getCurrentTaskId, expectTaskId);
        }
        w.eq(FreeFlowInstPO::getStatus, "open")   // 只有 open 实例存在推进（done/cancel 终态）
         .set(FreeFlowInstPO::getCurrentTaskId, newTaskId)
         .set(newSeq != null, FreeFlowInstPO::getSeq, newSeq)
         .set(status != null, FreeFlowInstPO::getStatus, status)
         .set(finishTime != null, FreeFlowInstPO::getFinishTime, finishTime);
        return instMapper.update(null, w) > 0;
    }

    @Override
    public PageResult<FreeFlowTask> pageMyTasks(String userId, int page, int limit) {
        LambdaQueryWrapper<FreeFlowTaskPO> w = new LambdaQueryWrapper<>();
        w.eq(FreeFlowTaskPO::getHandlerId, userId)
         .eq(FreeFlowTaskPO::getAction, "pending")
         .inSql(FreeFlowTaskPO::getId, ACTIONABLE_SUBQUERY)
         .orderByDesc(FreeFlowTaskPO::getCreateTime);
        Page<FreeFlowTaskPO> result = taskMapper.selectPage(new Page<>(page, limit), w);
        return PageResult.of(FreeFlowTaskConverter.toDomainList(result.getRecords()),
                result.getTotal(), page, limit);
    }

    @Override
    public PageResult<FreeFlowCc> pageMyCc(String userId, int page, int limit) {
        LambdaQueryWrapper<FreeFlowCcPO> w = new LambdaQueryWrapper<>();
        w.eq(FreeFlowCcPO::getUserId, userId)
         .eq(FreeFlowCcPO::getDelFlag, 0)
         .orderByDesc(FreeFlowCcPO::getCreateTime);
        Page<FreeFlowCcPO> result = ccMapper.selectPage(new Page<>(page, limit), w);
        return PageResult.of(FreeFlowCcConverter.toDomainList(result.getRecords()),
                result.getTotal(), page, limit);
    }

    @Override
    public boolean isParticipant(Long instId, String userId) {
        LambdaQueryWrapper<FreeFlowTaskPO> tw = new LambdaQueryWrapper<>();
        tw.eq(FreeFlowTaskPO::getInstId, instId).eq(FreeFlowTaskPO::getHandlerId, userId);
        if (taskMapper.selectCount(tw) > 0) {
            return true;
        }
        LambdaQueryWrapper<FreeFlowCcPO> cw = new LambdaQueryWrapper<>();
        cw.eq(FreeFlowCcPO::getInstId, instId).eq(FreeFlowCcPO::getUserId, userId).eq(FreeFlowCcPO::getDelFlag, 0);
        return ccMapper.selectCount(cw) > 0;
    }

    @Override
    public Map<String, String> resolveNames(Collection<String> userIds) {
        Set<String> ids = new LinkedHashSet<>(userIds == null ? Set.of() : userIds);
        ids.removeIf(s -> s == null || s.isBlank());
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        try {
            // user_id 为 bigint：字符串参数显式 ::bigint，PG 不做隐式转换
            String sql = "select user_id, nick_name from sys_user where user_id in ("
                + String.join(",", Collections.nCopies(ids.size(), "?::bigint")) + ")";
            Map<String, String> map = new HashMap<>();
            jdbcTemplate.query(sql, rs -> {
                map.put(rs.getString("user_id"), rs.getString("nick_name"));
            }, ids.toArray());
            return map;
        } catch (Exception e) {
            // 名字只是展示快照，解析失败降级为空（流转主流程不因展示失败而回滚）
            log.warn("[FreeFlow] 批量解析用户名失败，名字列留空: ids={}, error={}", ids, e.getMessage());
            return Collections.emptyMap();
        }
    }

    // ==================== G5 增强（：撤回 / 催办 / 超时） ====================

    /**
     * 撤回 CAS 走一条参数化 UPDATE ... WHERE EXISTS：
     * current_task_id 谓词防指针被抢跳，EXISTS(任务仍 pending) 防"正在办理中被撤回"——
     * 任务一旦被处理（action 离开 pending）本语句立即判负，撤回与办理在同一事务提交点上互斥。
     */
    @Override
    public boolean recallInst(Long instId, Long expectTaskId, LocalDateTime finishTime) {
        String sql = "update fe_avue_freeflow_inst set status = 'recalled', current_task_id = null, "
            + "finish_time = ? where id = ? and status = 'open' and current_task_id = ? "
            + "and exists (select 1 from fe_avue_freeflow_task where id = ? and action = 'pending')";
        return jdbcTemplate.update(sql, finishTime, instId, expectTaskId, expectTaskId) > 0;
    }

    @Override
    public int terminatePendingTasks(Long instId) {
        String sql = "update fe_avue_freeflow_task set action = 'cancelled' "
            + "where inst_id = ? and action = 'pending'";
        return jdbcTemplate.update(sql, instId);
    }

    /** 催办 CAS：action 仍为 pending 才 +1（防对已办/已终止任务催办），次数原子自增不依赖先读 */
    @Override
    public boolean urgeTask(Long taskId, LocalDateTime urgeTime) {
        String sql = "update fe_avue_freeflow_task set urge_count = urge_count + 1, urge_time = ? "
            + "where id = ? and action = 'pending'";
        return jdbcTemplate.update(sql, urgeTime, taskId) > 0;
    }

    /** 超时候选：open 实例指针任务 ∩ pending ∩ 未标定；一次 IN 子查询，无 N+1 */
    @Override
    public List<FreeFlowTask> listTimeoutCandidates() {
        LambdaQueryWrapper<FreeFlowTaskPO> w = new LambdaQueryWrapper<>();
        w.eq(FreeFlowTaskPO::getAction, "pending")
         .apply("(timeout_flag is null or timeout_flag = 0)")
         .inSql(FreeFlowTaskPO::getId, ACTIONABLE_SUBQUERY);
        return FreeFlowTaskConverter.toDomainList(taskMapper.selectList(w));
    }

    /** 标定超时 CAS：仅在 0→1 且仍 pending 时生效，幂等（0 行=已标过或已处理） */
    @Override
    public boolean markTaskTimeout(Long taskId, LocalDateTime timeoutTime) {
        String sql = "update fe_avue_freeflow_task set timeout_flag = 1, timeout_time = ? "
            + "where id = ? and action = 'pending' and (timeout_flag is null or timeout_flag = 0)";
        return jdbcTemplate.update(sql, timeoutTime, taskId) > 0;
    }
}
