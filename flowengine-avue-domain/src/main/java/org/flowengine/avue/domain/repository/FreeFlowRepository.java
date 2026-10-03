package org.flowengine.avue.domain.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.avue.domain.model.entity.FreeFlowCc;
import org.flowengine.avue.domain.model.entity.FreeFlowInst;
import org.flowengine.avue.domain.model.entity.FreeFlowTask;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 自由流仓储（inst/task/cc 一个聚合一个仓储接口）
 * 20261003-chenweihua：只暴露服务编排所需的粗粒度动作；并发正确性靠两条 CAS：
 * finishTask 的 action=pending 谓词锁任务行，casAdvanceInstance 的 current_task_id
 * 谓词防指针被抢跳。
 */
public interface FreeFlowRepository {

    void saveInst(FreeFlowInst inst);

    void saveTasks(List<FreeFlowTask> tasks);

    void saveCcs(List<FreeFlowCc> ccs);

    FreeFlowInst getInst(Long id);

    List<FreeFlowInst> getInstByIds(Collection<Long> ids);

    FreeFlowTask getTask(Long id);

    /** 实例内按 seq 升序的全部任务（轨迹） */
    List<FreeFlowTask> listTasksByInst(Long instId);

    /**
     * 队列下一棒：实例内 seq 最小的 pending 任务。
     * 20261003 复核修正：原签名 afterSeq 被服务层误传成 taskId 使用——实际
     * "刚办完的那条已非 pending"，取最小 pending 即下一棒，无需 seq 过滤。
     */
    FreeFlowTask getFirstPendingTask(Long instId);

    /** 任务完成 CAS：pending→action，0 行=已被他人处理 */
    boolean finishTask(Long taskId, String action, String opinion, LocalDateTime finishTime);

    /** 实例推进 CAS：expectTaskId=null 用 IS NULL（MP 的 eq(col,null) 会生成恒假条件）；
     *  推进前实例必为 open（done/cancel 是终态无后继迁移），newTaskId=null 表示队尾办完 */
    boolean casAdvanceInstance(Long instId, Long expectTaskId, Long newTaskId, Integer newSeq,
                               String status, LocalDateTime finishTime);

    /** 我的待办：仅 open 实例当前指针任务（未来棒次与已终止实例都不显示） */
    IPage<FreeFlowTask> pageMyTasks(String userId, int page, int limit);

    /** 我的抄送 */
    IPage<FreeFlowCc> pageMyCc(String userId, int page, int limit);

    /** 是否实例参与人（处理人/抄送人），发起人由服务层用 inst.starter 判 */
    boolean isParticipant(Long instId, String userId);

    /** 批量解析用户显示名（best-effort，失败返回空 Map 不抛出） */
    Map<String, String> resolveNames(Collection<String> userIds);
}
