package org.flowengine.workflow.application.definition;

import cn.hutool.core.lang.Snowflake;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.infrastructure.workflow.mapper.SerialNumberMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.SerialNumberRecordMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.SerialNumberPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.SerialNumberRecordPO;
import org.flowengine.workflow.application.definition.dto.SerialNumberDTO;
import org.flowengine.workflow.application.definition.dto.SerialNumberSaveRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 编号配置应用服务
 * 支持高性能并发流水号生成
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class SerialNumberApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(SerialNumberApplicationService.class);

    private final SerialNumberMapper serialNumberMapper;
    private final SerialNumberRecordMapper serialNumberRecordMapper;
    private final Snowflake snowflake = new Snowflake(1, 1);

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter MONTH_FORMATTER = DateTimeFormatter.ofPattern("yyyyMM");
    private static final DateTimeFormatter YEAR_FORMATTER = DateTimeFormatter.ofPattern("yyyy");

    /**
     * 获取流程编号配置
     *
     * @param definitionId 流程定义ID
     * @return 编号配置DTO
     */
    public SerialNumberDTO getSerialNumberConfig(String definitionId) {
        log.info("查询流程编号配置: definitionId={}", definitionId);
        SerialNumberPO po = serialNumberMapper.selectByDefinitionId(definitionId);
        return convertToDTO(po);
    }

    /**
     * 保存流程编号配置
     *
     * @param request 保存请求
     * @param userId  用户ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveSerialNumberConfig(SerialNumberSaveRequest request, Long userId) {
        log.info("保存流程编号配置: definitionId={}, userId={}", request.getDefinitionId(), userId);
        SerialNumberPO existingPO = serialNumberMapper.selectByDefinitionId(request.getDefinitionId());

        if (existingPO != null) {
            existingPO.setConfig(request.getConfig());
            existingPO.setUpdateTime(LocalDateTime.now());
            serialNumberMapper.updateById(existingPO);
            log.info("更新编号配置成功: id={}", existingPO.getId());
        } else {
            SerialNumberPO po = new SerialNumberPO();
            po.setId(snowflake.nextId());
            po.setDefinitionId(request.getDefinitionId());
            po.setConfig(request.getConfig());
            po.setDelFlag(0);
            po.setCreateTime(LocalDateTime.now());
            po.setUpdateTime(LocalDateTime.now());
            serialNumberMapper.insert(po);
            log.info("新增编号配置成功: id={}", po.getId());
        }
    }

    /**
     * 生成流水号（并发安全）
     *
     * @param definitionId 流程定义ID
     * @param instId       流程实例ID
     * @return 生成的流水号
     */
    @Transactional(rollbackFor = Exception.class)
    public String generateSerialNumber(String definitionId, String instId) {
        log.info("生成流水号: definitionId={}, instId={}", definitionId, instId);
        SerialNumberPO config = serialNumberMapper.selectByDefinitionId(definitionId);
        if (config == null) {
            log.warn("编号配置不存在，使用默认格式: definitionId={}", definitionId);
            return generateDefaultNumber(instId);
        }

        String number = buildSerialNumber(config, instId);
        log.info("生成流水号成功: {}", number);
        return number;
    }

    /**
     * 获取下一个序号（支持并发）
     * 使用乐观锁+重试机制保证并发安全
     *
     * @param configId 配置ID
     * @return 下一个序号值
     */
    public Long getNextSequence(Long configId) {
        return nextSequence(selectConfigOrThrow(configId));
    }

    /**
     * 基于已持有的配置取下一个序号，省掉一次按主键回查。
     * <p>
     * CAS 失败说明别人抢先把序号推进了，此时必须重新读最新值再试，
     * 所以重试路径上仍要回查 —— 只有第一次能省。
     * </p>
     */
    private Long nextSequence(SerialNumberPO config) {
        int maxRetries = 3;
        for (int i = 0; i < maxRetries; i++) {
            if (i > 0) {
                // 第一次之后必须重读：库里的值已经被别的线程改过
                config = selectConfigOrThrow(config.getId());
            }
            // current_sequence 首次使用前是 NULL，按 0 起算，与 mapper 里的 COALESCE 保持一致
            Long current = config.getCurrentSequence() != null ? config.getCurrentSequence() : 0L;
            Long nextSeq = current + 1;

            int updated = serialNumberMapper.updateSequenceWithOptimisticLock(config.getId(), current, nextSeq);
            if (updated > 0) {
                return nextSeq;
            }
            log.warn("乐观锁更新失败，重试第{}次: configId={}", i + 1, config.getId());
        }
        throw new IllegalStateException("获取序号失败，已达最大重试次数");
    }

    private SerialNumberPO selectConfigOrThrow(Long configId) {
        SerialNumberPO config = serialNumberMapper.selectById(configId);
        if (config == null) {
            throw new IllegalStateException("编号配置不存在: " + configId);
        }
        return config;
    }

    /**
     * 根据重置类型获取或创建记录
     *
     * @param definitionId 流程定义ID
     * @param resetType    重置类型: DAILY-每天, MONTHLY-每月, YEARLY-每年, NEVER-永不
     * @return 记录PO
     */
    @Transactional(rollbackFor = Exception.class)
    public SerialNumberRecordPO getOrCreateRecord(String definitionId, String resetType) {
        LocalDate today = LocalDate.now();
        String periodKey = getPeriodKey(today, resetType);

        SerialNumberRecordPO record = serialNumberRecordMapper.selectByDefinitionIdAndPeriod(definitionId, periodKey);
        if (record == null) {
            record = new SerialNumberRecordPO();
            record.setId(snowflake.nextId());
            record.setDefinitionId(definitionId);
            record.setPeriodKey(periodKey);
            record.setCurrentValue(0L);
            record.setCreateTime(LocalDateTime.now());
            record.setUpdateTime(LocalDateTime.now());
            record.setDelFlag(0);
            serialNumberRecordMapper.insert(record);
            log.info("创建编号记录: definitionId={}, periodKey={}", definitionId, periodKey);
        }
        return record;
    }

    /**
     * 递增序号（带分布式锁）
     *
     * @param definitionId 流程定义ID
     * @param resetType    重置类型
     * @return 递增后的值
     */
    @Transactional(rollbackFor = Exception.class)
    public Long incrementAndGet(String definitionId, String resetType) {
        SerialNumberRecordPO record = getOrCreateRecord(definitionId, resetType);
        Long nextValue = record.getCurrentValue() + 1;
        record.setCurrentValue(nextValue);
        record.setUpdateTime(LocalDateTime.now());
        serialNumberRecordMapper.updateById(record);
        return nextValue;
    }

    private String buildSerialNumber(SerialNumberPO config, String instId) {
        StringBuilder sb = new StringBuilder();

        if (config.getPrefix() != null && !config.getPrefix().isEmpty()) {
            sb.append(config.getPrefix());
        }

        if ("DATE".equals(config.getFormatType())) {
            sb.append(LocalDate.now().format(DATE_FORMATTER));
        } else if ("MONTH".equals(config.getFormatType())) {
            sb.append(LocalDate.now().format(MONTH_FORMATTER));
        } else if ("YEAR".equals(config.getFormatType())) {
            sb.append(LocalDate.now().format(YEAR_FORMATTER));
        }

        // 直接复用 generateSerialNumber 已查到的 config，避免按主键再查一遍同一行
        Long sequence = nextSequence(config);
        int length = config.getSequenceLength() != null ? config.getSequenceLength() : 6;
        sb.append(String.format("%0" + length + "d", sequence));

        if (config.getNumberTemplate() != null && !config.getNumberTemplate().isEmpty()) {
            return config.getNumberTemplate()
                    .replace("{PREFIX}", config.getPrefix() != null ? config.getPrefix() : "")
                    .replace("{DATE}", LocalDate.now().format(DATE_FORMATTER))
                    .replace("{SEQ}", String.format("%0" + length + "d", sequence));
        }

        return sb.toString();
    }

    private String generateDefaultNumber(String instId) {
        return "WF" + LocalDate.now().format(DATE_FORMATTER) + "-" + instId;
    }

    private String getPeriodKey(LocalDate date, String resetType) {
        return switch (resetType) {
            case "DAILY" -> date.format(DATE_FORMATTER);
            case "MONTHLY" -> date.format(MONTH_FORMATTER);
            case "YEARLY" -> date.format(YEAR_FORMATTER);
            default -> "GLOBAL";
        };
    }

    private SerialNumberDTO convertToDTO(SerialNumberPO po) {
        if (po == null) {
            return null;
        }
        SerialNumberDTO dto = new SerialNumberDTO();
        dto.setId(po.getId());
        dto.setDefinitionId(po.getDefinitionId());
        dto.setPrefix(po.getPrefix());
        dto.setFormatType(po.getFormatType());
        dto.setSequenceLength(po.getSequenceLength());
        dto.setCurrentSequence(po.getCurrentSequence());
        dto.setNumberTemplate(po.getNumberTemplate());
        if (po.getCreateTime() != null) {
            dto.setCreateTime(po.getCreateTime().toString());
        }
        if (po.getUpdateTime() != null) {
            dto.setUpdateTime(po.getUpdateTime().toString());
        }
        return dto;
    }
}
