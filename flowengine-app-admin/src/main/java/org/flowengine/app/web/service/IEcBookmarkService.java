package org.flowengine.app.web.service;

import org.flowengine.app.web.domain.bo.EcBookmarkBo;
import org.flowengine.app.web.domain.vo.EcBookmarkVo;

import java.util.List;

/**
 * 书签服务接口
 */
public interface IEcBookmarkService {

    /** 查询当前用户书签列表，按排序号升序 */
    List<EcBookmarkVo> listByCurrentUser();

    /** 新增书签，同 URL 重复时返回 false */
    boolean add(EcBookmarkBo bo);

    /** 更新书签 */
    boolean update(EcBookmarkBo bo);

    /** 删除书签，删除 0 行返回 false */
    boolean delete(Long id);

    /** 清空当前用户全部书签 */
    boolean clear();

    /** 批量更新排序，ids 按新顺序排列 */
    boolean updateSort(List<Long> ids);
}
