package org.flowengine.community.application.info.service;

import org.flowengine.community.application.info.dto.InfoClassVO;
import org.flowengine.community.application.info.dto.InfoColumnVO;
import org.flowengine.community.infrastructure.info.persistence.InfoClassPO;
import org.flowengine.community.infrastructure.info.persistence.InfoColumnPO;

import java.util.List;
import java.util.Map;

/**
 * 信息栏目/分类服务（首页栏目树、栏目/分类管理、角标计数）
 *
 * @author flowengine
 * @since JDK 25
 */
public interface InfoColumnService {

    /**
     * 栏目树（栏目 + 其下分类列表，按 sort 排序）
     */
    List<InfoColumnVO> listColumns();

    /**
     * 保存栏目（无ID新增，有ID更新）
     */
    Long saveColumn(InfoColumnPO po);

    /**
     * 删除栏目（栏目下存在分类或文章时禁止删除，防数据悬挂）
     */
    void deleteColumn(Long id);

    /**
     * 保存分类（无ID新增，有ID更新）
     */
    Long saveClass(InfoClassPO po);

    /**
     * 删除分类（分类下存在文章时禁止删除）
     */
    void deleteClass(Long id);

    /**
     * 栏目/分类下拉选项（管理端发布页用：栏目+分类扁平列表）
     */
    List<InfoClassVO> listClassOptions();

    /**
     * 运营角标计数（如待审文章数，供首页/管理端红点展示）
     *
     * @return {pendingArticle 待审文章数, notice 公告未读数(按用户), ...}
     */
    Map<String, Object> badgeCounts(String currentUserId);
}