package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.CodeRuleSaveDTO;
import org.flowengine.asset.application.dto.CodeSegmentDTO;
import org.flowengine.asset.application.vo.CodePreviewVO;
import org.flowengine.asset.application.vo.CodeRuleVO;
import org.flowengine.asset.domain.model.entity.CodeRule;
import org.flowengine.asset.domain.model.entity.CodeSegment;
import org.flowengine.asset.domain.model.entity.CodeSeq;
import org.flowengine.asset.domain.model.repository.CodeRuleRepository;
import org.flowengine.asset.domain.model.repository.CodeSeqRepository;
import org.flowengine.asset.domain.service.CodeRuleEngine;
import org.flowengine.asset.domain.service.CodeSeqPolicy;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.json.utils.JsonUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 编码规则编排。20261219-chenweihua：预览只调纯函数；生成走仓储原子预占，
 * 应用层不碰 synchronized，也不在事务里做长阻塞。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class CodeRuleAppService {

    private static final DateTimeFormatter YM = DateTimeFormatter.ofPattern("yyyyMM");

    private final CodeRuleRepository ruleRepository;
    private final CodeSeqRepository seqRepository;
    private final AssetLogWriter logWriter;

    public CodeRuleVO get(AssetContext ctx) {
        return ruleRepository.findAny(ctx.tenantId())
                .map(MasterDataAssembler::codeRule)
                .orElseGet(() -> defaultView());
    }

    public CodeRuleVO save(AssetContext ctx, CodeRuleSaveDTO dto) {
        if (dto.segments() == null || dto.segments().isEmpty()) {
            throw new ServiceException("[ASSET_001] 段序列不能为空");
        }
        List<CodeSegmentDTO> incoming = dto.segments();
        List<CodeSegment> segments = new ArrayList<>();
        for (CodeSegmentDTO item : incoming) {
            CodeSegment segment = new CodeSegment();
            segment.setType(item.type());
            segment.setValue(item.value());
            segment.setWidth(item.width());
            segment.setResetScope(item.resetScope());
            segment.setStart(item.start());
            segments.add(segment);
        }
        CodeRuleEngine.parse(JsonUtils.toJsonString(segments));
        String json = JsonUtils.toJsonString(incoming);
        CodeRule rule = ruleRepository.findAny(ctx.tenantId()).orElse(null);
        if (rule == null) {
            rule = new CodeRule();
            rule.setTenantId(ctx.tenantId());
            rule.setRuleCode("ASSET-DEFAULT");
            rule.setRuleName("资产编码规则");
            rule.setStatus("0");
            rule.setCreateBy(ctx.userId());
            rule.setCreateTime(LocalDateTime.now());
        } else {
            rule.setRevision(dto.revision());
            rule.setUpdateBy(ctx.userId());
            rule.setUpdateTime(LocalDateTime.now());
        }
        Map<String, Object> before = rule.getId() == null ? Map.of()
                : Map.of("segments", rule.getSegments());
        rule.setSegments(json);
        CodeRule saved = ruleRepository.save(rule);
        logWriter.audit(ctx, "fe_asset_code_rule", saved.getId(), "SAVE", before, Map.of("segments", json));
        return MasterDataAssembler.codeRule(saved);
    }

    public CodePreviewVO preview(AssetContext ctx) {
        String segments = ruleRepository.findAny(ctx.tenantId())
                .map(CodeRule::getSegments).orElse(CodeRuleEngine.DEFAULT_SEGMENTS);
        CodePreviewVO vo = new CodePreviewVO();
        vo.setPreviewCode(CodeRuleEngine.preview(segments, "CATEGORY", "ORG", "LOCATION", LocalDate.now()));
        vo.setNote("预览不占号");
        return vo;
    }

    /** 内部建卡调用入口：M1 不对外暴露建卡端点，但号段逻辑必须有唯一实现 */
    public String nextCode(AssetContext ctx, String categoryCode, String orgCode, String locationCode) {
        CodeRule rule = ruleRepository.findAny(ctx.tenantId())
                .orElseThrow(() -> new ServiceException("[ASSET_002] 编码规则未配置"));
        List<CodeSegment> segments = CodeRuleEngine.parse(rule.getSegments());
        long seq = CodeSeqPolicy.firstSeq(segments);
        int width = segments.stream()
                .filter(s -> "seq".equals(s.getType()))
                .mapToInt(s -> s.getWidth() == null ? 6 : s.getWidth())
                .findFirst().orElse(6);
        long maxValue = CodeSeqPolicy.maxValue(width);
        CodeSeqPolicy.assertNotExhausted(seq, maxValue);
        String scopeKey = CodeRuleEngine.scopeKey(
                rule.getId() == null ? 0L : rule.getId(), segments,
                categoryCode, orgCode, locationCode, LocalDate.now());
        CodeSeq seed = new CodeSeq();
        seed.setTenantId(ctx.tenantId());
        seed.setScopeKey(scopeKey);
        seed.setRuleId(rule.getId());
        seed.setYm(LocalDate.now().format(YM));
        seed.setCurrent(seq - 1);
        seed.setMaxValue(maxValue);
        seed.setDelFlag("0");
        long value = seqRepository.nextValue(seed);
        CodeSeqPolicy.assertNotExhausted(value, maxValue);
        return CodeRuleEngine.render(segments, categoryCode, orgCode, locationCode, value, LocalDate.now());
    }

    private CodeRuleVO defaultView() {
        CodeRuleVO vo = new CodeRuleVO();
        vo.setSegments(CodeRuleEngine.parse(CodeRuleEngine.DEFAULT_SEGMENTS));
        vo.setRevision(0);
        return vo;
    }
}
