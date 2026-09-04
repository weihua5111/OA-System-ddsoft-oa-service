package org.flowengine.admin.domain.model.community.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.admin.application.community.vo.CollectedWorksItemVO;
import org.flowengine.admin.domain.model.community.entity.CollectedWorksItemEntity;

import java.util.List;
import java.util.Optional;

/**
 * 作品集作品仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义作品集作品的数据访问接口
 */
public interface CollectedWorksItemRepository {

    /**
     * 根据ID查询作品集作品
     * 
     * @param id 作品ID
     * @return 作品集作品实体
     */
    Optional<CollectedWorksItemEntity> findById(Long id);

    /**
     * 根据作品集ID查询作品列表
     * 
     * @param worksId 作品集ID
     * @return 作品列表
     */
    List<CollectedWorksItemEntity> findByWorksId(Long worksId);

    /**
     * 保存作品集作品
     * 
     * @param entity 作品集作品实体
     * @return 保存后的ID
     */
    Long save(CollectedWorksItemEntity entity);

    /**
     * 更新作品集作品
     * 
     * @param entity 作品集作品实体
     * @return 是否更新成功
     */
    boolean update(CollectedWorksItemEntity entity);

    /**
     * 根据ID删除作品集作品
     * 
     * @param id 作品ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);

    /**
     * 根据作品集ID删除所有作品
     * 
     * @param worksId 作品集ID
     * @return 是否删除成功
     */
    boolean deleteByWorksId(Long worksId);

    /**
     * 批量保存作品集作品
     *
     * @param entities 作品集作品实体列表
     * @return 是否保存成功
     */
    boolean saveBatch(List<CollectedWorksItemEntity> entities);

    /**
     * 分页查询作品集作品列表
     *
     * @param pageNo 页码
     * @param pageSize 每页大小
     * @param worksId 作品集ID
     * @return 分页结果
     */
    IPage<CollectedWorksItemVO> findItemPage(Integer pageNo, Integer pageSize, Long worksId);
}
