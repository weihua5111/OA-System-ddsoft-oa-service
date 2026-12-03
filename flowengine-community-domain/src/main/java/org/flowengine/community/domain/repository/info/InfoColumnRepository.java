package org.flowengine.community.domain.repository.info;

import org.flowengine.community.domain.model.info.aggregate.InfoClass;
import org.flowengine.community.domain.model.info.aggregate.InfoColumn;

import java.util.List;
import java.util.Map;

/**
 * 栏目/分类仓储端口（domain）。
 *
 * <p>语义化方法把 Wrapper 与 PO 留在 infrastructure，application 只处理领域模型。</p>
 */
public interface InfoColumnRepository {

    /** 读取发布栏目配置值（publish_config），未配置返回 null */
    String findConfigValue(String configKey);

    /** 批量回查应用分类名称，返回 [{id, name}] */
    List<Map<String, Object>> selectNamesByIds(List<Long> ids);

    /** 新增或更新栏目/分类 */
    void saveColumn(InfoColumn column);

    void saveClass(InfoClass clazz);

    /** 按栏目统计分类数 / 文章数；按分类统计文章数 */
    long countClassesByColumnId(String columnId);

    long countArticlesByColumnId(String columnId);

    long countArticlesByClassId(String classId);

    /** 删除栏目/分类 */
    void deleteColumn(Long id);

    void deleteClass(Long id);

    /** 分类下拉选项（按 sort 升序） */
    List<InfoClass> listClassOptions();

    /** 待审文章数（角标） */
    long countPendingArticles();
}
