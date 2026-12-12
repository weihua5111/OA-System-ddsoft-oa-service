package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.InstStep;
import org.flowengine.workflow.domain.model.instance.InstStepBrief;
import org.flowengine.workflow.domain.model.instance.InstStepDetail;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepEndTimePO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * {@link InstStepQueryRepository} 的 infrastructure 实现（薄委托）。
 *
 * <p>通过 {@link InstStepMapper} 操作 fe_wf_inst_step 表，PO→领域模型手写逐字段转换，
 * 禁反射/BeanUtils。本类刻意不加 {@code @Primary}：按接口类型注入即可被 Spring 唯一匹配。
 *
 */
@Component
@RequiredArgsConstructor
public class InstStepQueryRepositoryAdapter implements InstStepQueryRepository {

    private final InstStepMapper instStepMapper;

    /**
     * 按一组 instId 批量查询当前待办步骤摘要。
     * <p>
     * 2 第 6 批：原 ProcessInstanceQueryService 直连
     * {@code instStepMapper.selectCurrentStepsByInstIds}，自定义 SQL 原样转发，空列表不下发 SQL。
     */
    @Override
    public List<InstStepBrief> findCurrentStepsByInstIds(List<String> instIds) {
        if (instIds == null || instIds.isEmpty()) {
            return List.of();
        }
        List<InstStepPO> poList = instStepMapper.selectCurrentStepsByInstIds(instIds);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(InstStepQueryRepositoryAdapter::toBrief)
                .collect(Collectors.toList());
    }

    /**
     * 按 instId 查询该实例的全部步骤（时间线展示用）。
     * <p>
     * 2 第 6 批：原 ProcessInstanceDisplayService 直连
     * {@code instStepMapper.selectByInstId}，自定义 SQL 原样转发，空/空白 instId 不下发 SQL。
     */
    @Override
    public List<InstStepDetail> findByInstId(String instId) {
        if (instId == null || instId.isBlank()) {
            return List.of();
        }
        List<InstStepPO> poList = instStepMapper.selectByInstId(instId);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(InstStepQueryRepositoryAdapter::toDetail)
                .collect(Collectors.toList());
    }

    /**
     * PO 转领域模型（手写逐字段，禁反射/BeanUtils）。
     */
    private static InstStepBrief toBrief(InstStepPO po) {
        InstStepBrief brief = new InstStepBrief();
        brief.setInstId(po.getInstId());
        brief.setStepName(po.getStepName());
        brief.setCurhandler(po.getCurhandler());
        return brief;
    }

    /**
     * PO 转领域模型（手写逐字段，禁反射/BeanUtils）。
     */
    private static InstStepDetail toDetail(InstStepPO po) {
        InstStepDetail detail = new InstStepDetail();
        detail.setInstId(po.getInstId());
        detail.setStepId(po.getStepId());
        detail.setStepName(po.getStepName());
        detail.setDealUser(po.getDealUser());
        detail.setReceiveTime(po.getReceiveTime());
        detail.setDealTime(po.getDealTime());
        return detail;
    }

    /**
     * 按实例ID查询时间线步骤（全字段）。
     * <p>
     * 2 第 6 批：原 ProcessMonitorDataService.getTimeline 直连
     * {@code LambdaQueryWrapper + selectList}，条件与排序逐字搬移：
     * {@code inst_id = ? AND del_flag = 0} + {@code orderByAsc(sort_no).orderByAsc(receive_time)}。
     * 原代码对 instId 只做了外层 isBlank 判空（返回 emptyList），Wrapper 内无空值分支，
     * 故此处同样不在适配器里加 isBlank 短路之外的额外条件。
     */
    @Override
    public List<InstStep> findTimelineByInstId(String instId) {
        LambdaQueryWrapper<InstStepPO> wrapper = new LambdaQueryWrapper<InstStepPO>()
                .eq(InstStepPO::getInstId, instId)
                .eq(InstStepPO::getDelFlag, 0)
                .orderByAsc(InstStepPO::getSortNo)
                .orderByAsc(InstStepPO::getReceiveTime);
        List<InstStepPO> poList = instStepMapper.selectList(wrapper);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(InstStepQueryRepositoryAdapter::toStep)
                .collect(Collectors.toList());
    }

    /**
     * 按实例ID + 步骤ID查询步骤（全字段，不排序）。
     * <p>
     * 2 第 6 批：原 ProcessMonitorApplicationService.getInstStepDealInfo 直连
     * {@code LambdaQueryWrapper + selectList}，两个条件均为「非空白才追加」，无排序、无 del_flag 过滤。
     */
    @Override
    public List<InstStep> findByInstIdAndStepId(String instId, String stepId) {
        LambdaQueryWrapper<InstStepPO> wrapper = new LambdaQueryWrapper<>();
        if (instId != null && !instId.isBlank()) {
            wrapper.eq(InstStepPO::getInstId, instId);
        }
        if (stepId != null && !stepId.isBlank()) {
            wrapper.eq(InstStepPO::getStepId, stepId);
        }
        List<InstStepPO> poList = instStepMapper.selectList(wrapper);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(InstStepQueryRepositoryAdapter::toStep)
                .collect(Collectors.toList());
    }

    @Override
    public long countTodoByDealUser(String dealUser) {
        return instStepMapper.countTodoByDealUser(dealUser);
    }

    /**
     * 新增：批量取每个实例的「最后办理时间」（= 审核结束时间）。
     *
     * <p>转发 {@code InstStepMapper.selectLatestDealTimesByInstIds}（MAX(deal_time) 分组），
     * 空列表不下发 SQL；未办理过任何步骤的实例不会出现在结果里。
     */
    @Override
    public Map<String, LocalDateTime> findLatestDealTimes(List<String> instIds) {
        if (instIds == null || instIds.isEmpty()) {
            return Map.of();
        }
        List<InstStepEndTimePO> poList = instStepMapper.selectLatestDealTimesByInstIds(instIds);
        if (poList == null || poList.isEmpty()) {
            return Map.of();
        }
        Map<String, LocalDateTime> result = new LinkedHashMap<>();
        for (InstStepEndTimePO po : poList) {
            if (po == null || po.getInstId() == null || po.getLastDealTime() == null) {
                continue;
            }
            result.putIfAbsent(po.getInstId(), po.getLastDealTime());
        }
        return result;
    }
    @Override
    public long countDoneByDealUser(String dealUser) {
        return instStepMapper.countDoneByDealUser(dealUser);
    }

    @Override
    public long countByStatus(Integer status) {
        return instStepMapper.countByStatus(status);
    }

    /**
     * 按实例ID + 步骤ID查询单条步骤（含 form_data）。
     * <p>
     * 2 第 6 批：原 FormDataApplicationService / WorkflowFormRuntimeApplicationService
     * 直连 {@code instStepMapper.selectByInstIdAndStepId}，自定义 SQL 原样转发。
     * <p>
     * 存量缺陷修复：原实现 {@code toStep(mapper.select...)} 在未命中（mapper 返回 null）时
     * 对 null 调用 toStep 抛 NPE，与端口契约「无记录返回 null」不符，致
     * WorkflowFormRuntimeApplicationService.resolveStep / WorkNameEvaluationService.loadFormData
     * 的 null 防护分支永远走不到。这里补与 {@link #findOneByInstIdAndStepId} 等价的 null 防护。
     */
    @Override
    public InstStep findOneByInstIdAndStepIdWithFormData(String instId, String stepId) {
        InstStepPO po = instStepMapper.selectByInstIdAndStepId(instId, stepId);
        return po != null ? toStep(po) : null;
    }

    /**
     * 按实例ID查询全部步骤（全字段模型）。
     * <p>
     * 2 第 6 批：原 WorkflowFormRuntimeApplicationService.resolveStep 直连
     * {@code instStepMapper.selectByInstId}，自定义 SQL 原样转发（不含 form_data 列，
     * 故出参 formData 恒为 null，与迁移前一致）。
     */
    @Override
    public List<InstStep> findStepsByInstId(String instId) {
        List<InstStepPO> poList = instStepMapper.selectByInstId(instId);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(InstStepQueryRepositoryAdapter::toStep)
                .collect(Collectors.toList());
    }

    /**
     * 按主键更新步骤（MyBatis-Plus updateById 语义）。
     */
    @Override
    public int updateById(InstStep step) {
        InstStepPO po = new InstStepPO();
        po.setId(step.getId());
        po.setStepInstanceId(step.getStepInstanceId());
        po.setInstId(step.getInstId());
        po.setProcId(step.getProcId());
        po.setStepId(step.getStepId());
        po.setStepName(step.getStepName());
        po.setSortNo(step.getSortNo());
        po.setFormData(step.getFormData());
        po.setReceiveTime(step.getReceiveTime());
        po.setDealTime(step.getDealTime());
        po.setDealUser(step.getDealUser());
        po.setCurhandler(step.getCurhandler());
        po.setDeleteStatus(step.getDeleteStatus());
        po.setDelFlag(step.getDelFlag());
        return instStepMapper.updateById(po);
    }

    /**
     * {@inheritDoc}
     * <p>AD-002 第二批：逐字段转 PO 后原样转交 insertIfAbsent 自定义 SQL
     * （显式列集 + ON CONFLICT DO NOTHING），返回值不做加工。
     */
    @Override
    public int insertIfAbsent(InstStep step) {
        InstStepPO po = new InstStepPO();
        po.setId(step.getId());
        po.setStepInstanceId(step.getStepInstanceId());
        po.setInstId(step.getInstId());
        po.setProcId(step.getProcId());
        po.setStepId(step.getStepId());
        po.setStepName(step.getStepName());
        po.setSortNo(step.getSortNo());
        po.setFormData(step.getFormData());
        po.setReceiveTime(step.getReceiveTime());
        po.setDealTime(step.getDealTime());
        po.setDealUser(step.getDealUser());
        po.setCurhandler(step.getCurhandler());
        po.setDeleteStatus(step.getDeleteStatus());
        po.setDelFlag(step.getDelFlag());
        return instStepMapper.insertIfAbsent(po);
    }

    /**
     * {@inheritDoc}
     * <p>AD-002 第二批：原样转交 selectByInstIdAndStepId 单行查询，
     * 未命中返回 null（与迁移前调用点拿到的 PO==null 判断逐字等价）。
     * 与 {@link #findOneByInstIdAndStepIdWithFormData} 底层同一条 SQL；后者原无 null 防护
     * （未命中 NPE），现已补齐等价防护，两方法 null 语义一致，分立仅因出参口径历史命名。
     */
    @Override
    public InstStep findOneByInstIdAndStepId(String instId, String stepId) {
        InstStepPO po = instStepMapper.selectByInstIdAndStepId(instId, stepId);
        return po != null ? toStep(po) : null;
    }

    // ==================== AD-002 第六批新增（SubmitPostProcess/StartStep/ProcessInfo 注入端口化，薄委托） ====================

    /**
     * {@inheritDoc}
     * <p>20261212-chenweihua：全字段转 PO（字段集与 insertIfAbsent/updateById 一致）后
     * 原样转交 MP insert，冲突异常不吞，由调用方按启动/提交链路既有口径兜底。
     */
    @Override
    public int insert(InstStep step) {
        InstStepPO po = new InstStepPO();
        po.setId(step.getId());
        po.setStepInstanceId(step.getStepInstanceId());
        po.setInstId(step.getInstId());
        po.setProcId(step.getProcId());
        po.setStepId(step.getStepId());
        po.setStepName(step.getStepName());
        po.setSortNo(step.getSortNo());
        po.setFormData(step.getFormData());
        po.setReceiveTime(step.getReceiveTime());
        po.setDealTime(step.getDealTime());
        po.setDealUser(step.getDealUser());
        po.setCurhandler(step.getCurhandler());
        po.setDeleteStatus(step.getDeleteStatus());
        po.setDelFlag(step.getDelFlag());
        return instStepMapper.insert(po);
    }

    /**
     * {@inheritDoc}
     * <p>Wrapper 逐字搬移迁移前 buildProcessStepsTimeline 的步骤查询：
     * 仅 inst_id 等值（无条件追加），无 del_flag 过滤、无排序。
     */
    @Override
    public List<InstStep> listByInstId(String instId) {
        LambdaQueryWrapper<InstStepPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(InstStepPO::getInstId, instId);
        List<InstStepPO> poList = instStepMapper.selectList(wrapper);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(InstStepQueryRepositoryAdapter::toStep)
                .collect(Collectors.toList());
    }

    /**
     * PO 转全字段领域模型（手写逐字段，禁反射/BeanUtils）。
     * <p>字段集与 {@link InstStepPO} 逐字一致，含 curhandler / formData / deleteStatus
     * 三个 {@code @TableField(exist = false)} 的内存字段——它们同样在 JSON 契约内。
     */
    private static InstStep toStep(InstStepPO po) {
        InstStep step = new InstStep();
        step.setId(po.getId());
        step.setStepInstanceId(po.getStepInstanceId());
        step.setInstId(po.getInstId());
        step.setProcId(po.getProcId());
        step.setStepId(po.getStepId());
        step.setStepName(po.getStepName());
        step.setSortNo(po.getSortNo());
        step.setFormData(po.getFormData());
        step.setReceiveTime(po.getReceiveTime());
        step.setDealTime(po.getDealTime());
        step.setDealUser(po.getDealUser());
        step.setCurhandler(po.getCurhandler());
        step.setDeleteStatus(po.getDeleteStatus());
        step.setDelFlag(po.getDelFlag());
        return step;
    }
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /** {@inheritDoc} 自定义 SQL 原样转交，无守卫，影响行数不做加工。 */
    @Override
    public int deleteByInstId(String instId) {
        return instStepMapper.deleteByInstId(instId);
    }
}
