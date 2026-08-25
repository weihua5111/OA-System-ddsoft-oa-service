package org.flowengine.formtabledocument.infrastructure.formtabledocument.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.formtabledocument.infrastructure.formtabledocument.persistence.FeFormTableDocPO;

import java.util.List;
import java.util.Map;

/**
 * 20260329-陈伟华-表格文档Mapper接口
 */
@Mapper
public interface FeFormTableDocMapper extends BaseMapper<FeFormTableDocPO> {

    /**
     * 20260329-陈伟华-查询所有文档
     */
    List<Map<String, Object>> selectAllDocList();

    /**
     * 20260329-陈伟华-根据ID查询文档
     */
    FeFormTableDocPO selectByDocId(@Param("docId") Long docId);

    /**
     * 20260329-陈伟华-根据名称查询文档
     */
    FeFormTableDocPO selectByDocName(@Param("docName") String docName);

    /**
     * 20260329-陈伟华-新增文档
     */
    int insertDoc(FeFormTableDocPO doc);

    /**
     * 20260329-陈伟华-更新文档
     */
    int updateDoc(FeFormTableDocPO doc);

    /**
     * 20260329-陈伟华-删除文档
     */
    int deleteDoc(@Param("docId") Long docId);

    /**
     * 20260329-陈伟华-删除文档用户权限
     */
    int deleteDocUsers(@Param("docId") Long docId);

    /**
     * 20260329-陈伟华-批量插入文档用户
     */
    int batchInsertDocUsers(@Param("list") List<FeFormTableDocPO> list);
}
