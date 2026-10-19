package org.flowengine.app.web.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.app.web.domain.bo.EcBrowseHistoryBo;
import org.flowengine.app.web.domain.vo.EcBrowseHistoryVo;

import java.util.List;

/**
 * 浏览历史服务接口
 */
public interface IEcBrowseHistoryService {

    /** 按条件查询当前用户浏览历史，visitTime 倒序 */
    List<EcBrowseHistoryVo> listByCurrentUser(EcBrowseHistoryBo bo);

    /** 数据库层分页（历史随使用持续增长，禁止全表载入内存） */
    Page<EcBrowseHistoryVo> pageByCurrentUser(EcBrowseHistoryBo bo, int pageNum, int pageSize);

    /** 记录一次访问：同 URL 更新 visitTime，否则新增 */
    boolean record(EcBrowseHistoryBo bo);

    /** 删除单条，删除 0 行返回 false */
    boolean delete(Long id);

    /** 清空当前用户全部浏览历史 */
    boolean clear();

    /** 裁剪：按 visitTime 保留最近 keepCount 条，更早的软删除 */
    boolean trim(int keepCount);
}
