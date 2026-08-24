package org.flowengine.library.infrastructure.persistence.library.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.library.infrastructure.persistence.library.po.FeLibDocumentPO;

import java.util.List;

/**
 * 知识库文档 Mapper 接口
 *
 * @author 陈伟华
 */
@Mapper
public interface FeLibDocumentMapper extends BaseMapper<FeLibDocumentPO> {

    /**
     * 分页查询文档列表
     */
    List<FeLibDocumentPO> selectDocumentPage(
            @Param("title") String title,
            @Param("libraryId") String libraryId,
            @Param("categoryId") String categoryId,
            @Param("parentId") String parentId,
            @Param("docType") Integer docType,
            @Param("status") Integer status,
            @Param("pageSize") int pageSize,
            @Param("offset") int offset
    );

    /**
     * 统计文档总数
     */
    long countDocument(@Param("libraryId") String libraryId, @Param("status") Integer status);

    /**
     * 根据ID查询文档
     */
    FeLibDocumentPO selectDocumentById(@Param("id") String id);

    /**
     * 新增文档
     */
    int insertDocument(@Param("po") FeLibDocumentPO po);

    /**
     * 更新文档
     */
    int updateDocument(@Param("po") FeLibDocumentPO po);

    /**
     * 删除文档
     */
    int deleteDocument(@Param("id") String id);

    /**
     * 增加访问次数
     */
    int incrementVisitCount(@Param("id") String id);

    /**
     * 发布文档
     */
    int publishDocument(@Param("id") String id, @Param("operator") String operator);
}