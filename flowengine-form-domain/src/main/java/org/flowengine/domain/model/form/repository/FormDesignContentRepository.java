package org.flowengine.domain.model.form.repository;

import org.flowengine.domain.model.form.aggregate.FormDesignContent;

import java.util.List;
import java.util.Optional;

/**
 * 表单设计内容仓储接口
 * 按领域对象拆分，单一职责
 */
public interface FormDesignContentRepository {

    /**
     * 根据表单ID查询最新版本内容
     */
    Optional<FormDesignContent> findByFormId(Integer formId);

    /**
     * 根据表单ID和版本号查询内容
     */
    Optional<FormDesignContent> findByFormIdAndVersion(Integer formId, Integer version);

    /**
     * 分页查询表单版本历史
     */
    List<FormDesignContent> findByFormIdWithPage(Integer formId, int offset, int limit);

    /**
     * 保存表单内容
     */
    FormDesignContent save(FormDesignContent content);

    /**
     * 根据版本号删除
     */
    boolean deleteByVersion(Integer version);

    /**
     * 根据表单ID和版本号删除（新增，供 saveContent 做 upsert 用）
     */
    boolean deleteByFormIdAndVersion(Integer formId, Integer version);

    /**
     * 统计指定表单和版本的数量
     */
    int countByFormIdAndVersion(Integer formId, Integer version);

    /**
     * 统计指定表单的版本数量
     */
    int countByFormId(Integer formId);

    /**
     * 根据表单ID删除所有版本
     */
    boolean deleteByFormId(Integer formId);

    /**
     * 查询指定表单当前最大版本号（不过滤 del_flag，与除能力外既有 SQL 口径一致）；无记录返回 0
     */
    int selectMaxVersionByFormId(Integer formId);
}
