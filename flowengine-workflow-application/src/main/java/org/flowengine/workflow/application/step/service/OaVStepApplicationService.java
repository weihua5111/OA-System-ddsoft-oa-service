package org.flowengine.workflow.application.step.service;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.step.dto.OaVStepDTO;
import org.flowengine.workflow.application.step.dto.OaVStepSaveRequest;
import org.flowengine.workflow.infrastructure.workflow.mapper.OaVStepMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.OaVStepPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * OA虚拟步骤应用服务
 * <p>
 * 提供OA虚拟步骤的完整CRUD操作
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class OaVStepApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(OaVStepApplicationService.class);

    private final OaVStepMapper oaVStepMapper;

    /**
     * 根据模型ID查询虚拟步骤列表
     * @param modelid 模型ID
     * @return 虚拟步骤DTO列表
     */
    @Transactional(readOnly = true)
    public List<OaVStepDTO> getByModelId(String modelid) {
        log.info("查询模型虚拟步骤: modelid={}", modelid);
        List<OaVStepPO> list = oaVStepMapper.selectByModelId(modelid);
        return convertToDTOList(list);
    }

    /**
     * 获取OA步骤版本列表
     * @param modelid 模型ID
     * @return OA步骤版本列表
     */
    public List<Map<String, Object>> getOavSteps(String modelid) {
        log.info("获取OA步骤版本列表: modelid={}", modelid);
        List<OaVStepPO> list = oaVStepMapper.selectByModelId(modelid);
        List<Map<String, Object>> result = new ArrayList<>();
        for (OaVStepPO po : list) {
            if (po.getDelFlag() == null || po.getDelFlag() == 0) {
                result.add(convertToMap(po));
            }
        }
        return result;
    }

    /**
     * 获取OA步骤版本列表（兼容大写V）
     * @param modelid 模型ID
     * @return OA步骤版本列表
     */
    public List<Map<String, Object>> getOaVSteps(String modelid) {
        return getOavSteps(modelid);
    }

    /**
     * 将PO转换为Map
     */
    private Map<String, Object> convertToMap(OaVStepPO po) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", po.getId());
        map.put("modelid", po.getModelid());
        map.put("stepid", po.getStepid());
        map.put("vstepid", po.getVstepid());
        map.put("vstepname", po.getVstepname());
        map.put("type", po.getType());
        map.put("conditionExpr", po.getConditionExpr());
        map.put("assignType", po.getAssignType());
        map.put("assignValue", po.getAssignValue());
        map.put("stepConfig", po.getStepConfig());
        map.put("createTime", po.getCreateTime());
        map.put("updateTime", po.getUpdateTime());
        return map;
    }

    /**
     * 根据ID查询虚拟步骤
     * @param id 主键ID
     * @return 虚拟步骤DTO
     */
    @Transactional(readOnly = true)
    public OaVStepDTO getById(Long id) {
        log.info("查询虚拟步骤: id={}", id);
        OaVStepPO po = oaVStepMapper.selectById(id);
        return po != null ? convertToDTO(po) : null;
    }

    /**
     * 保存虚拟步骤
     * @param request 保存请求
     * @return 新增的ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(OaVStepSaveRequest request) {
        log.info("保存虚拟步骤: modelid={}, stepid={}, vstepid={}",
                request.getModelid(), request.getStepid(), request.getVstepid());

        // 检查是否已存在
        if (request.getId() != null) {
            return update(request) ? request.getId() : null;
        }

        int result = oaVStepMapper.insertOaVStep(
                request.getModelid(),
                request.getStepid(),
                request.getVstepid(),
                request.getVstepname(),
                request.getType(),
                request.getConditionExpr(),
                request.getAssignType(),
                request.getAssignValue(),
                request.getStepConfig()
        );

        if (result > 0) {
            // 查询刚刚插入的记录获取ID
            List<OaVStepPO> list = oaVStepMapper.selectByModelId(request.getModelid());
            if (list != null && !list.isEmpty()) {
                return list.stream()
                        .filter(po -> po.getStepid().equals(request.getStepid())
                                && po.getVstepid().equals(request.getVstepid()))
                        .findFirst()
                        .map(OaVStepPO::getId)
                        .orElse(null);
            }
        }
        return null;
    }

    /**
     * 更新虚拟步骤
     * @param request 更新请求
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean update(OaVStepSaveRequest request) {
        if (request.getId() == null) {
            log.warn("更新虚拟步骤失败: id不能为空");
            return false;
        }

        log.info("更新虚拟步骤: id={}", request.getId());

        int result = oaVStepMapper.updateOaVStep(
                request.getId(),
                request.getVstepname(),
                request.getType(),
                request.getConditionExpr(),
                request.getAssignType(),
                request.getAssignValue(),
                request.getStepConfig()
        );

        return result > 0;
    }

    /**
     * 删除虚拟步骤（伪删除）
     * @param id 主键ID
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        log.info("删除虚拟步骤: id={}", id);
        int result = oaVStepMapper.deleteById(id);
        return result > 0;
    }

    /**
     * 根据虚拟步骤ID删除
     * @param vstepid 虚拟步骤ID
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteByVStepId(Integer vstepid) {
        log.info("根据虚拟步骤ID删除: vstepid={}", vstepid);
        int result = oaVStepMapper.deleteByVStepId(vstepid);
        return result > 0;
    }

    /**
     * 批量保存虚拟步骤
     * @param modelid 模型ID
     * @param stepid  步骤ID
     * @param vsteps  虚拟步骤列表
     * @return 保存数量
     */
    @Transactional(rollbackFor = Exception.class)
    public int batchSave(String modelid, String stepid, List<OaVStepSaveRequest> vsteps) {
        log.info("批量保存虚拟步骤: modelid={}, stepid={}, count={}", modelid, stepid, vsteps.size());

        int count = 0;
        for (OaVStepSaveRequest request : vsteps) {
            if (save(request) != null) {
                count++;
            }
        }
        return count;
    }

    /**
     * 复制虚拟步骤到新的步骤
     * @param sourceStepid 源步骤ID
     * @param targetStepid 目标步骤ID
     * @param targetModelid 目标模型ID
     * @return 复制数量
     */
    @Transactional(rollbackFor = Exception.class)
    public int copyToStep(String sourceStepid, String targetStepid, String targetModelid) {
        log.info("复制虚拟步骤: sourceStepid={}, targetStepid={}, targetModelid={}",
                sourceStepid, targetStepid, targetModelid);

        // 查询源步骤的所有虚拟步骤
        List<OaVStepPO> sourceList = oaVStepMapper.selectByModelId(targetModelid).stream()
                .filter(po -> po.getStepid().equals(sourceStepid))
                .collect(Collectors.toList());

        int count = 0;
        for (OaVStepPO source : sourceList) {
            OaVStepSaveRequest request = new OaVStepSaveRequest(
                    null,
                    targetModelid,
                    targetStepid,
                    source.getVstepid(),
                    source.getVstepname(),
                    source.getType(),
                    source.getConditionExpr(),
                    source.getAssignType(),
                    source.getAssignValue(),
                    source.getStepConfig()
            );
            if (save(request) != null) {
                count++;
            }
        }
        return count;
    }

    /**
     * 将PO转换为DTO
     */
    private OaVStepDTO convertToDTO(OaVStepPO po) {
        return new OaVStepDTO(
                po.getId(),
                po.getModelid(),
                po.getStepid(),
                po.getVstepid(),
                po.getVstepname(),
                po.getType(),
                po.getConditionExpr(),
                po.getAssignType(),
                po.getAssignValue(),
                po.getStepConfig(),
                po.getCreateTime(),
                po.getUpdateTime()
        );
    }

    /**
     * 将PO列表转换为DTO列表
     */
    private List<OaVStepDTO> convertToDTOList(List<OaVStepPO> list) {
        if (list == null || list.isEmpty()) {
            return new ArrayList<>();
        }
        return list.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }
}
