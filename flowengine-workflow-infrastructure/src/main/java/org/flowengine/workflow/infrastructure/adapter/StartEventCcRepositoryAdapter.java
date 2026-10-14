package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.StartEventCc;
import org.flowengine.workflow.domain.repository.StartEventCcRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.StartEventCcMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.StartEventCcPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程开始事件抄送配置仓储适配器（DDD Infrastructure 层 / 防腐层实现）。
 * <p>
 * 逐字段手写 {@code StartEventCcPO} → {@link StartEventCc} 互转，禁反射 / BeanUtils。
 * <p>
 * 本类刻意不加 {@code @Primary}：按接口类型注入即可被 Spring 唯一匹配。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class StartEventCcRepositoryAdapter implements StartEventCcRepository {

    private final StartEventCcMapper startEventCcMapper;

    @Override
    public List<StartEventCc> findByProcId(String procId) {
        List<StartEventCcPO> poList = startEventCcMapper.selectByProcId(procId);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(StartEventCcRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    private static StartEventCc toDomain(StartEventCcPO po) {
        if (po == null) {
            return null;
        }
        return StartEventCc.builder()
                .id(po.getId())
                .procId(po.getProcId())
                .ccUserId(po.getCcUserId())
                .ccUserName(po.getCcUserName())
                .operator(po.getOperator())
                .opinion(po.getOpinion())
                .createTime(po.getCreateTime())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .build();
    }
}