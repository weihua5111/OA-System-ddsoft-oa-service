package org.flowengine.infrastructure.im.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.im.domain.ImGroupPO;

import java.util.List;

/**
 * IM Group Mapper interface
 *
 * @author 陈伟华
 */
@Mapper
public interface ImGroupMapper extends BaseMapper<ImGroupPO> {

    List<ImGroupPO> selectGroupsByUserId(@Param("userId") Long userId);
}