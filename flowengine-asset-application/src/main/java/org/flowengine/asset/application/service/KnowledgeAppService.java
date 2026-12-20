package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.F0OperationDTOs.FromWoDTO;
import org.flowengine.asset.application.dto.KnowledgeSaveDTO;
import org.flowengine.asset.application.vo.KnowledgeVO;
import org.flowengine.asset.domain.enums.EventType;
import org.flowengine.asset.domain.model.entity.AssetInfo;
import org.flowengine.asset.domain.model.entity.AssetKnowledge;
import org.flowengine.asset.domain.model.entity.AssetKnowledgeUsage;
import org.flowengine.asset.domain.model.query.KnowledgeQuery;
import org.flowengine.asset.domain.model.repository.AssetKnowledgeRepository;
import org.flowengine.asset.domain.model.repository.AssetKnowledgeUsageRepository;
import org.flowengine.asset.domain.service.F0Policies;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * F0-7 故障知识库编排。为什么引用计数与推荐分离：推荐只读按故障码检索，
 * 引用计数在工单采纳方案时递增并留引用流水，二者职责不同，便于统计与追溯。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class KnowledgeAppService {

    private final AssetKnowledgeRepository knowledgeRepository;
    private final AssetKnowledgeUsageRepository usageRepository;
    private final AssetLogWriter logWriter;
    private final M2EventWriter eventWriter;

    public PageResult<KnowledgeVO> page(AssetContext ctx, int pageNum, int pageSize, KnowledgeQuery query) {
        return F0Page.map(knowledgeRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                F0Assembler::knowledge);
    }

    public KnowledgeVO detail(AssetContext ctx, String id) {
        return F0Assembler.knowledge(require(ctx, id));
    }

    public KnowledgeVO update(AssetContext ctx, String id, KnowledgeSaveDTO dto) {
        AssetKnowledge knowledge = require(ctx, id);
        Map<String, Object> before = fields(knowledge);
        applyFields(knowledge, dto);
        knowledge.setUpdateBy(ctx.userId());
        knowledge.setUpdateTime(LocalDateTime.now());
        AssetKnowledge saved = knowledgeRepository.save(knowledge);
        logWriter.audit(ctx, "fe_asset_knowledge_base", saved.getId(), "EDIT", before, fields(saved));
        return F0Assembler.knowledge(saved);
    }

    /** 从工单转入知识：关单时把典型处理沉淀成条目，记录来源工单号。 */
    public KnowledgeVO fromWorkOrder(AssetContext ctx, FromWoDTO dto) {
        F0Policies.assertKnowledgeText("标题", dto.title());
        F0Policies.assertKnowledgeText("处理措施", dto.solution());
        AssetKnowledge knowledge = new AssetKnowledge();
        knowledge.setTenantId(ctx.tenantId());
        knowledge.setCode(M2EventWriter.nextNo("KB"));
        knowledge.setTitle(dto.title());
        knowledge.setFaultCode(dto.faultCode());
        knowledge.setFaultDesc(dto.faultDesc());
        knowledge.setCategory(dto.category());
        knowledge.setCause(dto.cause());
        knowledge.setSolution(dto.solution());
        knowledge.setSpareParts(dto.spareParts());
        knowledge.setLaborMinutes(dto.laborMinutes() == null ? null : Integer.valueOf(dto.laborMinutes()));
        knowledge.setScore(dto.score() == null ? BigDecimal.ZERO : new BigDecimal(dto.score()));
        knowledge.setRefCount(0);
        knowledge.setStatus(F0Policies.KB_ACTIVE);
        knowledge.setSourceWoNo(dto.woNo());
        knowledge.setRemark("来源工单：" + dto.woNo());
        knowledge.setCreateBy(ctx.userId());
        knowledge.setCreateTime(LocalDateTime.now());
        AssetKnowledge saved = knowledgeRepository.save(knowledge);
        logWriter.audit(ctx, "fe_asset_knowledge_base", saved.getId(), "FROM_WO", Map.of(),
                Map.of("code", saved.getCode(), "sourceWoNo", saved.getSourceWoNo()));
        return F0Assembler.knowledge(saved);
    }

    /** 按故障码推荐：仓储已按引用数+评分降序，只返回生效条目。 */
    public List<KnowledgeVO> recommend(AssetContext ctx, String faultCode, int limit) {
        int size = Math.max(1, Math.min(limit <= 0 ? 10 : limit, 100));
        return knowledgeRepository.findRecommended(ctx.tenantId(), faultCode, size).stream()
                .map(F0Assembler::knowledge).toList();
    }

    /** 采纳方案：引用计数 +1，写引用流水与事件，避免重复引用同一工单同一知识。 */
    public KnowledgeVO reference(AssetContext ctx, String knowledgeId, String woNo) {
        AssetKnowledge knowledge = require(ctx, knowledgeId);
        boolean duplicated = usageRepository.findByKnowledgeId(ctx.tenantId(), knowledge.getId()).stream()
                .anyMatch(u -> woNo != null && woNo.equals(u.getWoNo()));
        if (duplicated) {
            throw new ServiceException("[ASSET_009] 该工单已引用过此知识");
        }
        AssetKnowledgeUsage usage = new AssetKnowledgeUsage();
        usage.setTenantId(ctx.tenantId());
        usage.setKnowledgeId(knowledge.getId());
        usage.setKnowledgeCode(knowledge.getCode());
        usage.setWoNo(woNo);
        usage.setFaultCode(knowledge.getFaultCode());
        usage.setUsedBy(ctx.userId());
        usage.setHelpfulFlag("1");
        usage.setCreateBy(ctx.userId());
        usage.setCreateTime(LocalDateTime.now());
        usageRepository.save(usage);
        Map<String, Object> before = Map.of("refCount", knowledge.getRefCount() == null ? 0 : knowledge.getRefCount());
        knowledge.setRefCount((knowledge.getRefCount() == null ? 0 : knowledge.getRefCount()) + 1);
        knowledge.setUpdateBy(ctx.userId());
        knowledge.setUpdateTime(LocalDateTime.now());
        AssetKnowledge saved = knowledgeRepository.save(knowledge);
        logWriter.audit(ctx, "fe_asset_knowledge_base", saved.getId(), "REFERENCE", before,
                Map.of("refCount", saved.getRefCount()));
        AssetInfo stub = new AssetInfo();
        stub.setId(null);
        stub.setTenantId(ctx.tenantId());
        eventWriter.write(ctx, stub, EventType.KNOWLEDGE_REFERENCED.code(), null,
                knowledge.getCode(), null, woNo, "知识引用：" + knowledge.getTitle());
        return F0Assembler.knowledge(saved);
    }

    private AssetKnowledge require(AssetContext ctx, String id) {
        return knowledgeRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 知识条目不存在"));
    }

    private void applyFields(AssetKnowledge k, KnowledgeSaveDTO dto) {
        if (dto.title() != null) k.setTitle(dto.title());
        if (dto.faultCode() != null) k.setFaultCode(dto.faultCode());
        if (dto.faultDesc() != null) k.setFaultDesc(dto.faultDesc());
        if (dto.category() != null) k.setCategory(dto.category());
        if (dto.cause() != null) k.setCause(dto.cause());
        if (dto.solution() != null) k.setSolution(dto.solution());
        if (dto.spareParts() != null) k.setSpareParts(dto.spareParts());
        if (dto.laborMinutes() != null) k.setLaborMinutes(Integer.valueOf(dto.laborMinutes()));
        if (dto.score() != null) k.setScore(new BigDecimal(dto.score()));
        if (dto.sourceWoNo() != null) k.setSourceWoNo(dto.sourceWoNo());
        if (dto.remark() != null) k.setRemark(dto.remark());
    }

    private Map<String, Object> fields(AssetKnowledge k) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("code", k.getCode());
        fields.put("title", k.getTitle());
        fields.put("faultCode", k.getFaultCode());
        fields.put("refCount", k.getRefCount());
        fields.put("status", k.getStatus());
        return fields;
    }
}
