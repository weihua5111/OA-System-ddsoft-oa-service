package org.flowengine.infrastructure.form.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.form.persistence.FormDesignGroupPO;

import java.util.List;
import java.util.Map;

/**
 * 20260328-陈伟华-表单设计分类 Mapper 接口
 */
@Mapper
public interface FormDesignGroupMapper extends BaseMapper<FormDesignGroupPO> {

    /**
     * 20260328-陈伟华-查询分类树结构
     */
    List<Map<String, Object>> selectGroupTree();

    /**
     * 20260328-陈伟华-查询分类树（指标分类）
     */
    List<Map<String, Object>> selectGroupTreeIndex();

    /**
     * 20260328-陈伟华-查询用户关注的分类树
     */
    List<Map<String, Object>> selectGroupTreeByUserId(@Param("userId") String userId);

    /**
     * 20260328-陈伟华-查询所有子分类（所有层级）
     */
    List<FormDesignGroupPO> selectAllChildrenList(@Param("parentIds") String parentIds);

    /**
     * 20260328-陈伟华-查询指标分类（启动开关=1的表单所在分类）
     */
    List<FormDesignGroupPO> selectAllListTo();

    /**
     * 20260328-陈伟华-更新父级信息
     */
    void updateParentIdsInfo(@Param("id") String id, @Param("parentIds") String parentIds, @Param("parentNames") String parentNames);

    /**
     * 20260328-陈伟华-删除子分类
     */
    void deleteChildren(@Param("parentIds") String parentIds);

    /**
     * 20260328-陈伟华-查询用户关注的分类（flat）
     */
    List<FormDesignGroupPO> selectTreeDataMyInterest(@Param("userId") String userId);
}
