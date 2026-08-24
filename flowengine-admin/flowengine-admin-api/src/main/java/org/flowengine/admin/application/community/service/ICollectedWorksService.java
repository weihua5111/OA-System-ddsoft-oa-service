package org.flowengine.admin.application.community.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.admin.application.community.dto.*;
import org.flowengine.admin.application.community.vo.CollectedWorksItemVO;
import org.flowengine.admin.application.community.vo.CollectedWorksVO;

/**
 * 作品集管理服务接口
 *
 * @author 陈伟华
 */
public interface ICollectedWorksService {

    /**
     * 分页查询作品集列表
     */
    IPage<CollectedWorksVO> listPage(CollectedWorksQueryDTO dto, Long userId);

    /**
     * 获取作品集详情
     */
    CollectedWorksVO getDetail(Long id, Long userId);

    /**
     * 创建作品集
     */
    Long create(CollectedWorksCreateDTO dto);

    /**
     * 更新作品集
     */
    boolean update(Long id, CollectedWorksUpdateDTO dto);

    /**
     * 删除作品集
     */
    boolean delete(Long id);

    /**
     * 添加作品
     */
    Long addItem(CollectedWorksItemCreateDTO dto);

    /**
     * 删除作品
     */
    boolean deleteItem(Long worksId, Long itemId);

    /**
     * 获取作品列表
     */
    IPage<CollectedWorksItemVO> getItemList(Long worksId, int pageNo, int pageSize);

    /**
     * 发布作品集
     */
    boolean publish(Long id);

    /**
     * 取消发布作品集
     */
    boolean unpublish(Long id);

    /**
     * 点赞作品集
     */
    boolean like(Long worksId);

    /**
     * 取消点赞作品集
     */
    boolean unlike(Long worksId);

    /**
     * 收藏作品集
     */
    boolean collect(Long worksId);

    /**
     * 取消收藏作品集
     */
    boolean uncollect(Long worksId);

    /**
     * 获取我的作品集
     */
    IPage<CollectedWorksVO> getMyWorks(CollectedWorksQueryDTO dto);
}
