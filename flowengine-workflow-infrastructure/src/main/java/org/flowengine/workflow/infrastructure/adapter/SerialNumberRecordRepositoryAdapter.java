package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.SerialNumberRecord;
import org.flowengine.workflow.domain.repository.SerialNumberRecordRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.SerialNumberRecordMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.SerialNumberRecordPO;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * 编号记录仓储适配器实现（DDD Infrastructure 层）
 * 通过 SerialNumberRecordMapper 操作 fe_wf_serial_record 表。
 * <p>
 * 20261013-A0-2 架构整改：application 层不再穿透 Mapper/PO。
 * <p>
 * <b>薄委托</b>：本类只做 PO ↔ 领域模型互转。过滤条件 {@code (del_flag = 0 OR del_flag IS NULL)}、
 * {@code LIMIT 1} 全部留在 Mapper 里，避免同一条过滤口径出现两份实现后各自漂移。
 * <p>
 * 刻意不加 {@code @Primary}：本仓存在 CQRS 多实现并存的历史设计，端口注入靠类型消歧，
 * 不在适配器层替上游做选择。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class SerialNumberRecordRepositoryAdapter implements SerialNumberRecordRepository {

    private final SerialNumberRecordMapper serialNumberRecordMapper;

    @Override
    public SerialNumberRecord insert(SerialNumberRecord serialNumberRecord) {
        SerialNumberRecordPO po = convertToPO(serialNumberRecord);
        // 20261013-A0-2 MP 的 ASSIGN_ID 会把生成的主键回填到 po 上，随后转回领域模型带回 id
        serialNumberRecordMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public Optional<SerialNumberRecord> findByDefinitionIdAndPeriod(String definitionId, String periodKey) {
        return Optional.ofNullable(convertToDomain(
                serialNumberRecordMapper.selectByDefinitionIdAndPeriod(definitionId, periodKey)));
    }

    @Override
    public int updateById(SerialNumberRecord serialNumberRecord) {
        return serialNumberRecordMapper.updateById(convertToPO(serialNumberRecord));
    }

    /**
     * PO 转领域模型（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private SerialNumberRecord convertToDomain(SerialNumberRecordPO po) {
        if (po == null) {
            return null;
        }
        return SerialNumberRecord.builder()
                .id(po.getId())
                .definitionId(po.getDefinitionId())
                .periodKey(po.getPeriodKey())
                .currentValue(po.getCurrentValue())
                .maxValue(po.getMaxValue())
                .delFlag(po.getDelFlag())
                .createTime(po.getCreateTime())
                .updateTime(po.getUpdateTime())
                .remark(po.getRemark())
                .build();
    }

    /**
     * 领域模型转 PO（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private SerialNumberRecordPO convertToPO(SerialNumberRecord serialNumberRecord) {
        if (serialNumberRecord == null) {
            return null;
        }
        SerialNumberRecordPO po = new SerialNumberRecordPO();
        po.setId(serialNumberRecord.getId());
        po.setDefinitionId(serialNumberRecord.getDefinitionId());
        po.setPeriodKey(serialNumberRecord.getPeriodKey());
        po.setCurrentValue(serialNumberRecord.getCurrentValue());
        po.setMaxValue(serialNumberRecord.getMaxValue());
        po.setDelFlag(serialNumberRecord.getDelFlag());
        po.setCreateTime(serialNumberRecord.getCreateTime());
        po.setUpdateTime(serialNumberRecord.getUpdateTime());
        po.setRemark(serialNumberRecord.getRemark());
        return po;
    }
}
