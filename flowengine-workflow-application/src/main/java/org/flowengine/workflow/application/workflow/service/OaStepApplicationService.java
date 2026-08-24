package org.flowengine.workflow.application.workflow.service;

import cn.hutool.core.bean.BeanUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.step.dto.OaStepSaveRequest;
import org.flowengine.workflow.application.step.dto.OaVStepDTO;
import org.flowengine.workflow.application.step.dto.OaVStepSaveRequest;
import org.flowengine.workflow.infrastructure.workflow.mapper.OaStepMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.OaVStepMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.OaStepPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.OaVStepPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * OA步骤应用服务 - 提供OA流程步骤功能
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class OaStepApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(OaStepApplicationService.class);

    private final OaStepMapper oaStepMapper;
    private final OaVStepMapper oaVStepMapper;

    /**
     * 获取OA步骤
     */
    public List<Map<String, Object>> getOaSteps(String modelid) {
        log.info("获取OA步骤: modelid={}", modelid);
        List<OaStepPO> steps = oaStepMapper.selectByModelId(modelid);
        List<Map<String, Object>> result = new ArrayList<>();
        for (OaStepPO step : steps) {
            if (step.getDelFlag() == null || step.getDelFlag() == 0) {
                result.add(convertStepToMap(step));
            }
        }
        return result;
    }

    /**
     * 保存OA步骤
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveOaStep(Map<String, Object> data) {
        log.info("保存OA步骤: {}", data);

        String modelid = (String) data.get("modelid");
        String stepid = (String) data.get("stepid");
        String name = (String) data.get("name");
        Integer ordnum = data.get("ordnum") != null ? ((Number) data.get("ordnum")).intValue() : null;
        Integer vstepid = data.get("vstepid") != null ? ((Number) data.get("vstepid")).intValue() : null;

        // 检查是否存在
        OaStepPO existing = null;
        if (data.get("id") != null) {
            Long id = ((Number) data.get("id")).longValue();
            existing = oaStepMapper.selectById(id);
        }

        if (existing != null) {
            // 更新
            oaStepMapper.updateOaStep(existing.getId(), modelid, stepid, name, ordnum, vstepid);
        } else {
            // 新增
            oaStepMapper.insertOaStep(modelid, stepid, name, ordnum, vstepid);
        }
    }

    /**
     * 批量保存OA步骤
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveOaSteps(String procId, List<Map<String, Object>> steps) {
        log.info("批量保存OA步骤: procId={}, count={}", procId, steps.size());

        // 先删除原有步骤
        List<OaStepPO> existingSteps = oaStepMapper.selectByModelId(procId);
        for (OaStepPO step : existingSteps) {
            oaStepMapper.deleteById(step.getId());
        }

        // 批量插入新步骤
        for (Map<String, Object> step : steps) {
            saveOaStep(step);
        }
    }

    /**
     * 获取OA视图步骤
     */
    public List<Map<String, Object>> getOaVSteps(String modelid) {
        log.info("获取OA视图步骤: modelid={}", modelid);
        List<OaVStepPO> steps = oaVStepMapper.selectByModelId(modelid);
        List<Map<String, Object>> result = new ArrayList<>();
        for (OaVStepPO step : steps) {
            if (step.getDelFlag() == null || step.getDelFlag() == 0) {
                result.add(convertVStepToMap(step));
            }
        }
        return result;
    }

    /**
     * 获取OA视图步骤（别名方法，兼容小写v）
     */
    public List<Map<String, Object>> getOavSteps(String modelid) {
        return getOaVSteps(modelid);
    }

    /**
     * 保存OA视图步骤
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveOaVStep(Map<String, Object> data) {
        saveOavStep(data);
    }

    /**
     * 保存OA视图步骤
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveOavStep(Map<String, Object> data) {
        log.info("保存OA视图步骤: {}", data);

        String modelid = (String) data.get("modelid");
        String stepid = (String) data.get("stepid");
        Integer vstepid = data.get("vstepid") != null ? ((Number) data.get("vstepid")).intValue() : null;
        String vstepname = (String) data.get("vstepname");
        String type = (String) data.get("type");
        String conditionExpr = (String) data.get("conditionExpr");
        String assignType = (String) data.get("assignType");
        String assignValue = (String) data.get("assignValue");
        String stepConfig = data.get("stepConfig") != null ? data.get("stepConfig").toString() : null;

        // 检查是否存在
        OaVStepPO existing = null;
        if (data.get("id") != null) {
            Long id = ((Number) data.get("id")).longValue();
            existing = oaVStepMapper.selectById(id);
        }

        if (existing != null) {
            // 更新
            oaVStepMapper.updateOaVStep(existing.getId(), vstepname, type, conditionExpr, assignType, assignValue, stepConfig);
        } else {
            // 新增
            oaVStepMapper.insertOaVStep(modelid, stepid, vstepid, vstepname, type, conditionExpr, assignType, assignValue, stepConfig);
        }
    }

    /**
     * 删除OA视图步骤
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteOavStep(String id) {
        log.info("删除OA视图步骤: id={}", id);
        try {
            Long stepId = Long.parseLong(id);
            OaVStepPO step = oaVStepMapper.selectById(stepId);
            if (step != null) {
                step.setDelFlag(1);
                step.setUpdateTime(LocalDateTime.now());
                oaVStepMapper.updateById(step);
            }
        } catch (NumberFormatException e) {
            // 如果不是数字ID，尝试按虚拟步骤ID删除
            Integer vstepid = Integer.parseInt(id);
            oaVStepMapper.deleteByVStepId(vstepid);
        }
    }

    /**
     * 获取OA步骤详情
     */
    public Map<String, Object> getOaStepDetail(String procId, String stepId) {
        log.info("获取OA步骤详情: procId={}, stepId={}", procId, stepId);
        Map<String, Object> detail = new HashMap<>();

        List<OaStepPO> steps = oaStepMapper.selectByModelId(procId);
        for (OaStepPO step : steps) {
            if ((step.getDelFlag() == null || step.getDelFlag() == 0)
                    && stepId.equals(step.getStepid())) {
                detail = convertStepToMap(step);
                break;
            }
        }

        // 获取虚拟步骤
        List<Map<String, Object>> vSteps = new ArrayList<>();
        List<OaVStepPO> vStepList = oaVStepMapper.selectByModelId(procId);
        for (OaVStepPO vStep : vStepList) {
            if ((vStep.getDelFlag() == null || vStep.getDelFlag() == 0)
                    && stepId.equals(vStep.getStepid())) {
                vSteps.add(convertVStepToMap(vStep));
            }
        }
        detail.put("vSteps", vSteps);

        return detail;
    }

    private Map<String, Object> convertStepToMap(OaStepPO step) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", step.getId());
        map.put("modelid", step.getModelid());
        map.put("stepid", step.getStepid());
        map.put("name", step.getName());
        map.put("ordnum", step.getOrdnum());
        map.put("vstepid", step.getVstepid());
        map.put("createTime", step.getCreateTime());
        map.put("updateTime", step.getUpdateTime());
        return map;
    }

    private Map<String, Object> convertVStepToMap(OaVStepPO step) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", step.getId());
        map.put("modelid", step.getModelid());
        map.put("stepid", step.getStepid());
        map.put("vstepid", step.getVstepid());
        map.put("vstepname", step.getVstepname());
        map.put("type", step.getType());
        map.put("conditionExpr", step.getConditionExpr());
        map.put("assignType", step.getAssignType());
        map.put("assignValue", step.getAssignValue());
        map.put("stepConfig", step.getStepConfig());
        map.put("createTime", step.getCreateTime());
        map.put("updateTime", step.getUpdateTime());
        return map;
    }
}
