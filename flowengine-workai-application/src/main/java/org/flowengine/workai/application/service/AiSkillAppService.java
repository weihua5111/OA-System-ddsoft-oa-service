package org.flowengine.workai.application.service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workai.application.support.AiContext;
import org.flowengine.workai.application.support.AiJson;
import org.flowengine.workai.domain.model.ai.AiModels.Memory;
import org.flowengine.workai.domain.model.ai.AiModels.Skill;
import org.flowengine.workai.domain.port.AiContentRepository;
import org.flowengine.workai.domain.service.AiRules;
import org.springframework.stereotype.Service;

/** 技能中心（SKILL.md 解析托管）与员工个人长期记忆。 */
@Service
public class AiSkillAppService {

    private final AiContentRepository repo;

    public AiSkillAppService(AiContentRepository repo) {
        this.repo = repo;
    }

    // ---- 技能 ----
    public List<Map<String, Object>> skills(AiContext ctx) {
        return repo.listSkills(ctx.tenantId()).stream().map(AiSkillAppService::skillView).toList();
    }

    public Map<String, Object> saveSkill(AiContext ctx, Long id, Map<String, Object> body) {
        String tenant = ctx.tenantId();
        Skill old = id == null ? null : requireSkill(tenant, id);
        String name = AiJson.trimStr(body, "name");
        if (name.isEmpty() && old != null) {
            name = old.name();
        }
        if (name.isEmpty() || name.length() > 80) {
            throw new ServiceException("[AI_SKILL_001] 技能名称不能为空且不超过 80 字");
        }
        String content = AiJson.str(body, "content", old == null ? "" : old.content()).trim();
        if (content.isEmpty()) {
            throw new ServiceException("[AI_SKILL_002] 技能内容不能为空");
        }
        if (content.length() > 50000) {
            throw new ServiceException("[AI_SKILL_003] 技能内容不能超过 50000 字");
        }
        String description = AiJson.str(body, "description", old == null ? "" : old.description());
        String version = AiJson.str(body, "version", old == null ? "1.0.0" : old.version()).trim();
        if (version.isEmpty()) {
            version = "1.0.0";
        }
        String sourceFile = AiJson.str(body, "sourceFile", old == null ? "" : old.sourceFile());
        Skill s = new Skill(id, AiRules.truncate(name, 80), AiRules.truncate(description, 500), content,
                AiRules.truncate(version, 32),
                old == null || !"PUBLISHED".equals(old.status()) && !"PENDING_REVIEW".equals(old.status())
                        ? (old == null ? "DRAFT" : old.status()) : "DRAFT",
                AiRules.truncate(sourceFile, 200), "", LocalDateTime.now());
        Skill saved = old == null ? repo.insertSkill(tenant, ctx.userId(), s)
                : (repo.updateSkill(tenant, ctx.userId(), s) > 0 ? s : null);
        if (saved == null) {
            throw new ServiceException("[AI_SKILL_004] 技能不存在或已删除");
        }
        return skillView(repo.findSkill(tenant, saved.id()));
    }

    /** 上传 SKILL.md：解析 --- 包裹的 front matter（name/description/version），正文作为技能指令 */
    public Map<String, Object> uploadSkill(AiContext ctx, Map<String, Object> body) {
        String fileName = AiJson.trimStr(body, "fileName");
        String raw = AiJson.str(body, "content", "");
        if (raw.isBlank()) {
            throw new ServiceException("[AI_SKILL_005] 技能文件内容不能为空");
        }
        if (raw.length() > 60000) {
            throw new ServiceException("[AI_SKILL_006] 技能文件过大（上限约 60KB）");
        }
        String name = "";
        String description = "";
        String version = "1.0.0";
        String content = raw.trim();
        String text = raw.replace("\r\n", "\n");
        if (text.startsWith("---")) {
            int end = text.indexOf("\n---", 3);
            if (end > 0) {
                String head = text.substring(3, end);
                content = text.substring(end + 4).trim();
                for (String line : head.split("\n")) {
                    int idx = line.indexOf(':');
                    if (idx <= 0) {
                        continue;
                    }
                    String key = line.substring(0, idx).trim().toLowerCase();
                    String val = line.substring(idx + 1).trim().replaceAll("^[\"']|[\"']$", "");
                    if ("name".equals(key)) {
                        name = val;
                    } else if ("description".equals(key)) {
                        description = val;
                    } else if ("version".equals(key)) {
                        version = val;
                    }
                }
            }
        }
        if (content.isBlank()) {
            throw new ServiceException("[AI_SKILL_007] 技能文件缺少正文内容");
        }
        if (name.isBlank()) {
            name = fileName.replaceAll("(?i)\\.md$", "");
            int slash = name.lastIndexOf('/');
            if (slash >= 0) {
                name = name.substring(slash + 1);
            }
        }
        if (name.isBlank()) {
            name = "未命名技能";
        }
        String tenant = ctx.tenantId();
        Skill s = new Skill(null, AiRules.truncate(name, 80), AiRules.truncate(description, 500),
                AiRules.truncate(content, 50000), AiRules.truncate(version.isEmpty() ? "1.0.0" : version, 32), "DRAFT",
                AiRules.truncate(fileName.isEmpty() ? "SKILL.md" : fileName, 200), "", LocalDateTime.now());
        return skillView(repo.insertSkill(tenant, ctx.userId(), s));
    }

    /** 提交审核：草稿/已驳回 -> 待审核 */
    public Map<String, Object> submitSkill(AiContext ctx, Long id) {
        String tenant = ctx.tenantId();
        Skill old = requireSkill(tenant, id);
        if (!List.of("DRAFT", "REJECTED").contains(old.status())) {
            throw new ServiceException("[AI_SKILL_008] 仅草稿或已驳回技能可以提交审核");
        }
        Skill s = new Skill(old.id(), old.name(), old.description(), old.content(), old.version(), "PENDING_REVIEW",
                old.sourceFile(), "", LocalDateTime.now());
        repo.updateSkill(tenant, ctx.userId(), s);
        return skillView(repo.findSkill(tenant, id));
    }

    /** 审核技能：通过发布或驳回并记录原因 */
    public Map<String, Object> reviewSkill(AiContext ctx, Long id, Map<String, Object> body) {
        String tenant = ctx.tenantId();
        Skill old = requireSkill(tenant, id);
        if (!"PENDING_REVIEW".equals(old.status())) {
            throw new ServiceException("[AI_SKILL_009] 仅待审核技能可以审核");
        }
        boolean approved = AiJson.boolVal(body, "approved", true);
        String note = AiRules.truncate(AiJson.trimStr(body, "note"), 300);
        if (!approved && note.isEmpty()) {
            throw new ServiceException("[AI_SKILL_010] 驳回时请填写原因");
        }
        Skill s = new Skill(old.id(), old.name(), old.description(), old.content(), old.version(),
                approved ? "PUBLISHED" : "REJECTED", old.sourceFile(),
                note.isEmpty() ? (approved ? "审核通过" : "已驳回") : note, LocalDateTime.now());
        repo.updateSkill(tenant, ctx.userId(), s);
        return skillView(repo.findSkill(tenant, id));
    }

    /** 管理员直接发布（兼容旧入口） */
    public Map<String, Object> publishSkill(AiContext ctx, Long id) {
        String tenant = ctx.tenantId();
        Skill old = requireSkill(tenant, id);
        Skill s = new Skill(old.id(), old.name(), old.description(), old.content(), old.version(), "PUBLISHED",
                old.sourceFile(), "管理员直接发布", LocalDateTime.now());
        repo.updateSkill(tenant, ctx.userId(), s);
        return skillView(repo.findSkill(tenant, id));
    }

    /** 导出为可下载 SKILL.md（front matter + 正文） */
    public Map<String, Object> exportSkill(AiContext ctx, Long id) {
        Skill s = requireSkill(ctx.tenantId(), id);
        String safeName = s.name() == null ? "skill" : s.name().replaceAll("[\\\\/:*?\"<>|\\s]+", "-");
        String fileName = safeName + "-" + (s.version() == null ? "1.0.0" : s.version()) + ".md";
        String content = "---\nname: " + nvl(s.name()) + "\ndescription: " + nvl(s.description())
                + "\nversion: " + nvl(s.version()) + "\n---\n\n" + nvl(s.content()) + "\n";
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("fileName", fileName);
        out.put("content", content);
        return out;
    }

    private static String nvl(String value) {
        return value == null ? "" : value;
    }

    public void deleteSkill(AiContext ctx, Long id) {
        if (repo.deleteSkill(ctx.tenantId(), id, ctx.userId()) == 0) {
            throw new ServiceException("[AI_SKILL_004] 技能不存在或已删除");
        }
    }

    private Skill requireSkill(String tenant, Long id) {
        Skill s = repo.findSkill(tenant, id);
        if (s == null) {
            throw new ServiceException("[AI_SKILL_004] 技能不存在或已删除");
        }
        return s;
    }

    // ---- 个人记忆 ----
    public List<Map<String, Object>> memories(AiContext ctx) {
        return repo.listMemories(ctx.tenantId(), ctx.userId(), false).stream().map(AiSkillAppService::memoryView)
                .toList();
    }

    public Map<String, Object> addMemory(AiContext ctx, Map<String, Object> body) {
        String content = AiJson.trimStr(body, "content");
        if (content.isEmpty() || content.length() > 500) {
            throw new ServiceException("[AI_MEMORY_001] 记忆内容不能为空且不超过 500 字");
        }
        String category = AiJson.trimStr(body, "category");
        if (category.isEmpty()) {
            category = "偏好";
        }
        Memory m = repo.insertMemory(ctx.tenantId(), ctx.userId(), new Memory(null, ctx.userId(),
                AiRules.truncate(category, 32), content, true, "manual", LocalDateTime.now()));
        return memoryView(m);
    }

    public Map<String, Object> toggleMemory(AiContext ctx, Long id, boolean enabled) {
        if (repo.updateMemoryEnabled(ctx.tenantId(), id, ctx.userId(), enabled) == 0) {
            throw new ServiceException("[AI_MEMORY_002] 记忆不存在或已删除");
        }
        return repo.listMemories(ctx.tenantId(), ctx.userId(), false).stream().filter(m -> m.id().equals(id))
                .findFirst().map(AiSkillAppService::memoryView).orElseGet(LinkedHashMap::new);
    }

    public void deleteMemory(AiContext ctx, Long id) {
        if (repo.deleteMemory(ctx.tenantId(), id, ctx.userId()) == 0) {
            throw new ServiceException("[AI_MEMORY_002] 记忆不存在或已删除");
        }
    }

    static Map<String, Object> skillView(Skill s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(s.id()));
        m.put("name", s.name());
        m.put("description", s.description());
        m.put("content", s.content());
        m.put("version", s.version());
        m.put("status", s.status());
        m.put("sourceFile", s.sourceFile());
        m.put("reviewNote", s.reviewNote());
        m.put("updateTime", s.updateTime());
        return m;
    }

    static Map<String, Object> memoryView(Memory x) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(x.id()));
        m.put("category", x.category());
        m.put("content", x.content());
        m.put("enabled", x.enabled());
        m.put("source", x.source());
        m.put("createTime", x.createTime());
        return m;
    }
}