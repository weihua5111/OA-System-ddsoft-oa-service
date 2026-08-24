package org.flowengine.community.infrastructure.info.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.community.infrastructure.info.persistence.InfoSpecialPO;

/**
 * 信息专题 Mapper
 *
 * @author flowengine
 * @since JDK 25
 */
@Mapper
public interface InfoSpecialMapper extends BaseMapper<InfoSpecialPO> {
}