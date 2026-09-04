package org.flowengine.admin.domain.model.community.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.admin.application.community.dto.CollectedWorksQueryDTO;
import org.flowengine.admin.application.community.vo.CollectedWorksVO;
import org.flowengine.admin.domain.model.community.entity.CollectedWorksEntity;

import java.util.Optional;

/**
 * 作品集仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义作品集的持久化操作接口
 */
public interface CollectedWorksRepository {

    /**
     * 根据ID查询作品集
     * 
     * @param id 作品集ID
     * @return 作品集实体
     */
    Optional<CollectedWorksEntity> findById(Long id);

    /**
     * 保存作品集
     * 
     * @param entity 作品集实体
     * @return 保存后的作品集实体
     */
    CollectedWorksEntity save(CollectedWorksEntity entity);

    /**
     * 更新作品集
     * 
     * @param entity 作品集实体
     * @return 是否更新成功
     */
    boolean updateById(CollectedWorksEntity entity);

    /**
     * 根据ID删除作品集
     *
     * @param id 作品集ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);

    /**
     * 分页查询作品集列表
     *
     * @param pageNo 页码
     * @param pageSize 每页大小
     * @param dto 查询条件
     * @return 分页结果
     */
    IPage<CollectedWorksVO> findCollectedWorksPage(Integer pageNo, Integer pageSize, CollectedWorksQueryDTO dto);

    /**
     * 分页查询我的作品集列表
     *
     * @param pageNo 页码
     * @param pageSize 每页大小
     * @param userId 用户ID
     * @param dto 查询条件
     * @return 分页结果
     */
    IPage<CollectedWorksVO> findMyCollectedWorksPage(Integer pageNo, Integer pageSize, Long userId, CollectedWorksQueryDTO dto);
}
