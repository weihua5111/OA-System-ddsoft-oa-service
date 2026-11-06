package org.flowengine.community.infrastructure.info.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 应用分类（sys_app_classify）只读查询 Mapper
 * <p>
 * 依赖 / 被依赖 / 约束：
 * 依赖：无（跨模块只读引用表单模块维护的表，不走表单模块的 Repository，避免 community 反向依赖 form）。
 * 被依赖：InfoColumnServiceImpl#listPublishColumns、InfoArticleServiceImpl#lookupClassifyNames。
 * 约束：sys_app_classify 是【新建文章栏目配置】的数据源，即信息栏目/子栏目的唯一口径；
 * 只做名称回查，不在本模块写入，写入入口仍是应用分类管理接口。
 *
 * @author flowengine
 * @since JDK 25
 */
@Mapper
public interface InfoAppClassifyMapper {

    /**
     * 按节点ID批量回查名称（一次查询覆盖整页，替代逐行单键查询）
     *
     * @param ids 应用分类节点ID（非空）
     * @return [{id, name}]，已删除或不存在的 id 不出现在结果里
     */
    List<Map<String, Object>> selectNamesByIds(@Param("ids") List<Long> ids);
}
