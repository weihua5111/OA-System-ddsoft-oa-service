package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.SerialNumber;
import org.flowengine.workflow.domain.repository.SerialNumberRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.SerialNumberMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.SerialNumberPO;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * 编号配置仓储适配器实现（DDD Infrastructure 层）
 * 通过 SerialNumberMapper 操作 fe_wf_serial_number 表。
 * <p>
 * 20261013-A0-2 架构整改：application 层不再穿透 Mapper/PO。
 * <p>
 * <b>薄委托</b>：本类只做 PO ↔ 领域模型互转。过滤条件 {@code (del_flag = 0 OR del_flag IS NULL)}、
 * {@code LIMIT 1}、排序全部留在 Mapper 里，避免同一条过滤口径出现两份实现后各自漂移。
 * <p>
 * 刻意不加 {@code @Primary}：本仓存在 CQRS 多实现并存的历史设计，端口注入靠类型消歧，
 * 不在适配器层替上游做选择。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class SerialNumberRepositoryAdapter implements SerialNumberRepository {

    private final SerialNumberMapper serialNumberMapper;

    @Override
    public SerialNumber insert(SerialNumber serialNumber) {
        SerialNumberPO po = convertToPO(serialNumber);
        // 20261013-A0-2 MP 的 ASSIGN_ID 会把生成的主键回填到 po 上，随后转回领域模型带回 id
        serialNumberMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public Optional<SerialNumber> findById(Long id) {
        return Optional.ofNullable(convertToDomain(serialNumberMapper.selectById(id)));
    }

    @Override
    public Optional<SerialNumber> findByDefinitionId(String definitionId) {
        return Optional.ofNullable(convertToDomain(serialNumberMapper.selectByDefinitionId(definitionId)));
    }

    @Override
    public int updateById(SerialNumber serialNumber) {
        return serialNumberMapper.updateById(convertToPO(serialNumber));
    }

    /**
     * 20261013-A0-2 乐观锁 CAS 原样透传：参数顺序（configId, oldValue, newValue）与影响行数语义
     * 一字不改。SQL 里的 {@code COALESCE(current_sequence, 0) = #{oldValue}} 是并发正确性的一部分，
     * 绝不允许在适配器里改写成读-改-写。
     */
    @Override
    public int updateSequenceWithOptimisticLock(Long configId, Long expectedValue, Long newValue) {
        return serialNumberMapper.updateSequenceWithOptimisticLock(configId, expectedValue, newValue);
    }

    /**
     * PO 转领域模型（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private SerialNumber convertToDomain(SerialNumberPO po) {
        if (po == null) {
            return null;
        }
        return SerialNumber.builder()
                .id(po.getId())
                .definitionId(po.getDefinitionId())
                .prefix(po.getPrefix())
                .formatType(po.getFormatType())
                .dateFormat(po.getDateFormat())
                .sequenceLength(po.getSequenceLength())
                .numberTemplate(po.getNumberTemplate())
                .currentSequence(po.getCurrentSequence())
                .startValue(po.getStartValue())
                .step(po.getStep())
                .maxValue(po.getMaxValue())
                .isEnabled(po.getIsEnabled())
                .resetType(po.getResetType())
                .workNameExpression(po.getWorkNameExpression())
                .delFlag(po.getDelFlag())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .remark(po.getRemark())
                .config(po.getConfig())
                .build();
    }

    /**
     * 领域模型转 PO（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private SerialNumberPO convertToPO(SerialNumber serialNumber) {
        if (serialNumber == null) {
            return null;
        }
        SerialNumberPO po = new SerialNumberPO();
        po.setId(serialNumber.getId());
        po.setDefinitionId(serialNumber.getDefinitionId());
        po.setPrefix(serialNumber.getPrefix());
        po.setFormatType(serialNumber.getFormatType());
        po.setDateFormat(serialNumber.getDateFormat());
        po.setSequenceLength(serialNumber.getSequenceLength());
        po.setNumberTemplate(serialNumber.getNumberTemplate());
        po.setCurrentSequence(serialNumber.getCurrentSequence());
        po.setStartValue(serialNumber.getStartValue());
        po.setStep(serialNumber.getStep());
        po.setMaxValue(serialNumber.getMaxValue());
        po.setIsEnabled(serialNumber.getIsEnabled());
        po.setResetType(serialNumber.getResetType());
        po.setWorkNameExpression(serialNumber.getWorkNameExpression());
        po.setDelFlag(serialNumber.getDelFlag());
        po.setCreateBy(serialNumber.getCreateBy());
        po.setCreateTime(serialNumber.getCreateTime());
        po.setUpdateBy(serialNumber.getUpdateBy());
        po.setUpdateTime(serialNumber.getUpdateTime());
        po.setRemark(serialNumber.getRemark());
        po.setConfig(serialNumber.getConfig());
        return po;
    }
}
