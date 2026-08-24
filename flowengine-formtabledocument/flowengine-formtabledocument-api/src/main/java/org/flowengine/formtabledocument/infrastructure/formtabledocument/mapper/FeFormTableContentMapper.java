package org.flowengine.formtabledocument.infrastructure.formtabledocument.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.formtabledocument.infrastructure.formtabledocument.persistence.FeFormTableContentPO;

/**
 * 20260329-陈伟华-表格内容Mapper接口
 */
@Mapper
public interface FeFormTableContentMapper extends BaseMapper<FeFormTableContentPO> {

    /**
     * 20260329-陈伟华-根据文档ID查询内容
     */
    FeFormTableContentPO selectByDocId(@Param("docId") Long docId);

    /**
     * 20260329-陈伟华-新增文档内容
     */
    int insertContent(FeFormTableContentPO content);

    /**
     * 20260329-陈伟华-更新文档内容
     */
    int updateContent(FeFormTableContentPO content);

    /**
     * 20260329-陈伟华-删除文档内容
     */
    int deleteContent(@Param("docId") Long docId);
}
