package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaContractPO;

/**
 * OA合同Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaContractMapper extends BaseMapper<OaContractPO> {

    /**
     * 分页查询合同列表
     */
    IPage<OaContractPO> selectContractPage(Page<?> page,
                                          @Param("keyword") String keyword,
                                          @Param("status") String status);

    /**
     * 根据ID查询合同详情
     */
    OaContractPO selectContractDetailById(@Param("id") String id);
}
