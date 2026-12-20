package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;

/**
 * 显式乐观锁写入。20261219-chenweihua：revision 条件写在 WHERE 里，
 * 返回 0 行交给应用层报 ASSET_005；不能靠框架隐式版本字段掩盖并发覆盖。
 */
public final class RevisionWriter {

    private RevisionWriter() {
    }

    public static <P extends AssetBasePO> int update(BaseMapper<P> mapper, P po, int expected) {
        po.setRevision(null);
        LambdaUpdateWrapper<P> wrapper = new LambdaUpdateWrapper<P>()
                .eq(AssetBasePO::getId, po.getId())
                .eq(AssetBasePO::getRevision, expected)
                .set(AssetBasePO::getRevision, expected + 1);
        return mapper.update(po, wrapper);
    }
}
