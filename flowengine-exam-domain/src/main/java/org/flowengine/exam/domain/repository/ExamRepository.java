package org.flowengine.exam.domain.repository;

import org.flowengine.exam.domain.model.entity.ExamBaseEntity;

import java.util.List;
import java.util.Map;

/**
 * 考试管理统一仓储接口（DDD Domain 层）。
 * <p>
 * 20261115-chenweihua：13 个资源共享同一 CRUD 形态（标量列 + data JSON），用资源名分派的统一仓储，
 * 避免 13 套近乎相同的仓储接口/实现。Infrastructure 层按资源名路由到对应 Mapper，
 * 用 QueryWrapper 字符串列名跨表统一过滤（del_flag/id 等列名各表一致）。
 */
public interface ExamRepository {

    /** 资源名 → 新实体实例（正确子类，供应用层构造） */
    ExamBaseEntity newEntity(String resource);

    /** 列表（filters 为标量列等值过滤，空则全量；按 create_time 倒序） */
    List<ExamBaseEntity> list(String resource, Map<String, String> filters);

    /** 分页列表（过滤列白名单防注入；pageSize 上限 1000） */
    com.baomidou.mybatisplus.core.metadata.IPage<ExamBaseEntity> page(String resource, Map<String, String> filters, int pageNum, int pageSize);

    /** 按 ID 查询（带 del_flag 过滤） */
    ExamBaseEntity getById(String resource, Long id);

    /** 新增（返回雪花 ID） */
    Long insert(String resource, ExamBaseEntity entity);

    /** 批量新增（JDBC batch，一次提交；用于参考名单展开等 N 行写入） */
    void batchInsert(String resource, List<ExamBaseEntity> entities);

    /**
     * 按版本号条件更新（乐观锁）。
     *
     * @param patch           待更新实体（含 id 与允许改的字段）
     * @param expectedVersion 期望版本号；null 表示不校验
     * @return 受影响行数；0 表示不存在/已删除/版本冲突
     */
    int update(String resource, ExamBaseEntity patch, Integer expectedVersion);

    /** 批量逻辑删除 */
    int deleteByIds(String resource, List<Long> ids);
}