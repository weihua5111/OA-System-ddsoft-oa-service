package org.flowengine.admin.domain.model.community.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.admin.application.community.dto.MicroblogQueryDTO;
import org.flowengine.admin.application.community.vo.MicroblogVO;
import org.flowengine.admin.domain.model.community.entity.MicroblogEntity;

import java.util.Optional;

/**
 * 微博仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义微博的持久化操作接口
 */
public interface MicroblogRepository {

    /**
     * 根据ID查询微博
     * 
     * @param id 微博ID
     * @return 微博实体
     */
    Optional<MicroblogEntity> findById(Long id);

    /**
     * 保存微博
     * 
     * @param entity 微博实体
     * @return 保存后的微博实体
     */
    MicroblogEntity save(MicroblogEntity entity);

    /**
     * 更新微博
     * 
     * @param entity 微博实体
     * @return 是否更新成功
     */
    boolean updateById(MicroblogEntity entity);

    /**
     * 根据ID删除微博
     *
     * @param id 微博ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);

    /**
     * 分页查询微博列表
     *
     * @param pageNo 页码
     * @param pageSize 每页大小
     * @param dto 查询条件
     * @return 分页结果
     */
    IPage<MicroblogVO> findMicroblogPage(Integer pageNo, Integer pageSize, MicroblogQueryDTO dto);

    /**
     * 分页查询我的微博列表
     *
     * @param pageNo 页码
     * @param pageSize 每页大小
     * @param userId 用户ID
     * @param dto 查询条件
     * @return 分页结果
     */
    IPage<MicroblogVO> findMyMicroblogPage(Integer pageNo, Integer pageSize, Long userId, MicroblogQueryDTO dto);

    /**
     * 分页查询关注用户的微博列表
     *
     * @param pageNo 页码
     * @param pageSize 每页大小
     * @param userId 用户ID
     * @param dto 查询条件
     * @return 分页结果
     */
    IPage<MicroblogVO> findFollowMicroblogPage(Integer pageNo, Integer pageSize, Long userId, MicroblogQueryDTO dto);
}
