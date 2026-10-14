package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.InstStepBrief;
import org.flowengine.workflow.domain.model.instance.InstStepDetail;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * {@link InstStepQueryRepository} 的 infrastructure 实现（薄委托）。
 *
 * <p>通过 {@link InstStepMapper} 操作 fe_wf_inst_step 表，PO→领域模型手写逐字段转换，
 * 禁反射/BeanUtils。本类刻意不加 {@code @Primary}：按接口类型注入即可被 Spring 唯一匹配。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class InstStepQueryRepositoryAdapter implements InstStepQueryRepository {

    private final InstStepMapper instStepMapper;

    /**
     * 按一组 instId 批量查询当前待办步骤摘要。
     * <p>
     * 20261014-A0-2 第 6 批：原 ProcessInstanceQueryService 直连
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
     * 20261014-A0-2 第 6 批：原 ProcessInstanceDisplayService 直连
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
}
