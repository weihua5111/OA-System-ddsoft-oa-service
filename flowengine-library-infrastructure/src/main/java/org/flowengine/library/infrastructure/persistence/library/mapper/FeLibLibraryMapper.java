package org.flowengine.library.infrastructure.persistence.library.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.library.infrastructure.persistence.library.po.FeLibLibraryPO;

import java.util.List;

/**
 * 知识库 Mapper 接口
 *
 * @author 陈伟华
 */
@Mapper
public interface FeLibLibraryMapper extends BaseMapper<FeLibLibraryPO> {

    /**
     * 分页查询知识库列表
     */
    List<FeLibLibraryPO> selectLibraryPage(
            @Param("name") String name,
            @Param("code") String code,
            @Param("categoryId") String categoryId,
            @Param("status") Integer status,
            @Param("permissionType") Integer permissionType,
            @Param("pageSize") int pageSize,
            @Param("offset") int offset
    );

    /**
     * 统计知识库总数
     */
    long countLibrary(
            @Param("name") String name,
            @Param("categoryId") String categoryId,
            @Param("status") Integer status
    );

    /**
     * 根据ID查询知识库
     */
    FeLibLibraryPO selectLibraryById(@Param("id") String id);

    /**
     * 新增知识库
     */
    int insertLibrary(@Param("po") FeLibLibraryPO po);

    /**
     * 更新知识库
     */
    int updateLibrary(@Param("po") FeLibLibraryPO po);

    /**
     * 删除知识库
     */
    int deleteLibrary(@Param("id") String id);

    /**
     * 更新文档数量
     */
    int updateDocumentCount(@Param("libraryId") String libraryId, @Param("count") long count);
}