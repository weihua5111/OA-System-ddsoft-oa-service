package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.EndEventCc;
import org.flowengine.workflow.domain.repository.EndEventCcRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.EndEventCcMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.EndEventCcPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程结束事件抄送配置仓储适配器（DDD Infrastructure 层 / 防腐层实现）。
 * <p>
 * 逐字段手写 {@code EndEventCcPO} → {@link EndEventCc} 互转，禁反射 / BeanUtils。
 * <p>
 * 本类刻意不加 {@code @Primary}：按接口类型注入即可被 Spring 唯一匹配。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class EndEventCcRepositoryAdapter implements EndEventCcRepository {

    private final EndEventCcMapper endEventCcMapper;

    @Override
    public List<EndEventCc> findByProcId(String procId) {
        List<EndEventCcPO> poList = endEventCcMapper.selectByProcId(procId);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(EndEventCcRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    private static EndEventCc toDomain(EndEventCcPO po) {
        if (po == null) {
            return null;
        }
        return EndEventCc.builder()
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