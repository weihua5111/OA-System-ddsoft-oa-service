package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.dto.ProcessSettingCreateDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessSettingQueryDTO;
import org.flowengine.workflow.application.workflow.vo.ProcSettingVO;
import org.flowengine.workflow.domain.model.definition.ProcSetting;
import org.flowengine.workflow.domain.repository.ProcSettingRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 流程设置应用服务 - 提供启动设置功能
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class ProcessSettingApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessSettingApplicationService.class);

    private final ProcSettingRepository procSettingRepository;

    /**
     * 创建设置
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(ProcessSettingCreateDTO dto, String userId) {
        log.info("创建设置: procDefKey={}, settingType={}, userId={}", dto.getProcDefKey(), dto.getSettingType(), userId);

        ProcSetting existed = procSettingRepository.findByProcDefKeyAndKey(dto.getProcDefKey(), dto.getSettingKey());
        if (existed != null) {
            throw new WorkflowBusinessException("设置项已存在，请勿重复创建");
        }

        ProcSetting po = ProcSetting.builder()
                .procDefKey(dto.getProcDefKey())
                .settingType(dto.getSettingType())
                .settingKey(dto.getSettingKey())
                .settingValue(dto.getSettingValue())
                .settingJson(dto.getSettingJson())
                .status(dto.getStatus() == null ? 1 : dto.getStatus())
                .remark(dto.getRemark())
                .createBy(userId)
                .updateBy(userId)
                .createTime(LocalDateTime.now())
                .updateTime(LocalDateTime.now())
                .delFlag(0)
                .build();
        ProcSetting saved = procSettingRepository.save(po);
        return saved.getId();
    }

    /**
     * 更新设置
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, ProcessSettingCreateDTO dto, String userId) {
        log.info("更新设置: id={}, userId={}", id, userId);

        ProcSetting existed = procSettingRepository.findById(id);
        if (existed == null || (existed.getDelFlag() != null && existed.getDelFlag() == 1)) {
            throw new WorkflowBusinessException("设置不存在");
        }

        // 兼容策略：允许更新流程键与设置键，但必须防止与其他记录冲突。
        ProcSetting duplicate = procSettingRepository.findByProcDefKeyAndKey(dto.getProcDefKey(), dto.getSettingKey());
        if (duplicate != null && !id.equals(duplicate.getId())) {
            throw new WorkflowBusinessException("设置项已存在，请勿重复保存");
        }

        existed.setProcDefKey(dto.getProcDefKey());
        existed.setSettingType(dto.getSettingType());
        existed.setSettingKey(dto.getSettingKey());
        existed.setSettingValue(dto.getSettingValue());
        existed.setSettingJson(dto.getSettingJson());
        if (dto.getStatus() != null) {
            existed.setStatus(dto.getStatus());
        }
        existed.setRemark(dto.getRemark());
        existed.setUpdateBy(userId);
        existed.setUpdateTime(LocalDateTime.now());
        procSettingRepository.update(existed);
    }

    /**
     * 根据ID获取设置
     */
    public ProcSettingVO getById(Long id) {
        log.info("获取设置详情: id={}", id);
        ProcSetting po = procSettingRepository.findById(id);
        if (po == null || (po.getDelFlag() != null && po.getDelFlag() == 1)) {
            return null;
        }
        return WorkflowPOConverter.INSTANCE.toProcSettingVOFromDomain(po);
    }

    /**
     * 分页查询设置列表
     */
    public List<ProcSettingVO> queryPage(ProcessSettingQueryDTO query) {
        log.info("分页查询设置: pageNum={}, pageSize={}", query.getPageNum(), query.getPageSize());

        int pageNum = query.getPageNum() == null || query.getPageNum() < 1 ? 1 : query.getPageNum();
        int pageSize = query.getPageSize() == null || query.getPageSize() < 1 ? 20 : Math.min(query.getPageSize(), 200);

        List<ProcSetting> records = procSettingRepository.queryPage(
                query.getId(), query.getProcDefKey(), query.getSettingType(), query.getSettingKey(),
                query.getStatus(), pageNum, pageSize);
        return WorkflowPOConverter.INSTANCE.toProcSettingVOListFromDomain(records);
    }

    /**
     * 根据流程定义Key获取所有设置
     */
    public List<ProcSettingVO> getByProcDefKey(String procDefKey) {
        log.info("根据流程获取设置: procDefKey={}", procDefKey);
        if (procDefKey == null || procDefKey.isBlank()) {
            throw new WorkflowBusinessException("流程定义Key不能为空");
        }
        return WorkflowPOConverter.INSTANCE.toProcSettingVOListFromDomain(
                procSettingRepository.findByProcDefKey(procDefKey));
    }

    /**
     * 根据流程定义Key和类型获取设置
     */
    public List<ProcSettingVO> getByProcDefKeyAndType(String procDefKey, String settingType) {
        log.info("根据流程和类型获取设置: procDefKey={}, settingType={}", procDefKey, settingType);
        if (procDefKey == null || procDefKey.isBlank()) {
            throw new WorkflowBusinessException("流程定义Key不能为空");
        }
        if (settingType == null || settingType.isBlank()) {
            throw new WorkflowBusinessException("设置类型不能为空");
        }
        return WorkflowPOConverter.INSTANCE.toProcSettingVOListFromDomain(
                procSettingRepository.findByProcDefKeyAndType(procDefKey, settingType));
    }

    /**
     * 切换状态
     */
    @Transactional(rollbackFor = Exception.class)
    public void toggleStatus(Long id, Integer status, String userId) {
        log.info("切换设置状态: id={}, status={}, userId={}", id, status, userId);
        if (status == null || (status != 0 && status != 1)) {
            throw new WorkflowBusinessException("状态参数非法");
        }
        ProcSetting existed = procSettingRepository.findById(id);
        if (existed == null || (existed.getDelFlag() != null && existed.getDelFlag() == 1)) {
            throw new WorkflowBusinessException("设置不存在");
        }
        int updated = procSettingRepository.updateStatus(id, status, userId);
        if (updated <= 0) {
            throw new WorkflowBusinessException("状态切换失败");
        }
    }

    /**
     * 删除设置
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id, String userId) {
        log.info("删除设置: id={}, userId={}", id, userId);
        ProcSetting existed = procSettingRepository.findById(id);
        if (existed == null || (existed.getDelFlag() != null && existed.getDelFlag() == 1)) {
            throw new WorkflowBusinessException("设置不存在");
        }

        // 这里采用逻辑删除以保持审计链路，与现有 del_flag 语义一致。
        existed.setDelFlag(1);
        existed.setUpdateBy(userId);
        existed.setUpdateTime(LocalDateTime.now());
        procSettingRepository.update(existed);
    }

    /**
     * 获取启动设置
     */
    public Map<String, Object> getBootSettings(String flowId) {
        log.info("获取启动设置: flowId={}", flowId);
        if (flowId == null || flowId.isBlank()) {
            throw new WorkflowBusinessException("流程ID不能为空");
        }

        List<ProcSetting> list = procSettingRepository.findByProcDefKeyAndType(flowId, "boot");
        Map<String, Object> result = new HashMap<>();
        result.put("flowId", flowId);
        result.put("settings", list.stream().map(item -> {
            Map<String, Object> one = new HashMap<>();
            one.put("id", item.getId());
            one.put("settingKey", item.getSettingKey());
            one.put("settingValue", item.getSettingValue());
            one.put("settingJson", item.getSettingJson());
            one.put("status", item.getStatus());
            return one;
        }).toList());
        return result;
    }

    /**
     * 保存启动设置
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveBootSettings(Map<String, Object> data) {
        Object flowIdObj = data == null ? null : data.get("flowId");
        String flowId = flowIdObj == null ? null : String.valueOf(flowIdObj);
        log.info("保存启动设置: flowId={}", flowId);
        if (flowId == null || flowId.isBlank()) {
            throw new WorkflowBusinessException("流程ID不能为空");
        }

        Object settingsObj = data.get("settings");
        if (!(settingsObj instanceof List<?> settingsList)) {
            throw new WorkflowBusinessException("启动设置数据格式错误");
        }

        // 对齐约束：先清后存，确保一次保存后配置集与前端提交集完全一致，避免残留脏配置。
        List<ProcSetting> existingBoot = procSettingRepository.findByProcDefKeyAndType(flowId, "boot");
        for (ProcSetting po : existingBoot) {
            po.setDelFlag(1);
            po.setUpdateTime(LocalDateTime.now());
            procSettingRepository.update(po);
        }

        for (Object raw : settingsList) {
            if (!(raw instanceof Map<?, ?> map)) {
                continue;
            }
            String settingKey = valueAsString(map.get("settingKey"));
            if (settingKey == null || settingKey.isBlank()) {
                continue;
            }

            ProcSetting po = ProcSetting.builder()
                    .procDefKey(flowId)
                    .settingType("boot")
                    .settingKey(settingKey)
                    .settingValue(valueAsString(map.get("settingValue")))
                    .settingJson(valueAsString(map.get("settingJson")))
                    .status(parseStatus(map.get("status")))
                    .delFlag(0)
                    .createTime(LocalDateTime.now())
                    .updateTime(LocalDateTime.now())
                    .build();
            procSettingRepository.save(po);
        }
    }

    private String valueAsString(Object val) {
        return val == null ? null : String.valueOf(val);
    }

    private Integer parseStatus(Object status) {
        if (status == null) {
            return 1;
        }
        try {
            int parsed = Integer.parseInt(String.valueOf(status));
            return (parsed == 0 || parsed == 1) ? parsed : 1;
        } catch (Exception ignore) {
            return 1;
        }
    }
}
