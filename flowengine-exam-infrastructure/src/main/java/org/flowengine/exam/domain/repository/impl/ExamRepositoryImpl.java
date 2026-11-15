package org.flowengine.exam.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.exam.domain.model.entity.*;
import org.flowengine.exam.domain.repository.ExamRepository;
import org.flowengine.infrastructure.exam.mapper.*;
import org.springframework.stereotype.Repository;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * 考试管理统一仓储实现（DDD Infrastructure 层）。
 * <p>
 * 按资源名路由到对应 Mapper；用 QueryWrapper/UpdateWrapper 字符串列名跨表统一处理
 * del_flag 过滤、逻辑删除、乐观锁（与 avue 模块同口径，不用 @TableLogic/@Version）。
 * 字符串列名在此是合理的：13 表共享 del_flag/id/version/create_time 等列，统一仓储无法用单一实体 lambda。
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ExamRepositoryImpl implements ExamRepository {

    private final ExamCategoryMapper categoryMapper;
    private final ExamQuestionMapper questionMapper;
    private final ExamPaperMapper paperMapper;
    private final ExamExamMapper examMapper;
    private final ExamCandidateMapper candidateMapper;
    private final ExamCandidateRelMapper candidateRelMapper;
    private final ExamSessionMapper sessionMapper;
    private final ExamGradingTaskMapper gradingTaskMapper;
    private final ExamScoreMapper scoreMapper;
    private final ExamCertificateMapper certificateMapper;
    private final ExamCertTemplateMapper certTemplateMapper;
    private final ExamSettingsMapper settingsMapper;
    private final ExamAuditLogMapper auditLogMapper;

    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    private final Map<String, BaseMapper<? extends ExamBaseEntity>> mappers = new HashMap<>();
    private final Map<String, Supplier<ExamBaseEntity>> factories = new HashMap<>();

    @PostConstruct
    void init() {
        register("category", categoryMapper, ExamCategory::new);
        register("question", questionMapper, ExamQuestion::new);
        register("paper", paperMapper, ExamPaper::new);
        register("exam", examMapper, ExamExam::new);
        register("candidate", candidateMapper, ExamCandidate::new);
        register("examCandidate", candidateRelMapper, ExamCandidateRel::new);
        register("session", sessionMapper, ExamSession::new);
        register("gradingTask", gradingTaskMapper, ExamGradingTask::new);
        register("score", scoreMapper, ExamScore::new);
        register("certificate", certificateMapper, ExamCertificate::new);
        register("certTemplate", certTemplateMapper, ExamCertTemplate::new);
        register("settings", settingsMapper, ExamSettings::new);
        register("auditLog", auditLogMapper, ExamAuditLog::new);
    }

    private void register(String key, BaseMapper<? extends ExamBaseEntity> mapper, Supplier<ExamBaseEntity> factory) {
        mappers.put(key, mapper);
        factories.put(key, factory);
    }

    /** 资源名 → 新实体实例（供应用层构造正确子类） */
    public ExamBaseEntity newEntity(String resource) {
        Supplier<ExamBaseEntity> f = factories.get(resource);
        if (f == null) {
            throw new IllegalArgumentException("未知考试资源: " + resource);
        }
        return f.get();
    }

    @SuppressWarnings("unchecked")
    private BaseMapper<ExamBaseEntity> mapper(String resource) {
        BaseMapper<? extends ExamBaseEntity> m = mappers.get(resource);
        if (m == null) {
            throw new IllegalArgumentException("未知考试资源: " + resource);
        }
        return (BaseMapper<ExamBaseEntity>) m;
    }

    /** 过滤列白名单缓存：列名只能来自实体真实字段，杜绝请求参数拼进 SQL 列位置（防注入） */
    private final Map<String, Set<String>> allowedColumnsCache = new HashMap<>();

    private Set<String> allowedColumns(String resource) {
        return allowedColumnsCache.computeIfAbsent(resource, r -> {
            Set<String> cols = new HashSet<>();
            Class<?> clazz = newEntity(r).getClass();
            // 含基类字段（id/data/create_time 等）与子类标量列
            for (Class<?> c = clazz; c != null && c != Object.class; c = c.getSuperclass()) {
                for (Field f : c.getDeclaredFields()) {
                    if (!Modifier.isStatic(f.getModifiers())) {
                        cols.add(camelToSnake(f.getName()));
                    }
                }
            }
            return cols;
        });
    }

    /** 构建查询：仅接受白名单内的过滤列（未知列忽略，防 SQL 注入）；数字值按 Long 绑定 */
    private QueryWrapper<ExamBaseEntity> buildWrapper(String resource, Map<String, String> filters) {
        QueryWrapper<ExamBaseEntity> w = new QueryWrapper<>();
        w.eq("del_flag", NOT_DELETED);
        Set<String> allowed = allowedColumns(resource);
        if (filters != null) {
            filters.forEach((k, v) -> {
                String col = camelToSnake(k);
                if (v != null && !v.isBlank() && allowed.contains(col)) {
                    Object val = v.matches("-?\\d+") ? Long.valueOf(v) : v;
                    w.eq(col, val);
                }
            });
        }
        w.orderByDesc("create_time");
        return w;
    }

    @Override
    public List<ExamBaseEntity> list(String resource, Map<String, String> filters) {
        return mapper(resource).selectList(buildWrapper(resource, filters));
    }

    @Override
    public IPage<ExamBaseEntity> page(String resource, Map<String, String> filters, int pageNum, int pageSize) {
        int safeNum = Math.max(1, pageNum);
        int safeSize = pageSize < 1 ? 10 : Math.min(pageSize, 1000);
        return mapper(resource).selectPage(new Page<>(safeNum, safeSize), buildWrapper(resource, filters));
    }

    @Override
    public ExamBaseEntity getById(String resource, Long id) {
        QueryWrapper<ExamBaseEntity> w = new QueryWrapper<>();
        w.eq("id", id).eq("del_flag", NOT_DELETED);
        return mapper(resource).selectOne(w);
    }

    @Override
    public Long insert(String resource, ExamBaseEntity entity) {
        entity.setDelFlag(NOT_DELETED);
        if (entity.getVersion() == null) {
            entity.setVersion(0);
        }
        mapper(resource).insert(entity);
        return entity.getId();
    }

    @Override
    public void batchInsert(String resource, List<ExamBaseEntity> entities) {
        if (entities == null || entities.isEmpty()) {
            return;
        }
        for (ExamBaseEntity e : entities) {
            e.setDelFlag(NOT_DELETED);
            if (e.getVersion() == null) {
                e.setVersion(0);
            }
        }
        // MyBatis-Plus Db.saveBatch 走 SqlSession BATCH 模式（JDBC 批量提交），优于循环单条 insert
        com.baomidou.mybatisplus.extension.toolkit.Db.saveBatch(entities);
    }

    @Override
    public int update(String resource, ExamBaseEntity patch, Integer expectedVersion) {
        UpdateWrapper<ExamBaseEntity> w = new UpdateWrapper<>();
        w.eq("id", patch.getId()).eq("del_flag", NOT_DELETED);
        if (expectedVersion != null) {
            w.eq("version", expectedVersion);
        }
        // 反射写入子类非空标量列（各资源标量列不同，统一仓储据此泛化）
        for (Field f : patch.getClass().getDeclaredFields()) {
            if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
                continue;
            }
            f.setAccessible(true);
            try {
                Object val = f.get(patch);
                if (val != null) {
                    w.set(camelToSnake(f.getName()), val);
                }
            } catch (IllegalAccessException e) {
                log.warn("[Exam] 读取字段失败 {}", f.getName(), e);
            }
        }
        if (patch.getData() != null) {
            w.set("data", patch.getData());
        }
        w.set("update_by", patch.getUpdateBy());
        w.set("update_time", patch.getUpdateTime() == null ? LocalDateTime.now() : patch.getUpdateTime());
        w.setSql("version = version + 1");
        return mapper(resource).update(null, w);
    }

    @Override
    public int deleteByIds(String resource, List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        UpdateWrapper<ExamBaseEntity> w = new UpdateWrapper<>();
        w.in("id", ids).eq("del_flag", NOT_DELETED)
                .set("del_flag", DELETED)
                .set("update_time", LocalDateTime.now());
        return mapper(resource).update(null, w);
    }

    private static String camelToSnake(String camel) {
        return camel.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase();
    }
}