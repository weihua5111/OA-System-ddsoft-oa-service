package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 流程实例信息仓储适配器（DDD Infrastructure 层）
 * 通过 InstInfoMapper 操作 fe_wf_inst_info 表
 *
 * @author 陈伟华
 * @date 2026-09-04
 * @update 2026-09-05 扩展业务字段查询方法实现
 */
@Component
@RequiredArgsConstructor
public class InstInfoRepositoryAdapter implements InstInfoRepository {

    private final InstInfoMapper instInfoMapper;

    @Override
    public Optional<InstInfo> findByInstId(String instId) {
        if (instId == null || instId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(toDomain(instInfoMapper.selectByInstId(instId)));
    }

    /**
     * 按一组 instId 批量查询，委托给 {@link InstInfoMapper#selectByInstIds(List)}。
     * <p>
     * <b>过滤条件逐字保留</b>：本方法不自加任何 WHERE 条件，删除可见性完全由 Mapper 侧
     * {@code AND (del_flag = 0 OR del_flag IS NULL)} 决定，与 {@link #findByInstId(String)}
     * 走同一套口径；IN 项在 Mapper 里走 {@code #{id}} 预编译占位符。
     * <p>
     * <b>不分批</b>：分批由调用方完成（见 application 层 BatchQueryUtil），本方法只处理给定的一批。
     */
    @Override
    public List<InstInfo> findByInstIds(List<String> instIds) {
        if (instIds == null || instIds.isEmpty()) {
            return List.of();
        }
        List<InstInfoPO> poList = instInfoMapper.selectByInstIds(instIds);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public Optional<InstInfo> findByTaskid(String taskid) {
        if (taskid == null || taskid.isBlank()) {
            return Optional.empty();
        }
        InstInfoPO po = instInfoMapper.selectOne(
                Wrappers.<InstInfoPO>lambdaQuery()
                        .eq(InstInfoPO::getTaskid, taskid)
                        .last("LIMIT 1")
        );
        return Optional.ofNullable(toDomain(po));
    }

    @Override
    public List<InstInfo> findByProcKey(String procKey) {
        if (procKey == null || procKey.isBlank()) {
            return List.of();
        }
        List<InstInfoPO> poList = instInfoMapper.selectList(
                Wrappers.<InstInfoPO>lambdaQuery()
                        .eq(InstInfoPO::getProcKey, procKey)
        );
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public Optional<InstInfo> findByBusinessKey(String businessKey) {
        if (businessKey == null || businessKey.isBlank()) {
            return Optional.empty();
        }
        InstInfoPO po = instInfoMapper.selectOne(
                Wrappers.<InstInfoPO>lambdaQuery()
                        .eq(InstInfoPO::getBusinessKey, businessKey)
                        .last("LIMIT 1")
        );
        return Optional.ofNullable(toDomain(po));
    }

    @Override
    public List<InstInfo> findByFormId(String formId) {
        if (formId == null || formId.isBlank()) {
            return List.of();
        }
        List<InstInfoPO> poList = instInfoMapper.selectList(
                Wrappers.<InstInfoPO>lambdaQuery()
                        .eq(InstInfoPO::getFormId, formId)
        );
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public long countNotDeleted() {
        return instInfoMapper.selectCount(
                Wrappers.<InstInfoPO>lambdaQuery()
                        .eq(InstInfoPO::getDeleteStatus, 0)
        );
    }

    @Override
    public List<Map<String, Object>> countActiveByStarterGroupedByCategory(String userId) {
        // 由于该方法关联 fe_wf_process_definition 表，属于复杂查询
        // 当前阶段暂不实现，返回空列表
        // 如需实现，需要在 InstInfoMapper 中添加相应的 SQL 查询
        return List.of();
    }

    /**
     * 全局搜索：按关键词模糊搜索流程实例。
     * <p>
     * 20261013-A0-2：条件逐条等价于原 GlobalSearchApplicationService 里那段 Wrapper——
     * {@code eq(del_flag, 0) AND eq(delete_status, 0) AND (name LIKE kw OR sn LIKE kw OR proc_key LIKE kw)
     * ORDER BY create_time DESC LIMIT n}。
     * Wrapper 只能出现在 infrastructure：它要引用 {@code InstInfoPO::getName} 这类 PO 方法引用，
     * 而 PO 不允许越过基础设施层。
     */
    @Override
    public List<InstInfo> searchByKeyword(String keyword, int limit) {
        LambdaQueryWrapper<InstInfoPO> wrapper = new LambdaQueryWrapper<InstInfoPO>()
            .eq(InstInfoPO::getDelFlag, 0)
            .eq(InstInfoPO::getDeleteStatus, 0)
            .and(w -> w.like(InstInfoPO::getName, keyword)
                .or().like(InstInfoPO::getSn, keyword)
                .or().like(InstInfoPO::getProcKey, keyword))
            .orderByDesc(InstInfoPO::getCreateTime)
            .last("LIMIT " + limit);
        List<InstInfoPO> poList = instInfoMapper.selectList(wrapper);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::toSearchDomain)
                .collect(Collectors.toList());
    }

    /**
     * PO 转领域模型（搜索场景）——在 {@link #toDomain(InstInfoPO)} 之上补齐发起/更新时间。
     * <p>
     * 20261013-A0-2：全局搜索结果项要展示 start_time 与 update_time，而这两个字段此前只有
     * 搜索路径需要，故不改动既有 toDomain 的字段集合，只在这里补两个字段，避免影响其它调用方。
     */
    private InstInfo toSearchDomain(InstInfoPO po) {
        InstInfo domain = toDomain(po);
        if (domain == null) {
            return null;
        }
        domain.setStartime(po.getStartime());
        domain.setUpdateTime(po.getUpdateTime());
        return domain;
    }

    /**
     * PO 转领域模型
     * 
     * 开发时间：2026-09-05
     * 作者：chenweihua
     * 更新：添加业务字段映射（urgency/businessType/businessKey/formId/frmVer/taskid）
     * 说明：将 InstInfoPO 转换为 InstInfo 领域模型，包含所有业务字段
     */
    private InstInfo toDomain(InstInfoPO po) {
        if (po == null) {
            return null;
        }
        return InstInfo.builder()
                .id(po.getId())
                .instId(po.getInstId())
                .name(po.getName())
                .sn(po.getSn())
                .starter(po.getStarter())
                .status(po.getStatus())
                .deleteStatus(po.getDeleteStatus())
                .delFlag(po.getDelFlag())
                .procId(po.getProcId())
                .procKey(po.getProcKey())
                .modelid(po.getModelid())
                .currentStepId(po.getCurrentStepId())
                .currentStepName(po.getCurrentStepName())
                .createTime(po.getCreateTime())
                .urgency(po.getUrgency())
                .businessType(po.getBusinessType())
                .businessKey(po.getBusinessKey())
                .formId(po.getFormId())
                .frmVer(po.getFrmVer())
                .taskid(po.getTaskid())
                .procDefinitionDbId(po.getProcDefinitionDbId())
                .snapshotStepSettings(po.getSnapshotStepSettings())
                .snapshotFormConfig(po.getSnapshotFormConfig())
                .snapshotButtonConfig(po.getSnapshotButtonConfig())
                .snapshotParticipantRules(po.getSnapshotParticipantRules())
                .snapshotTimingRules(po.getSnapshotTimingRules())
                .snapshotGuideConfig(po.getSnapshotGuideConfig())
                .bpmnXmlSnapshot(po.getBpmnXmlSnapshot())
                .snapshotHash(po.getSnapshotHash())
                .build();
    }
}
