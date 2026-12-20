package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.F1OperationDTOs.ChangeRegisterDTO;
import org.flowengine.asset.application.dto.F1OperationDTOs.SlaEscalateDTO;
import org.flowengine.asset.application.dto.ItsCiRelationSaveDTO;
import org.flowengine.asset.application.dto.ItsSlaPolicySaveDTO;
import org.flowengine.asset.application.dto.ItsSlaRecordSaveDTO;
import org.flowengine.asset.application.vo.F1OperationVOs.ImpactAsset;
import org.flowengine.asset.application.vo.F1OperationVOs.ImpactLevel;
import org.flowengine.asset.application.vo.F1OperationVOs.ImpactVO;
import org.flowengine.asset.application.vo.ItsCiRelationVO;
import org.flowengine.asset.application.vo.ItsChangeImpactVO;
import org.flowengine.asset.application.vo.ItsSlaPolicyVO;
import org.flowengine.asset.application.vo.ItsSlaRecordVO;
import org.flowengine.asset.domain.enums.EventType;
import org.flowengine.asset.domain.model.entity.AssetInfo;
import org.flowengine.asset.domain.model.entity.AssetItsCiRelation;
import org.flowengine.asset.domain.model.entity.AssetItsChangeImpact;
import org.flowengine.asset.domain.model.entity.AssetItsSlaPolicy;
import org.flowengine.asset.domain.model.entity.AssetItsSlaRecord;
import org.flowengine.asset.domain.model.query.ItsChangeQuery;
import org.flowengine.asset.domain.model.query.ItsCiRelationQuery;
import org.flowengine.asset.domain.model.query.ItsSlaPolicyQuery;
import org.flowengine.asset.domain.model.query.ItsSlaRecordQuery;
import org.flowengine.asset.domain.model.repository.AssetInfoRepository;
import org.flowengine.asset.domain.model.repository.AssetItsCiRelationRepository;
import org.flowengine.asset.domain.model.repository.AssetItsChangeImpactRepository;
import org.flowengine.asset.domain.model.repository.AssetItsSlaPolicyRepository;
import org.flowengine.asset.domain.model.repository.AssetItsSlaRecordRepository;
import org.flowengine.asset.domain.service.F0Policies;
import org.flowengine.asset.domain.service.ItsmPolicy;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ITSM 赛道编排。为什么变更登记与分析同事务：影响资产集合随变更单一起落库，
 * 避免「变更已登记但影响未留痕」；资产名从台账回填，查不到时留空按 ID 渲染。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class ItsAppService {

    private final AssetItsSlaPolicyRepository policyRepository;
    private final AssetItsSlaRecordRepository recordRepository;
    private final AssetItsCiRelationRepository relationRepository;
    private final AssetItsChangeImpactRepository changeRepository;
    private final AssetInfoRepository assetInfoRepository;
    private final AssetLogWriter logWriter;

    // ---------- SLA 策略 ----------
    public PageResult<ItsSlaPolicyVO> slaPage(AssetContext ctx, int pageNum, int pageSize, ItsSlaPolicyQuery query) {
        return F0Page.map(policyRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                F1Assembler::itsSlaPolicy);
    }

    public ItsSlaPolicyVO slaCreate(AssetContext ctx, ItsSlaPolicySaveDTO dto) {
        if (dto.policyName() == null || dto.policyName().isBlank()) {
            throw new ServiceException("[ASSET_001] 策略名称不能为空");
        }
        if (policyRepository.findByName(ctx.tenantId(), dto.policyName()).isPresent()) {
            throw new ServiceException("[ASSET_009] 策略名称已存在");
        }
        AssetItsSlaPolicy policy = new AssetItsSlaPolicy();
        policy.setTenantId(ctx.tenantId());
        policy.setPolicyName(dto.policyName());
        policy.setPriority(dto.priority());
        policy.setSite(dto.site());
        policy.setBizLine(dto.bizLine());
        policy.setResponseMin(dto.responseMin());
        policy.setResolveMin(dto.resolveMin());
        policy.setEscalateMin(dto.escalateMin());
        policy.setEscalateTo(dto.escalateTo());
        policy.setStatus(dto.status() == null ? "ACTIVE" : dto.status());
        policy.setCreateBy(ctx.userId());
        policy.setCreateTime(LocalDateTime.now());
        AssetItsSlaPolicy saved = policyRepository.save(policy);
        logWriter.audit(ctx, "fe_asset_sla_policy", saved.getId(), "ADD", Map.of(), Map.of("policyName", saved.getPolicyName()));
        return F1Assembler.itsSlaPolicy(saved);
    }

    public ItsSlaPolicyVO slaUpdate(AssetContext ctx, String id, ItsSlaPolicySaveDTO dto) {
        AssetItsSlaPolicy policy = requirePolicy(ctx, id);
        policy.setPriority(dto.priority());
        policy.setSite(dto.site());
        policy.setBizLine(dto.bizLine());
        policy.setResponseMin(dto.responseMin());
        policy.setResolveMin(dto.resolveMin());
        policy.setEscalateMin(dto.escalateMin());
        policy.setEscalateTo(dto.escalateTo());
        policy.setStatus(dto.status());
        policy.setUpdateBy(ctx.userId());
        policy.setUpdateTime(LocalDateTime.now());
        AssetItsSlaPolicy saved = policyRepository.save(policy);
        logWriter.audit(ctx, "fe_asset_sla_policy", saved.getId(), "EDIT", Map.of(), Map.of("policyName", saved.getPolicyName()));
        return F1Assembler.itsSlaPolicy(saved);
    }

    public void slaRemove(AssetContext ctx, String id) {
        AssetItsSlaPolicy policy = requirePolicy(ctx, id);
        logWriter.audit(ctx, "fe_asset_sla_policy", policy.getId(), "REMOVE", Map.of(), Map.of());
        policy.setDelFlag("1");
        policy.setUpdateBy(ctx.userId());
        policy.setUpdateTime(LocalDateTime.now());
        policyRepository.save(policy);
    }

    // ---------- SLA 计时 ----------
    public PageResult<ItsSlaRecordVO> slaRecordPage(AssetContext ctx, int pageNum, int pageSize, ItsSlaRecordQuery query) {
        return F0Page.map(recordRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                F1Assembler::itsSlaRecord);
    }

    /** 启动计时：截止=开始+策略时限，超时与升级级别由领域规则即时计算。 */
    public ItsSlaRecordVO slaRecordStart(AssetContext ctx, ItsSlaRecordSaveDTO dto) {
        AssetItsSlaPolicy policy = requirePolicy(ctx, dto.policyId());
        LocalDateTime start = parseTime(dto.startTime()) == null ? LocalDateTime.now() : parseTime(dto.startTime());
        ItsmPolicy.SlaClock clock = ItsmPolicy.clock(start, nvl(policy.getResponseMin()), nvl(policy.getResolveMin()),
                nvl(policy.getEscalateMin()), null, null, start);
        AssetItsSlaRecord record = new AssetItsSlaRecord();
        record.setTenantId(ctx.tenantId());
        record.setBizType(dto.bizType());
        record.setBizId(dto.bizId());
        record.setPolicyId(policy.getId());
        record.setStartTime(start);
        record.setResponseDue(clock.responseDue());
        record.setResolveDue(clock.resolveDue());
        record.setBreachFlag(clock.breachFlag());
        record.setEscalateLevel(clock.escalateLevel());
        record.setStatus("RUNNING");
        record.setCreateBy(ctx.userId());
        record.setCreateTime(LocalDateTime.now());
        AssetItsSlaRecord saved = recordRepository.save(record);
        logWriter.audit(ctx, "fe_asset_sla_record", saved.getId(), "ADD", Map.of(), Map.of("bizId", saved.getBizId()));
        return F1Assembler.itsSlaRecord(saved);
    }

    /** 超时升级：以当前时间重算 clock，置升级级别与超时标记。 */
    public ItsSlaRecordVO slaRecordEscalate(AssetContext ctx, String id, SlaEscalateDTO dto) {
        AssetItsSlaRecord record = recordRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] SLA 计时记录不存在"));
        AssetItsSlaPolicy policy = requirePolicy(ctx, String.valueOf(record.getPolicyId()));
        LocalDateTime now = LocalDateTime.now();
        ItsmPolicy.SlaClock clock = ItsmPolicy.clock(record.getStartTime(), nvl(policy.getResponseMin()),
                nvl(policy.getResolveMin()), nvl(policy.getEscalateMin()), record.getRespondedAt(),
                record.getResolvedAt(), now);
        int level = dto.level() == null ? Math.max(clock.escalateLevel(), 1) : dto.level();
        record.setBreachFlag(clock.breachFlag());
        record.setEscalateLevel(level);
        if (clock.breachFlag() == 1) {
            record.setStatus("BREACHED");
        }
        record.setUpdateBy(ctx.userId());
        record.setUpdateTime(LocalDateTime.now());
        AssetItsSlaRecord saved = recordRepository.save(record);
        logWriter.audit(ctx, "fe_asset_sla_record", saved.getId(), EventType.SLA_ESCALATED.code(),
                Map.of(), Map.of("level", level, "remark", dto.remark() == null ? "" : dto.remark()));
        return F1Assembler.itsSlaRecord(saved);
    }

    public List<ItsSlaRecordVO> slaAlerts(AssetContext ctx) {
        return recordRepository.findRunning(ctx.tenantId()).stream()
                .map(F1Assembler::itsSlaRecord)
                .filter(vo -> vo.getBreachFlag() != null && vo.getBreachFlag() == 1)
                .toList();
    }

    // ---------- CMDB ----------
    public PageResult<ItsCiRelationVO> cmdbRelationPage(AssetContext ctx, int pageNum, int pageSize, ItsCiRelationQuery query) {
        return F0Page.map(relationRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                F1Assembler::itsCiRelation);
    }

    public ItsCiRelationVO cmdbRelationAdd(AssetContext ctx, ItsCiRelationSaveDTO dto) {
        AssetItsCiRelation relation = new AssetItsCiRelation();
        relation.setTenantId(ctx.tenantId());
        relation.setFromAssetId(AssetIds.parse(dto.fromAssetId()));
        relation.setToAssetId(AssetIds.parse(dto.toAssetId()));
        relation.setRelationType(dto.relationType() == null ? "DEPEND_ON" : dto.relationType());
        relation.setStatus(dto.status() == null ? "ACTIVE" : dto.status());
        relation.setCreateBy(ctx.userId());
        relation.setCreateTime(LocalDateTime.now());
        AssetItsCiRelation saved = relationRepository.save(relation);
        logWriter.audit(ctx, "fe_asset_ci_relation", saved.getId(), EventType.CMDB_RELATION_CHANGED.code(),
                Map.of(), Map.of("fromAssetId", dto.fromAssetId(), "toAssetId", dto.toAssetId()));
        return F1Assembler.itsCiRelation(saved);
    }

    public void cmdbRelationRemove(AssetContext ctx, String id) {
        AssetItsCiRelation relation = relationRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 依赖记录不存在"));
        logWriter.audit(ctx, "fe_asset_ci_relation", relation.getId(), EventType.CMDB_RELATION_CHANGED.code(),
                Map.of(), Map.of());
        relation.setDelFlag("1");
        relation.setUpdateBy(ctx.userId());
        relation.setUpdateTime(LocalDateTime.now());
        relationRepository.save(relation);
    }

    /** 影响分析：正向遍历 DEPEND_ON，按层级分组，资产名从台账回填。 */
    public ImpactVO cmdbImpact(AssetContext ctx, String assetId) {
        Long root = AssetIds.parse(assetId);
        ItsmPolicy.Impact impact = ItsmPolicy.impact(root, relationRepository.findAll(ctx.tenantId()));
        Map<Long, String> relationTypeByAsset = new LinkedHashMap<>();
        for (ItsmPolicy.PathNode node : impact.nodes()) {
            relationTypeByAsset.putIfAbsent(node.assetId(), node.relationType());
        }
        List<Long> ids = new ArrayList<>(relationTypeByAsset.keySet());
        Map<Long, AssetInfo> infos = assetInfoRepository.findByIds(ctx.tenantId(), ids).stream()
                .collect(java.util.stream.Collectors.toMap(AssetInfo::getId, a -> a, (a, b) -> a));

        ImpactVO vo = new ImpactVO();
        vo.setRootAssetId(assetId);
        List<ImpactLevel> levels = new ArrayList<>();
        for (Map.Entry<Integer, List<Long>> entry : impact.levels().entrySet()) {
            ImpactLevel level = new ImpactLevel();
            level.setLevel(entry.getKey());
            List<ImpactAsset> assets = new ArrayList<>();
            for (Long id : entry.getValue()) {
                ImpactAsset asset = new ImpactAsset();
                asset.setAssetId(String.valueOf(id));
                AssetInfo info = infos.get(id);
                asset.setAssetName(info == null ? null : info.getAssetName());
                asset.setRelationType(relationTypeByAsset.get(id));
                assets.add(asset);
            }
            level.setAssets(assets);
            levels.add(level);
        }
        levels.sort(java.util.Comparator.comparingInt(ImpactLevel::getLevel));
        vo.setLevels(levels);
        return vo;
    }

    // ---------- 变更登记 ----------
    public PageResult<ItsChangeImpactVO> changePage(AssetContext ctx, int pageNum, int pageSize, ItsChangeQuery query) {
        return F0Page.map(changeRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                F1Assembler::itsChangeImpact);
    }

    /** 登记变更：同事务分析影响资产并落库，避免变更与分析割裂。 */
    public ItsChangeImpactVO changeRegister(AssetContext ctx, ChangeRegisterDTO dto) {
        Long assetId = AssetIds.parse(dto.assetId());
        ItsmPolicy.Impact impact = ItsmPolicy.impact(assetId, relationRepository.findAll(ctx.tenantId()));
        List<Long> affected = new ArrayList<>();
        for (ItsmPolicy.PathNode node : impact.nodes()) {
            affected.add(node.assetId());
        }
        AssetItsChangeImpact change = new AssetItsChangeImpact();
        change.setTenantId(ctx.tenantId());
        change.setAssetId(assetId);
        change.setChangeDesc(dto.changeDesc());
        change.setImpactLevel(dto.impactLevel());
        change.setAffectedAssetIds(JsonUtils.toJsonString(affected));
        change.setStatus("DONE");
        change.setCreateBy(ctx.userId());
        change.setCreateTime(LocalDateTime.now());
        AssetItsChangeImpact saved = changeRepository.save(change);
        logWriter.audit(ctx, "fe_asset_change_impact", saved.getId(), EventType.CHANGE_REGISTERED.code(),
                Map.of(), Map.of("assetId", dto.assetId(), "affectedCount", affected.size()));
        return F1Assembler.itsChangeImpact(saved);
    }

    // ---------- 内部 ----------
    private AssetItsSlaPolicy requirePolicy(AssetContext ctx, String id) {
        return policyRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] SLA 策略不存在"));
    }

    private static int nvl(Integer value) {
        return value == null ? 0 : value;
    }

    private LocalDateTime parseTime(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDateTime.parse(value);
        } catch (Exception e) {
            throw new ServiceException("[ASSET_001] 时间格式应为 ISO-8601：" + value);
        }
    }
}
