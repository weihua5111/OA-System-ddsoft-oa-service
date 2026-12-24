package org.flowengine.workai.application.service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workai.application.support.AiContext;
import org.flowengine.workai.application.support.AiJson;
import org.flowengine.workai.domain.model.ai.AiModels.Prompt;
import org.flowengine.workai.domain.model.ai.AiModels.PromptVersion;
import org.flowengine.workai.domain.port.AiContentRepository;
import org.flowengine.workai.domain.service.AiRules;
import org.springframework.stereotype.Service;

/** 提示词库：模板 CRUD，变量由 {{占位符}} 自动识别。 */
@Service
public class AiPromptAppService {

    private final AiContentRepository repo;

    public AiPromptAppService(AiContentRepository repo) {
        this.repo = repo;
    }

    public List<Map<String, Object>> list(AiContext ctx) {
        return repo.listPrompts(ctx.tenantId()).stream().map(AiPromptAppService::view).toList();
    }

    public Map<String, Object> save(AiContext ctx, Long id, Map<String, Object> body) {
        String tenant = ctx.tenantId();
        Prompt old = id == null ? null : require(tenant, id);
        String name = AiJson.trimStr(body, "name");
        if (name.isEmpty() && old != null) {
            name = old.name();
        }
        if (name.isEmpty() || name.length() > 80) {
            throw new ServiceException("[AI_PROMPT_001] 提示词名称不能为空且不超过 80 字");
        }
        String content = AiJson.str(body, "content", old == null ? "" : old.content());
        if (content.isBlank()) {
            throw new ServiceException("[AI_PROMPT_002] 提示词内容不能为空");
        }
        if (content.length() > 12000) {
            throw new ServiceException("[AI_PROMPT_003] 提示词内容不能超过 12000 字");
        }
        String category = AiJson.str(body, "category", old == null ? "" : old.category()).trim();
        if (category.isEmpty()) {
            category = "通用";
        }
        String description = AiJson.str(body, "description", old == null ? "" : old.description());
        String tags = AiJson.str(body, "tags", old == null ? "" : old.tags());
        Prompt p = new Prompt(id, AiRules.truncate(name, 80), AiRules.truncate(category, 32),
                AiRules.truncate(description, 500), content, AiRules.extractPlaceholders(content),
                AiRules.truncate(tags, 200), old == null ? 0 : old.currentVersion(), LocalDateTime.now());
        Prompt saved = old == null ? repo.insertPrompt(tenant, ctx.userId(), p)
                : (repo.updatePrompt(tenant, ctx.userId(), p) > 0 ? p : null);
        if (saved == null) {
            throw new ServiceException("[AI_PROMPT_004] 提示词不存在或已删除");
        }
        return view(repo.findPrompt(tenant, saved.id()));
    }

    public void delete(AiContext ctx, Long id) {
        if (repo.deletePrompt(ctx.tenantId(), id, ctx.userId()) == 0) {
            throw new ServiceException("[AI_PROMPT_004] 提示词不存在或已删除");
        }
    }

    /** 发布版本：保存当前内容为不可变版本快照并标记为当前版本。 */
    public Map<String, Object> publish(AiContext ctx, Long id, String note) {
        String tenant = ctx.tenantId();
        Prompt p = require(tenant, id);
        int versionNo = repo.nextPromptVersionNo(tenant, id);
        repo.insertPromptVersion(tenant, ctx.userId(), new PromptVersion(null, id, versionNo, p.content(),
                p.variables(), p.tags(), AiRules.truncate(note == null ? "" : note.trim(), 200), null));
        repo.updatePromptCurrentVersion(tenant, ctx.userId(), id, versionNo);
        return view(require(tenant, id));
    }

    public List<Map<String, Object>> versions(AiContext ctx, Long id) {
        require(ctx.tenantId(), id);
        return repo.listPromptVersions(ctx.tenantId(), id).stream().map(AiPromptAppService::versionView).toList();
    }

    /** 回滚到指定版本：内容覆盖当前草稿，并恢复该版本为当前版本。 */
    public Map<String, Object> rollback(AiContext ctx, Long id, int versionNo) {
        String tenant = ctx.tenantId();
        Prompt old = require(tenant, id);
        PromptVersion v = repo.findPromptVersion(tenant, id, versionNo);
        if (v == null) {
            throw new ServiceException("[AI_PROMPT_005] 提示词版本不存在");
        }
        Prompt restored = new Prompt(id, old.name(), old.category(), old.description(), v.content(), v.variables(),
                v.tags(), versionNo, LocalDateTime.now());
        if (repo.updatePrompt(tenant, ctx.userId(), restored) == 0) {
            throw new ServiceException("[AI_PROMPT_004] 提示词不存在或已删除");
        }
        repo.updatePromptCurrentVersion(tenant, ctx.userId(), id, versionNo);
        return view(require(tenant, id));
    }

    /** 供智能体引用：解析指定版本内容；versionNo<=0 时取当前已发布版本。 */
    public String resolveContent(String tenant, Long promptId, int versionNo) {
        if (promptId == null) {
            return null;
        }
        Prompt p = require(tenant, promptId);
        int target = versionNo > 0 ? versionNo : p.currentVersion();
        if (target <= 0) {
            throw new ServiceException("[AI_PROMPT_006] 所选提示词尚未发布版本，请先发布版本");
        }
        PromptVersion v = repo.findPromptVersion(tenant, promptId, target);
        if (v == null) {
            throw new ServiceException("[AI_PROMPT_005] 提示词版本不存在：" + target);
        }
        return v.content();
    }

    private Prompt require(String tenant, Long id) {
        Prompt p = repo.findPrompt(tenant, id);
        if (p == null) {
            throw new ServiceException("[AI_PROMPT_004] 提示词不存在或已删除");
        }
        return p;
    }

    static Map<String, Object> view(Prompt p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(p.id()));
        m.put("name", p.name());
        m.put("category", p.category());
        m.put("description", p.description());
        m.put("content", p.content());
        m.put("variables", p.variables());
        m.put("tags", p.tags());
        m.put("currentVersion", p.currentVersion());
        m.put("updateTime", p.updateTime());
        return m;
    }

    static Map<String, Object> versionView(PromptVersion v) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(v.id() == null ? "" : v.id()));
        m.put("promptId", String.valueOf(v.promptId()));
        m.put("versionNo", v.versionNo());
        m.put("content", v.content());
        m.put("variables", v.variables());
        m.put("tags", v.tags());
        m.put("changeNote", v.changeNote());
        m.put("createTime", v.createTime());
        return m;
    }
}