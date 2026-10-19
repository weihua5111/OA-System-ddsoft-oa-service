package org.flowengine.app.web.service;

import org.flowengine.app.web.domain.bo.EcDownloadBo;
import org.flowengine.app.web.domain.vo.EcDownloadVo;

import java.util.List;

/**
 * 下载记录服务接口
 */
public interface IEcDownloadService {

    /** 查询当前用户下载列表，可按状态过滤 */
    List<EcDownloadVo> listByCurrentUser(String status);

    /** 新增下载记录 */
    boolean add(EcDownloadBo bo);

    /** 更新下载状态/进度 */
    boolean update(EcDownloadBo bo);

    /** 删除单条 */
    boolean delete(Long id);

    /** 清空当前用户全部下载记录 */
    boolean clear();
}
