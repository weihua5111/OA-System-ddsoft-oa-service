package org.flowengine.admin.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.application.community.dto.MicroblogQueryDTO;
import org.flowengine.admin.application.community.vo.MicroblogVO;
import org.flowengine.admin.domain.model.community.entity.MicroblogEntity;

/**
 * 微博Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface MicroblogMapper extends BaseMapper<MicroblogEntity> {

    /**
     * 分页查询微博列表
     */
    IPage<MicroblogVO> selectMicroblogPage(Page<MicroblogVO> page, @Param("dto") MicroblogQueryDTO dto);

    /**
     * 查询我的微博列表
     */
    IPage<MicroblogVO> selectMyMicroblogPage(Page<MicroblogVO> page, @Param("userId") Long userId, @Param("dto") MicroblogQueryDTO dto);

    /**
     * 查询关注动态
     */
    IPage<MicroblogVO> selectFollowMicroblogPage(Page<MicroblogVO> page, @Param("userId") Long userId, @Param("dto") MicroblogQueryDTO dto);
}
