package org.flowengine.library.api.application.service;

import org.flowengine.library.api.application.dto.*;
import java.util.List;

/**
 * 电子书应用服务接口
 *
 * @author 陈伟华
 */
public interface EbookAppService {

    /**
     * 查询电子书列表
     */
    EbookListResp listEbooks(EbookQueryDTO query);

    /**
     * 获取电子书详情
     */
    EbookDetailDTO getEbookDetail(String id);

    /**
     * 创建电子书
     */
    String createEbook(EbookCreateDTO dto, String username);

    /**
     * 更新电子书
     */
    void updateEbook(String id, EbookCreateDTO dto);

    /**
     * 删除电子书
     */
    void deleteEbook(String id);

    /**
     * 阅读电子书
     */
    EbookDetailDTO readEbook(String id);

    /**
     * 发布电子书
     */
    void publishEbook(String id);

    /**
     * 查询分类列表
     */
    List<CategoryDetailDTO> listCategories(CategoryQueryDTO query);
}
