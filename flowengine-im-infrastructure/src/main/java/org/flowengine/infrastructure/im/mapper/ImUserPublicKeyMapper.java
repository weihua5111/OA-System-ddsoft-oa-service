package org.flowengine.infrastructure.im.mapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.im.po.ImUserPublicKeyPO;

@Mapper
public interface ImUserPublicKeyMapper extends BaseMapper<ImUserPublicKeyPO> {
    // 原 selectActiveByUserId / deactivateOldKeys 两个自定义方法已随 ImUserPublicKeyMapper.xml 一并删除。
    //
    // 【为什么删而不是修】两者查的是 fe_im_user_public_key —— 这张表从来不存在（真实表是
    // im_user_public_key），SQL 还 select 了表里没有的 key_type，参数类型也写的是 Long 而
    // PO 的 userId 已是 String。属于「既无调用方、SQL 本身也从未被数据库校验过」的代码。
    //
    // 【为什么不留桩】留着它们等于对外提供一个看起来能用、一调用就 500 的方法接口。
    // 真实读写走 ImUserPublicKeyRepositoryImpl 里的 LambdaQueryWrapper（R6-7 前住 ImCloudSyncService），BaseMapper 继承方法已完全够用。
}