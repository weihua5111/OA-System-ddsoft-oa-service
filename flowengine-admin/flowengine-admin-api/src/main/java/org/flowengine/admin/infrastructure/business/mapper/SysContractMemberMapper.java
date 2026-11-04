package org.flowengine.admin.infrastructure.business.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.SysContractMember;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;

/**
 * 合同成员Mapper
 *
 * <p>20261104-chenweihua：原裸 SQL 的 del_flag = 0 在 PostgreSQL 下类型不匹配，
 * 查询条件下沉到仓储层用 LambdaQueryWrapper 表达。</p>
 *
 * <p>改继承 BaseMapperPlus 只为其 insertBatch（Db.saveBatch 走 JDBC 批处理）：
 * 保存一份合同要落十几个参与人，逐条 insert 就是十几次往返。</p>
 */
@Mapper
public interface SysContractMemberMapper extends BaseMapperPlus<SysContractMember, SysContractMember> {
}
