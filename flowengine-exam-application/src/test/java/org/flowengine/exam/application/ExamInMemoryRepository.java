package org.flowengine.exam.application;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.flowengine.exam.domain.model.entity.*;
import org.flowengine.exam.domain.repository.ExamRepository;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 行为锁定测试用内存仓储（不连库不启 Spring）。
 * 口径对齐 ExamRepositoryImpl：del_flag 过滤、标量列等值过滤（数字按字符串比较等价）、
 * create_time 倒序、乐观锁版本校验 +1、更新只写非空标量列与 data。
 */
class ExamInMemoryRepository implements ExamRepository {

    private static final ObjectMapper M = new ObjectMapper()
            .findAndRegisterModules()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    private final Map<String, Map<Long, ExamBaseEntity>> store = new LinkedHashMap<>();

    Map<Long, ExamBaseEntity> table(String resource) {
        return store.computeIfAbsent(resource, k -> new LinkedHashMap<>());
    }

    /**  seeding：data JSON 为权威 + 同名字标量列反射同步（与服务 syncScalars 同口径，供过滤） */
    ExamBaseEntity seed(String resource, long id, ObjectNode node) {
        ExamBaseEntity e = newEntity(resource);
        e.setId(id);
        node.put("id", String.valueOf(id));
        ExamBaseEntity filled = M.convertValue(node, e.getClass());
        for (Field f : e.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers())) {
                continue;
            }
            f.setAccessible(true);
            try {
                Object v = f.get(filled);
                if (v != null) {
                    f.set(e, v);
                }
            } catch (IllegalAccessException ignored) {
                // 反射读取失败跳过该列
            }
        }
        e.setData(node.toString());
        e.setDelFlag("0");
        e.setVersion(0);
        e.setCreateTime(LocalDateTime.now());
        table(resource).put(id, e);
        return e;
    }

    @Override
    public ExamBaseEntity newEntity(String resource) {
        return switch (resource) {
            case "category" -> new ExamCategory();
            case "question" -> new ExamQuestion();
            case "paper" -> new ExamPaper();
            case "exam" -> new ExamExam();
            case "candidate" -> new ExamCandidate();
            case "examCandidate" -> new ExamCandidateRel();
            case "session" -> new ExamSession();
            case "gradingTask" -> new ExamGradingTask();
            case "score" -> new ExamScore();
            case "certificate" -> new ExamCertificate();
            case "certTemplate" -> new ExamCertTemplate();
            case "settings" -> new ExamSettings();
            case "auditLog" -> new ExamAuditLog();
            default -> throw new IllegalArgumentException("未知考试资源: " + resource);
        };
    }

    @Override
    public List<ExamBaseEntity> list(String resource, Map<String, String> filters) {
        List<ExamBaseEntity> out = new ArrayList<>();
        for (ExamBaseEntity e : table(resource).values()) {
            if (!"1".equals(e.getDelFlag()) && matches(e, filters)) {
                out.add(e);
            }
        }
        out.sort(Comparator.comparing(
                (ExamBaseEntity e) -> e.getCreateTime() == null ? LocalDateTime.MIN : e.getCreateTime()).reversed());
        return out;
    }

    private boolean matches(ExamBaseEntity e, Map<String, String> filters) {
        if (filters == null) {
            return true;
        }
        for (Map.Entry<String, String> en : filters.entrySet()) {
            String v = en.getValue();
            if (v == null || v.isBlank()) {
                continue;
            }
            Object val = fieldValue(e, en.getKey());
            if (val == null || !String.valueOf(val).equals(v)) {
                return false;
            }
        }
        return true;
    }

    private Object fieldValue(ExamBaseEntity e, String name) {
        for (Class<?> c = e.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(e);
            } catch (NoSuchFieldException ex) {
                // 向基类继续找
            } catch (IllegalAccessException ex) {
                return null;
            }
        }
        return null;
    }

    @Override
    public IPage<ExamBaseEntity> page(String resource, Map<String, String> filters, int pageNum, int pageSize) {
        throw new UnsupportedOperationException("行为锁定测试不涉及分页");
    }

    @Override
    public ExamBaseEntity getById(String resource, Long id) {
        ExamBaseEntity e = table(resource).get(id);
        return e == null || "1".equals(e.getDelFlag()) ? null : e;
    }

    @Override
    public Long insert(String resource, ExamBaseEntity entity) {
        entity.setDelFlag("0");
        if (entity.getVersion() == null) {
            entity.setVersion(0);
        }
        table(resource).put(entity.getId(), entity);
        return entity.getId();
    }

    @Override
    public void batchInsert(String resource, List<ExamBaseEntity> entities) {
        if (entities == null) {
            return;
        }
        for (ExamBaseEntity e : entities) {
            insert(resource, e);
        }
    }

    @Override
    public int update(String resource, ExamBaseEntity patch, Integer expectedVersion) {
        ExamBaseEntity existing = getById(resource, patch.getId());
        if (existing == null) {
            return 0;
        }
        if (expectedVersion != null && !expectedVersion.equals(existing.getVersion())) {
            return 0;
        }
        for (Field f : patch.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers())) {
                continue;
            }
            f.setAccessible(true);
            try {
                Object val = f.get(patch);
                if (val != null) {
                    f.set(existing, val);
                }
            } catch (IllegalAccessException ignored) {
                // 反射读取失败跳过该列
            }
        }
        if (patch.getData() != null) {
            existing.setData(patch.getData());
        }
        existing.setUpdateBy(patch.getUpdateBy());
        existing.setUpdateTime(patch.getUpdateTime() == null ? LocalDateTime.now() : patch.getUpdateTime());
        existing.setVersion((existing.getVersion() == null ? 0 : existing.getVersion()) + 1);
        return 1;
    }

    @Override
    public int deleteByIds(String resource, List<Long> ids) {
        int n = 0;
        for (Long id : ids) {
            ExamBaseEntity e = getById(resource, id);
            if (e != null) {
                e.setDelFlag("1");
                n++;
            }
        }
        return n;
    }
}