package org.flowengine.community.infrastructure.info.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.community.infrastructure.info.persistence.InfoClassPO;

/**
 * 信息分类 Mapper
 *
 * @author flowengine
 * @since JDK 25
 */
@Mapper
public interface InfoClassMapper extends BaseMapper<InfoClassPO> {
}