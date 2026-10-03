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
     * 队列下一棒（环形取棒）：取 seq 严格大于 currentSeq 的最早 pending 任务；
     * 无则回环取全局 seq 最小的 pending 任务。
     * 20261003-chenweihua P1-2：原实现只取"全局最小 pending"，多继承人转交
     * （如 A 转交 [X,Y]，X/seq4、Y/seq5）后 X 同意会跳回原队列 B/seq2，批次顺序
     * 错乱。改为以"当前棒 seq"为锚：先看后继（同批继承人优先），无后继回环
     * 回原队列剩余棒次，保证每批注入任务内部按序消化、批间按创建顺序续接。
     */
    FreeFlowTask getNextPendingTask(Long instId, Integer currentSeq);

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
