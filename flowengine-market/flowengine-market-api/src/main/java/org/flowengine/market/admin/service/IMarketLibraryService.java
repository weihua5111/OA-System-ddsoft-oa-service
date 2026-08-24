package org.flowengine.market.admin.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.market.admin.domain.bo.MarketLibraryBo;
import org.flowengine.market.admin.domain.bo.MarketLibraryDocBo;
import org.flowengine.market.admin.domain.entity.MarketLibrary;
import org.flowengine.market.admin.domain.entity.MarketLibraryDoc;

/**
 * 文库 Service接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface IMarketLibraryService {

    /**
     * 分页查询文库列表
     */
    IPage<MarketLibrary> queryPageList(MarketLibraryBo bo);

    /**
     * 获取文库详情
     */
    MarketLibrary getById(String id);

    /**
     * 新增文库
     */
    Boolean insert(MarketLibraryBo bo);

    /**
     * 修改文库
     */
    Boolean update(MarketLibraryBo bo);

    /**
     * 删除文库
     */
    Boolean deleteById(String id);

    /**
     * 分页查询文档列表
     */
    IPage<MarketLibraryDoc> queryDocPageList(String libraryId, MarketLibraryDocBo bo);

    /**
     * 获取文档详情
     */
    MarketLibraryDoc getDocById(String docId);

    /**
     * 新增文档
     */
    Boolean insertDoc(MarketLibraryDocBo bo);

    /**
     * 删除文档
     */
    Boolean deleteDocById(String docId);

    /**
     * 下载文档
     */
    Boolean downloadDoc(String docId);
}
