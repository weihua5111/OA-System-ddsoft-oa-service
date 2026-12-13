package org.flowengine.workflow.infrastructure.workflow.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.InstCc;
import org.flowengine.workflow.domain.repository.InstCcRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstCCMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstCCPO;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程实例抄送仓储适配器实现。
 *
 * <p> 第 6 批新增：领域模型 {@link InstCc} 与持久化模型
 * {@link InstCCPO} 之间手写逐字段互转，通过 {@link InstCCMapper} 落库。
 * 不使用反射/BeanUtils，不吞异常。
 *
 */
@Component
@RequiredArgsConstructor
public class InstCcRepositoryAdapter implements InstCcRepository {

    private final InstCCMapper instCCMapper;

    @Override
    public List<InstCc> findByInstId(String instId) {
        return toDomainList(instCCMapper.selectByInstId(instId));
    }

    @Override
    public List<InstCc> findByUserId(String userId) {
        return toDomainList(instCCMapper.selectByUserId(userId));
    }

    /**
     * 按抄送发起人取全量记录（【我抄送的】列表用）。
     * <p>SQL 原样转发 {@code InstCCMapper.selectByCcFormUserId}，不在此处改口径。
     *
     * 开发时间：2026-12-04
     * 作者：chenweihua
     */
    @Override
    public List<InstCc> findByCcFormUserId(String userId) {
        return toDomainList(instCCMapper.selectByCcFormUserId(userId));
    }

    @Override
    public List<InstCc> findByInstIdAndUserId(String instId, String userId) {
        return toDomainList(instCCMapper.selectByInstIdAndUserId(instId, userId));
    }

    @Override
    public InstCc findById(Long id) {
        return toDomain(instCCMapper.selectById(id));
    }

    @Override
    public int insert(InstCc cc) {
        InstCCPO po = toPO(cc);
        int rows = instCCMapper.insert(po);
        // 回写 MyBatis-Plus 生成的 id，保持调用方 insert 后立即读 cc.getId() 的语义不变。
        if (cc != null) {
            cc.setId(po.getId());
        }
        return rows;
    }

    @Override
    public int updateReadTimeByInstIdAndUserId(String instId, String userId, LocalDateTime readTime) {
        return instCCMapper.updateReadTimeByInstIdAndUserId(instId, userId, readTime);
    }

    @Override
    public int updateReadTimeByCcId(Long ccId, LocalDateTime readTime) {
        return instCCMapper.updateReadTimeByCcId(ccId, readTime);
    }

    @Override
    public int batchMarkAsReadByUserId(String userId, LocalDateTime readTime) {
        return instCCMapper.batchMarkAsReadByUserId(userId, readTime);
    }

    @Override
    public long countUnreadByCcUserId(String userId) {
        return instCCMapper.countUnreadByCcUserId(userId);
    }

    /**
     * 我抄送出去、接收人仍未阅读的记录数。
     * <p>SQL 原样转发 {@code InstCCMapper.countUnreadByCcFormUserId}，不在此处改口径。
     *
     * 开发时间：2026-12-04
     * 作者：chenweihua
     */
    @Override
    public long countUnreadByCcFormUserId(String userId) {
        return instCCMapper.countUnreadByCcFormUserId(userId);
    }

    @Override
    public List<String> findCcToUserIds(String instId, List<String> userIds) {
        return instCCMapper.selectCcToUserIds(instId, userIds);
    }

    @Override
    public List<InstCc> findByUserIdWithPage(String userId, int limit, int offset) {
        return toDomainList(instCCMapper.selectByUserIdWithPage(userId, limit, offset));
    }

    @Override
    public long countByUserId(String userId) {
        return instCCMapper.countByUserId(userId);
    }

    @Override
    public List<InstCc> findByCcFormUserIdWithPage(String userId, int limit, int offset) {
        return toDomainList(instCCMapper.selectByCcFormUserIdWithPage(userId, limit, offset));
    }

    @Override
    public long countCcFromUserActive(String userId) {
        return instCCMapper.countCcFromUserActive(userId);
    }

    @Override
    public int deleteByCcId(Long ccId) {
        return instCCMapper.deleteByCcId(ccId);
    }

    @Override
    public long countCcToUserActive(String userId) {
        return instCCMapper.countCcToUserActive(userId);
    }

    // ==================== ：前端任务兼容接口下沉 ====================

    /**
     * 抄送我的、流程仍在运行中的实例数（含挂起）。
     * <p>原 Controller /task/counts 直连 {@code InstCCMapper.countCcToUserRunning}，
     * SQL 原样转发。
     */
    @Override
    public long countCcToUserRunning(String userId) {
        return instCCMapper.countCcToUserRunning(userId);
    }

    /**
     * 抄送我的、流程 status===1 的实例数。
     */
    @Override
    public long countCcToUserRunningStatus1(String userId) {
        return instCCMapper.countCcToUserRunningStatus1(userId);
    }

    /**
     * 我发起的抄送、流程仍在运行中的实例数（含挂起）。
     */
    @Override
    public long countCcFromUserRunning(String userId) {
        return instCCMapper.countCcFromUserRunning(userId);
    }

    /**
     * 我发起的抄送、流程 status===1 的实例数。
     */
    @Override
    public long countCcFromUserRunningStatus1(String userId) {
        return instCCMapper.countCcFromUserRunningStatus1(userId);
    }

    /**
     * {@inheritDoc}
     * <p>AD-002 第十五批：单参原样转交 {@code selectUnreadByUserId} 既有 SQL
     * （未读 + 未删 + 实例未软删 + cc_time 倒序），逐字段转领域模型，不追加加工。
     */
    @Override
    public List<InstCc> findUnreadByUserId(String userId) {
        return toDomainList(instCCMapper.selectUnreadByUserId(userId));
    }

    /**
     * PO 列表转领域模型列表。
     */
    private List<InstCc> toDomainList(List<InstCCPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * 持久化模型转领域模型（逐字段，禁反射/BeanUtils）。
     */
    private InstCc toDomain(InstCCPO po) {
        if (po == null) {
            return null;
        }
        return InstCc.builder()
                .id(po.getId())
                .instId(po.getInstId())
                .stepId(po.getStepId())
                .stepName(po.getStepName())
                .taskId(po.getTaskId())
                .ccFormUserId(po.getCcFormUserId())
                .ccToUserId(po.getCcToUserId())
                .ccUserId(po.getCcUserId())
                .operator(po.getOperator())
                .opinion(po.getOpinion())
                .ccTime(po.getCcTime())
                .createTime(po.getCreateTime())
                .readStatus(po.getReadStatus())
                .readTime(po.getReadTime())
                .delFlag(po.getDelFlag())
                .procName(po.getProcName())
                .title(po.getTitle())
                .starterId(po.getStarterId())
                .starterName(po.getStarterName())
                .urgency(po.getUrgency())
                .procId(po.getProcId())
                .build();
    }

    /**
     * 领域模型转持久化模型（逐字段，禁反射/BeanUtils）。
     */
    private InstCCPO toPO(InstCc cc) {
        if (cc == null) {
            return null;
        }
        InstCCPO po = new InstCCPO();
        po.setId(cc.getId());
        po.setInstId(cc.getInstId());
        po.setStepId(cc.getStepId());
        po.setStepName(cc.getStepName());
        po.setTaskId(cc.getTaskId());
        po.setCcFormUserId(cc.getCcFormUserId());
        po.setCcToUserId(cc.getCcToUserId());
        po.setCcUserId(cc.getCcUserId());
        po.setOperator(cc.getOperator());
        po.setOpinion(cc.getOpinion());
        po.setCcTime(cc.getCcTime());
        po.setCreateTime(cc.getCreateTime());
        po.setReadStatus(cc.getReadStatus());
        po.setReadTime(cc.getReadTime());
        po.setDelFlag(cc.getDelFlag());
        po.setProcName(cc.getProcName());
        po.setTitle(cc.getTitle());
        po.setStarterId(cc.getStarterId());
        po.setStarterName(cc.getStarterName());
        po.setUrgency(cc.getUrgency());
        po.setProcId(cc.getProcId());
        return po;
    }

    // ==================== AD-002 第五批新增（ProcessInstancePurgeService 注入端口化，薄委托） ====================

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public int deleteByInstId(String instId) {
        return instCCMapper.deleteByInstId(instId);
    }

    // ==================== AD-002 第六批新增（ProcessInfoApplicationService 注入端口化，薄委托） ====================

    /** {@inheritDoc} 三参原样转交自定义 SQL，返回值不做加工。 */
    @Override
    public long countByModelIdAndCcTimeRange(String modelId, LocalDateTime start, LocalDateTime end) {
        return instCCMapper.countByModelIdAndCcTimeRange(modelId, start, end);
    }

    /** {@inheritDoc} 两参原样转交自定义 SQL，返回值不做加工。 */
    @Override
    public int countByInstIdAndUserId(String instId, String userId) {
        return instCCMapper.countByInstIdAndUserId(instId, userId);
    }

    // ==================== AD-002 第十三批新增（ProcessOperationService 注入端口化） ====================

    /** {@inheritDoc} 领域模型逐字段转 PO 后一次批量转交 BaseMapper insert(Collection)，不拆条、不改批量语义。 */
    @Override
    public void insertBatch(List<InstCc> ccList) {
        List<InstCCPO> poList = ccList.stream().map(this::toPO).collect(Collectors.toList());
        instCCMapper.insert(poList);
    }

    /** {@inheritDoc} 单参原样转交 XML SQL markAsRead（旧口径无 readTime 入参，与 updateReadTimeByCcId 刻意不同源）。 */
    @Override
    public int markAsReadByCcId(Long ccId) {
        return instCCMapper.markAsRead(ccId);
    }
}
