package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaProjectPO;

/**
 * OA项目Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaProjectMapper extends BaseMapper<OaProjectPO> {

    /**
     * 分页查询项目列表
     */
    IPage<OaProjectPO> selectProjectPage(Page<?> page,
                                         @Param("keyword") String keyword,
                                         @Param("status") String status);

    /**
     * 根据ID查询项目详情
     * <p>
     * 20261022-chenweihua：实表 oa_project.id 是 bigint，参数必须是 Long，
     * 绑 String 会让 PostgreSQL 报「bigint = character varying」。
     */
    OaProjectPO selectProjectDetailById(@Param("id") Long id);
}
