package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerChannelNodeCmd;
import org.flowengine.partner.application.service.FePartnerChannelNodeService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerChannelNode;
import org.flowengine.partner.domain.query.FePartnerChannelNodeQuery;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 渠道结构通用资源接口（契约 03 卷通用资源 channelTree / 附录 A.33：/partner/channelTree）。
 *
 * <p>20261116-chenweihua：树形资源——分页只分根节点（total=根数），子孙由服务端组装；
 * 删除级联逻辑删子孙；修改时 parentId 不可变更。接口形状统一 GET list / GET {id} / POST / PUT / DELETE；
 * list 直接返回 TableDataInfo（顶层 rows）。id 路径按 String 接收经 PartnerIds 转 Long。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerChannelNodeController")
@RequestMapping("/partner/channelTree")
@RequiredArgsConstructor
public class FePartnerChannelNodeController {

    private final FePartnerChannelNodeService channelNodeService;

    @SaCheckPermission("partner:channel-tree:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerChannelNode> list(@RequestParam(defaultValue = "1") int pageNum,
                                                    @RequestParam(defaultValue = "10") int pageSize,
                                                    FePartnerChannelNodeQuery query) {
        PageResult<FePartnerChannelNode> result = channelNodeService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:channel-tree:query")
    @GetMapping("/{id}")
    public R<FePartnerChannelNode> detail(@PathVariable String id) {
        return R.ok(channelNodeService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:channel-tree:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerChannelNodeCmd cmd) {
        return R.ok("操作成功", String.valueOf(channelNodeService.create(cmd)));
    }

    @SaCheckPermission("partner:channel-tree:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerChannelNodeCmd cmd) {
        channelNodeService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:channel-tree:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        channelNodeService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}
