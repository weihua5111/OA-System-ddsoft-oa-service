package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.studio.mapper.StudioAiProviderMapper;
import org.flowengine.infrastructure.studio.persistence.StudioAiProviderPO;
import org.flowengine.infrastructure.studio.persistence.converter.StudioAiProviderConverter;
import org.flowengine.studio.domain.ai.AiProviderConfig;
import org.flowengine.studio.domain.ai.AiProviderConfigRepository;
import org.flowengine.studio.domain.ai.AiProviderType;
import org.flowengine.studio.domain.model.entity.StudioAiProvider;
import org.flowengine.studio.infrastructure.ai.StudioAiSecretEncryptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * AI 配置仓储：环境变量默认值 + 数据库覆盖。
 * <p>
 * 同 id 以数据库为准；环境变量项仅在库中无同类型启用项时作为兜底启用。
 * 开发日期：2026-09-24
 * 作者：chenweihua
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class AiProviderConfigRepositoryImpl implements AiProviderConfigRepository {

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";
    private static final String ENABLED = "1";
    private static final String DISABLED = "0";

    private final StudioAiProviderMapper studioAiProviderMapper;
    private final StudioAiSecretEncryptor secretEncryptor;

    @Value("${studio.ai.openai.enabled:false}")
    private boolean envOpenAiEnabled;

    @Value("${studio.ai.openai.name:OpenAI Compatible}")
    private String envOpenAiName;

    @Value("${studio.ai.openai.base-url:}")
    private String envOpenAiBaseUrl;

    @Value("${studio.ai.openai.model:gpt-4o-mini}")
    private String envOpenAiModel;

    @Value("${studio.ai.openai.api-key:}")
    private String envOpenAiApiKey;

    @Value("${studio.ai.openai.timeout-seconds:60}")
    private int envOpenAiTimeout;

    @Value("${studio.ai.openai.max-output-tokens:4096}")
    private int envOpenAiMaxTokens;

    @Value("${studio.ai.openai.max-concurrent:2}")
    private int envOpenAiConcurrent;

    @Value("${studio.ai.anthropic.enabled:false}")
    private boolean envAnthropicEnabled;

    @Value("${studio.ai.anthropic.name:Anthropic Claude}")
    private String envAnthropicName;

    @Value("${studio.ai.anthropic.base-url:}")
    private String envAnthropicBaseUrl;

    @Value("${studio.ai.anthropic.model:claude-3-5-sonnet-latest}")
    private String envAnthropicModel;

    @Value("${studio.ai.anthropic.api-key:}")
    private String envAnthropicApiKey;

    @Value("${studio.ai.anthropic.timeout-seconds:60}")
    private int envAnthropicTimeout;

    @Value("${studio.ai.anthropic.max-output-tokens:4096}")
    private int envAnthropicMaxTokens;

    @Value("${studio.ai.anthropic.max-concurrent:2}")
    private int envAnthropicConcurrent;

    @Override
    public List<AiProviderConfig> findEnabled(String tenantId) {
        return findAll(tenantId).stream().filter(AiProviderConfig::enabled).toList();
    }

    @Override
    public List<AiProviderConfig> findAll(String tenantId) {
        String tid = normalizeTenant(tenantId);
        List<StudioAiProvider> rows = StudioAiProviderConverter.toDomainList(studioAiProviderMapper.selectList(new LambdaQueryWrapper<StudioAiProviderPO>()
                .eq(StudioAiProviderPO::getTenantId, tid)
                .eq(StudioAiProviderPO::getDelFlag, NOT_DELETED)
                .orderByAsc(StudioAiProviderPO::getSortNo)
                .orderByAsc(StudioAiProviderPO::getId)));

        Map<String, AiProviderConfig> merged = new LinkedHashMap<>();
        for (AiProviderConfig env : envDefaults()) {
            merged.put(env.id(), env);
        }
        for (StudioAiProvider row : rows) {
            AiProviderConfig config = toConfig(row);
            merged.put(config.id(), config);
        }
        return merged.values().stream()
                .sorted(Comparator.comparing((AiProviderConfig c) -> !c.enabled())
                        .thenComparing(AiProviderConfig::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Override
    public Optional<AiProviderConfig> findById(String tenantId, String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        if (id.startsWith("env:")) {
            return envDefaults().stream().filter(c -> c.id().equals(id)).findFirst();
        }
        Long longId = parseId(id);
        if (longId == null) {
            return Optional.empty();
        }
        StudioAiProvider row = StudioAiProviderConverter.toDomain(studioAiProviderMapper.selectOne(new LambdaQueryWrapper<StudioAiProviderPO>()
                .eq(StudioAiProviderPO::getId, longId)
                .eq(StudioAiProviderPO::getTenantId, normalizeTenant(tenantId))
                .eq(StudioAiProviderPO::getDelFlag, NOT_DELETED)));
        return Optional.ofNullable(row).map(this::toConfig);
    }

    @Override
    public AiProviderConfig save(String tenantId, AiProviderConfig config, boolean replaceApiKey, String operator) {
        if (config.id() != null && config.id().startsWith("env:")) {
            throw new IllegalArgumentException("环境变量默认配置不可直接覆盖，请新增数据库配置");
        }
        String tid = normalizeTenant(tenantId);
        LocalDateTime now = LocalDateTime.now();
        Long longId = parseId(config.id());
        if (longId == null) {
            StudioAiProvider entity = new StudioAiProvider()
                    .setTenantId(tid)
                    .setName(config.name().trim())
                    .setProviderType(config.type().name())
                    .setBaseUrl(blankToNull(config.baseUrl()))
                    .setModel(config.model().trim())
                    .setApiKeyCipher(secretEncryptor.encrypt(config.apiKey()))
                    .setEnabled(config.enabled() ? ENABLED : DISABLED)
                    .setTimeoutSeconds(config.timeoutSeconds())
                    .setMaxOutputTokens(config.maxOutputTokens())
                    .setMaxConcurrent(config.maxConcurrent())
                    .setSortNo(0)
                    .setRevision(0)
                    .setCreateBy(operator)
                    .setCreateTime(now)
                    .setUpdateBy(operator)
                    .setUpdateTime(now)
                    .setDelFlag(NOT_DELETED);
            StudioAiProviderPO po = StudioAiProviderConverter.toPO(entity);
            studioAiProviderMapper.insert(po);
            // 雪花 ID 由 MP 在 PO 侧生成，回写域实体后 toConfig 口径与直插实体一致
            entity.setId(po.getId());
            return toConfig(entity);
        }

        StudioAiProvider existing = StudioAiProviderConverter.toDomain(studioAiProviderMapper.selectOne(new LambdaQueryWrapper<StudioAiProviderPO>()
                .eq(StudioAiProviderPO::getId, longId)
                .eq(StudioAiProviderPO::getTenantId, tid)
                .eq(StudioAiProviderPO::getDelFlag, NOT_DELETED)));
        if (existing == null) {
            throw new IllegalArgumentException("AI 配置不存在");
        }
        LambdaUpdateWrapper<StudioAiProviderPO> wrapper = new LambdaUpdateWrapper<StudioAiProviderPO>()
                .eq(StudioAiProviderPO::getId, longId)
                .eq(StudioAiProviderPO::getTenantId, tid)
                .eq(StudioAiProviderPO::getDelFlag, NOT_DELETED)
                .set(StudioAiProviderPO::getName, config.name().trim())
                .set(StudioAiProviderPO::getProviderType, config.type().name())
                .set(StudioAiProviderPO::getBaseUrl, blankToNull(config.baseUrl()))
                .set(StudioAiProviderPO::getModel, config.model().trim())
                .set(StudioAiProviderPO::getEnabled, config.enabled() ? ENABLED : DISABLED)
                .set(StudioAiProviderPO::getTimeoutSeconds, config.timeoutSeconds())
                .set(StudioAiProviderPO::getMaxOutputTokens, config.maxOutputTokens())
                .set(StudioAiProviderPO::getMaxConcurrent, config.maxConcurrent())
                .set(StudioAiProviderPO::getUpdateBy, operator)
                .set(StudioAiProviderPO::getUpdateTime, now)
                .set(StudioAiProviderPO::getRevision, (existing.getRevision() == null ? 0 : existing.getRevision()) + 1);
        if (replaceApiKey) {
            wrapper.set(StudioAiProviderPO::getApiKeyCipher, secretEncryptor.encrypt(config.apiKey()));
        }
        int rows = studioAiProviderMapper.update(null, wrapper);
        if (rows <= 0) {
            throw new IllegalStateException("AI 配置更新失败");
        }
        return findById(tid, String.valueOf(longId)).orElseThrow();
    }

    @Override
    public void delete(String tenantId, String id) {
        Long longId = parseId(id);
        if (longId == null) {
            throw new IllegalArgumentException("环境变量默认配置不可删除");
        }
        studioAiProviderMapper.update(null, new LambdaUpdateWrapper<StudioAiProviderPO>()
                .eq(StudioAiProviderPO::getId, longId)
                .eq(StudioAiProviderPO::getTenantId, normalizeTenant(tenantId))
                .eq(StudioAiProviderPO::getDelFlag, NOT_DELETED)
                .set(StudioAiProviderPO::getDelFlag, DELETED)
                .set(StudioAiProviderPO::getUpdateTime, LocalDateTime.now()));
    }

    @Override
    public AiProviderConfig setEnabled(String tenantId, String id, boolean enabled, String operator) {
        Long longId = parseId(id);
        if (longId == null) {
            throw new IllegalArgumentException("环境变量默认配置请通过配置文件切换启用状态");
        }
        int rows = studioAiProviderMapper.update(null, new LambdaUpdateWrapper<StudioAiProviderPO>()
                .eq(StudioAiProviderPO::getId, longId)
                .eq(StudioAiProviderPO::getTenantId, normalizeTenant(tenantId))
                .eq(StudioAiProviderPO::getDelFlag, NOT_DELETED)
                .set(StudioAiProviderPO::getEnabled, enabled ? ENABLED : DISABLED)
                .set(StudioAiProviderPO::getUpdateBy, operator)
                .set(StudioAiProviderPO::getUpdateTime, LocalDateTime.now()));
        if (rows <= 0) {
            throw new IllegalArgumentException("AI 配置不存在");
        }
        return findById(tenantId, id).orElseThrow();
    }

    private List<AiProviderConfig> envDefaults() {
        List<AiProviderConfig> list = new ArrayList<>(2);
        list.add(new AiProviderConfig(
                "env:openai",
                envOpenAiName,
                AiProviderType.OPENAI_COMPATIBLE,
                envOpenAiBaseUrl,
                envOpenAiModel,
                envOpenAiApiKey == null ? "" : envOpenAiApiKey,
                envOpenAiEnabled,
                clamp(envOpenAiTimeout, 5, 300, 60),
                clamp(envOpenAiMaxTokens, 128, 32768, 4096),
                clamp(envOpenAiConcurrent, 1, 32, 2)
        ));
        list.add(new AiProviderConfig(
                "env:anthropic",
                envAnthropicName,
                AiProviderType.ANTHROPIC,
                envAnthropicBaseUrl,
                envAnthropicModel,
                envAnthropicApiKey == null ? "" : envAnthropicApiKey,
                envAnthropicEnabled,
                clamp(envAnthropicTimeout, 5, 300, 60),
                clamp(envAnthropicMaxTokens, 128, 32768, 4096),
                clamp(envAnthropicConcurrent, 1, 32, 2)
        ));
        return list;
    }

    private AiProviderConfig toConfig(StudioAiProvider row) {
        return new AiProviderConfig(
                String.valueOf(row.getId()),
                row.getName(),
                AiProviderType.valueOf(row.getProviderType().trim().toUpperCase(Locale.ROOT)),
                row.getBaseUrl() == null ? "" : row.getBaseUrl(),
                row.getModel(),
                secretEncryptor.decrypt(row.getApiKeyCipher()),
                ENABLED.equals(row.getEnabled()),
                row.getTimeoutSeconds() == null ? 60 : row.getTimeoutSeconds(),
                row.getMaxOutputTokens() == null ? 4096 : row.getMaxOutputTokens(),
                row.getMaxConcurrent() == null ? 2 : row.getMaxConcurrent()
        );
    }

    private static String normalizeTenant(String tenantId) {
        return tenantId == null || tenantId.isBlank() ? "000000" : tenantId.trim();
    }

    private static Long parseId(String id) {
        if (id == null || id.isBlank() || id.startsWith("env:")) {
            return null;
        }
        try {
            return Long.parseLong(id.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static int clamp(int value, int min, int max, int fallback) {
        if (value < min || value > max) {
            return fallback;
        }
        return value;
    }
}
