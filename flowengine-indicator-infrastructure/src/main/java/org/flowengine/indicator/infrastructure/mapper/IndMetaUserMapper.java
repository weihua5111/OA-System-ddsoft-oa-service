package org.flowengine.indicator.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.indicator.infrastructure.persistence.IndMetaUserPO;

/**
 * 20261115-chenweihua
 * 责任人清单 Mapper（ind_meta_user）。纯 CRUD，零 XML、零裸 SQL（规范 §5.7）。
 */
@Mapper
public interface IndMetaUserMapper extends BaseMapper<IndMetaUserPO> {
}
